package pl.atlas;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import pl.atlas.preparation.Exam;
import pl.atlas.preparation.Inf04Part;
import pl.atlas.preparation.PreparationPlanner;
import pl.atlas.preparation.PreparationRunner;
import pl.atlas.preparation.PreparationStep;
import pl.atlas.preparation.StepResult;
import pl.atlas.preparation.StepStatus;

public class MainController {

    private static final String NO_EXAM_MESSAGE = "Wybierz egzamin";
    private static final String RUN_FAILED_MESSAGE = "Przygotowanie przerwane z powodu nieoczekiwanego błędu.";
    private static final String INTERRUPTED_REASON = "przerwano";

    private final PreparationRunner runner;
    private final BooleanProperty preparationRunning;
    private final Map<Exam, RadioButton> examRadios = new EnumMap<>(Exam.class);
    private final Map<Inf04Part, CheckBox> partChecks = new EnumMap<>(Inf04Part.class);
    private final List<Label> statusLabels = new ArrayList<>();
    private final BitSet finishedSteps = new BitSet();
    private List<PreparationStep> currentPlan = List.of();

    @FXML
    private ToggleGroup examGroup;
    @FXML
    private RadioButton inf03Radio;
    @FXML
    private RadioButton inf04Radio;
    @FXML
    private VBox partsBox;
    @FXML
    private CheckBox consoleCheck;
    @FXML
    private CheckBox desktopCheck;
    @FXML
    private CheckBox mobileCheck;
    @FXML
    private CheckBox webCheck;
    @FXML
    private Label stepsHeader;
    @FXML
    private VBox stepsBox;
    @FXML
    private Label messageLabel;
    @FXML
    private Button prepareButton;
    @FXML
    private Label summaryLabel;

    public MainController(PreparationRunner runner, BooleanProperty preparationRunning) {
        this.runner = Objects.requireNonNull(runner, "runner");
        this.preparationRunning = Objects.requireNonNull(preparationRunning, "preparationRunning");
    }

    @FXML
    private void initialize() {
        examRadios.put(Exam.INF_03, inf03Radio);
        examRadios.put(Exam.INF_04, inf04Radio);
        examRadios.forEach((exam, radio) -> radio.setText(exam.displayName()));

        partChecks.put(Inf04Part.CONSOLE, consoleCheck);
        partChecks.put(Inf04Part.DESKTOP, desktopCheck);
        partChecks.put(Inf04Part.MOBILE, mobileCheck);
        partChecks.put(Inf04Part.WEB, webCheck);

        Set<Inf04Part> defaults = Inf04Part.defaults();
        partChecks.forEach((part, check) -> {
            check.setText(part.displayName());
            check.setSelected(defaults.contains(part));
            check.selectedProperty().addListener((obs, was, now) -> refresh());
        });
        examGroup.selectToggle(null);
        examGroup.selectedToggleProperty().addListener((obs, was, now) -> refresh());
        refresh();
    }

    private void refresh() {
        // Controls are disabled during a run; guard anyway so a run's rows are never replaced mid-flight.
        if (preparationRunning.get()) {
            return;
        }
        Optional<Exam> exam = selectedExam();
        boolean inf04 = exam.orElse(null) == Exam.INF_04;
        partsBox.setVisible(inf04);
        partsBox.setManaged(inf04);
        stepsBox.getChildren().clear();
        statusLabels.clear();
        currentPlan = List.of();
        summaryLabel.setText("");

        if (exam.isEmpty()) {
            showMessage(NO_EXAM_MESSAGE);
        } else {
            Set<Inf04Part> parts = selectedParts();
            Optional<String> error = PreparationPlanner.validate(exam.get(), parts);
            if (error.isPresent()) {
                showMessage(error.get());
            } else {
                currentPlan = PreparationPlanner.plan(exam.get(), parts);
                renderSteps();
                messageLabel.setText("");
                setStepsHeaderShown(true);
            }
        }
        updatePrepareButton();
    }

    private void renderSteps() {
        for (int i = 0; i < currentPlan.size(); i++) {
            Label stepLabel = new Label((i + 1) + ". " + currentPlan.get(i).label());
            stepLabel.setWrapText(true);
            stepLabel.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(stepLabel, Priority.ALWAYS);
            Label statusLabel = new Label();
            statusLabel.setWrapText(true);
            HBox row = new HBox(12.0, stepLabel, statusLabel);
            row.setAlignment(Pos.CENTER_LEFT);
            stepsBox.getChildren().add(row);
            statusLabels.add(statusLabel);
        }
    }

    @FXML
    private void prepare() {
        Optional<Exam> exam = selectedExam();
        if (preparationRunning.get() || currentPlan.isEmpty() || exam.isEmpty()) {
            return;
        }
        if (!confirm(confirmationText(exam.get()))) {
            return;
        }
        startRun();
    }

    private String confirmationText(Exam exam) {
        StringBuilder text = new StringBuilder("Przygotować stanowisko do ").append(exam.displayName());
        if (exam == Exam.INF_04) {
            // EnumSet iterates in Inf04Part declaration order.
            String parts = selectedParts().stream()
                    .map(Inf04Part::displayName)
                    .collect(Collectors.joining(", "));
            text.append(" (części: ").append(parts).append(")");
        }
        return text.append("? Dane poprzedniego zdającego zostaną usunięte.").toString();
    }

    private boolean confirm(String text) {
        ButtonType prepareType = new ButtonType("Przygotuj", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("Anuluj", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, text, prepareType, cancelType);
        alert.setTitle("Potwierdzenie");
        alert.setHeaderText(null);
        if (prepareButton.getScene() != null) {
            alert.initOwner(prepareButton.getScene().getWindow());
        }
        // Enter and Space must cancel: a destructive action needs an explicit click.
        Button cancelButton = (Button) alert.getDialogPane().lookupButton(cancelType);
        ((Button) alert.getDialogPane().lookupButton(prepareType)).setDefaultButton(false);
        cancelButton.setDefaultButton(true);
        alert.setOnShown(e -> Platform.runLater(cancelButton::requestFocus));
        return alert.showAndWait().filter(prepareType::equals).isPresent();
    }

    private void startRun() {
        // Flag goes up before the background work starts, so the close guard has no gap.
        preparationRunning.set(true);
        setControlsDisabled(true);
        summaryLabel.setText("");
        finishedSteps.clear();
        String pending = StepStatus.PENDING.displayName();
        statusLabels.forEach(label -> label.setText(pending));

        List<PreparationStep> plan = currentPlan;
        // Runner callbacks arrive on the background thread; keep this to runLater only (it must never throw).
        Consumer<StepResult> progress = result -> Platform.runLater(() -> showStatus(result));
        Task<List<StepResult>> task = new Task<>() {
            @Override
            protected List<StepResult> call() {
                return runner.run(plan, progress);
            }
        };
        task.setOnSucceeded(e -> finishRun(PreparationRunner.summary(task.getValue())));
        task.setOnFailed(e -> {
            Throwable failure = task.getException();
            if (failure != null) {
                failure.printStackTrace();
            }
            markUnfinishedAsInterrupted();
            finishRun(RUN_FAILED_MESSAGE + (failure == null ? ""
                    : " (" + failure.getClass().getSimpleName()
                    + (failure.getMessage() == null ? "" : ": " + failure.getMessage()) + ")"));
        });

        Thread thread = new Thread(task, "atlas-preparation");
        thread.setDaemon(true);
        thread.start();
    }

    private void showStatus(StepResult result) {
        int index = currentPlan.indexOf(result.step());
        if (index < 0 || index >= statusLabels.size()) {
            return;
        }
        statusLabels.get(index).setText(statusText(result));
        if (result.status() == StepStatus.OK || result.status() == StepStatus.ERROR) {
            finishedSteps.set(index);
        }
    }

    private void markUnfinishedAsInterrupted() {
        for (int i = finishedSteps.nextClearBit(0); i < statusLabels.size(); i = finishedSteps.nextClearBit(i + 1)) {
            statusLabels.get(i).setText(StepStatus.ERROR.displayName() + ": " + INTERRUPTED_REASON);
        }
    }

    private static String statusText(StepResult result) {
        if (result.status() == StepStatus.ERROR) {
            return StepStatus.ERROR.displayName() + ": " + result.reason().orElse("");
        }
        return result.status().displayName();
    }

    private void finishRun(String summary) {
        summaryLabel.setText(summary);
        setControlsDisabled(false);
        // Lowered only after the summary is on screen.
        preparationRunning.set(false);
        updatePrepareButton();
    }

    private void setControlsDisabled(boolean disabled) {
        examRadios.values().forEach(radio -> radio.setDisable(disabled));
        partChecks.values().forEach(check -> check.setDisable(disabled));
        prepareButton.setDisable(disabled);
    }

    private void updatePrepareButton() {
        prepareButton.setDisable(currentPlan.isEmpty() || preparationRunning.get());
    }

    private void showMessage(String message) {
        messageLabel.setText(message);
        setStepsHeaderShown(false);
    }

    private void setStepsHeaderShown(boolean shown) {
        stepsHeader.setVisible(shown);
        stepsHeader.setManaged(shown);
    }

    private Optional<Exam> selectedExam() {
        Toggle selected = examGroup.getSelectedToggle();
        return examRadios.entrySet().stream()
                .filter(entry -> entry.getValue() == selected)
                .map(Map.Entry::getKey)
                .findFirst();
    }

    private Set<Inf04Part> selectedParts() {
        Set<Inf04Part> parts = EnumSet.noneOf(Inf04Part.class);
        partChecks.forEach((part, check) -> {
            if (check.isSelected()) {
                parts.add(part);
            }
        });
        return parts;
    }
}
