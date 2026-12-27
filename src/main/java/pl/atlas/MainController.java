package pl.atlas;

import java.io.IOException;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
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
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import pl.atlas.preparation.BackendFramework;
import pl.atlas.preparation.DesktopToolkit;
import pl.atlas.preparation.Exam;
import pl.atlas.preparation.Inf04Part;
import pl.atlas.preparation.PreparationPlanner;
import pl.atlas.preparation.PreparationRunner;
import pl.atlas.preparation.PreparationStep;
import pl.atlas.preparation.StepResult;
import pl.atlas.preparation.StepStatus;
import pl.atlas.settings.LoadResult;
import pl.atlas.settings.PathValidator;
import pl.atlas.settings.SettingsStore;
import pl.atlas.settings.StationPaths;
import pl.atlas.settings.UiPreferences;

public class MainController {

    private static final String NO_EXAM_MESSAGE = "Wybierz egzamin, aby zobaczyć kroki przygotowania.";
    private static final String RUN_FAILED_MESSAGE = "Przygotowanie przerwane z powodu nieoczekiwanego błędu.";
    private static final String INTERRUPTED_REASON = "przerwano";
    private static final String INVALID_SETTINGS_PREFIX = "Nieprawidłowe ustawienia: ";
    private static final String INVALID_SETTINGS_SUFFIX = " — popraw w Ustawieniach";

    private final PreparationRunner runner;
    private final BooleanProperty preparationRunning;
    private final SettingsStore settingsStore;
    private final PathValidator pathValidator;
    private final UiPreferences uiPreferences;
    private final Map<Exam, RadioButton> examRadios = new EnumMap<>(Exam.class);
    private final Map<Inf04Part, CheckBox> partChecks = new EnumMap<>(Inf04Part.class);
    private final Map<DesktopToolkit, CheckBox> toolkitChecks = new EnumMap<>(DesktopToolkit.class);
    private final Map<BackendFramework, CheckBox> backendChecks = new EnumMap<>(BackendFramework.class);
    private final List<Label> statusLabels = new ArrayList<>();
    private final List<Label> reasonLabels = new ArrayList<>();
    private final BitSet finishedSteps = new BitSet();
    private List<PreparationStep> currentPlan = List.of();
    /** Result of the last settings check (screen open or pre-run); empty while the settings are unusable. */
    private Optional<StationPaths> validatedPaths = Optional.empty();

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
    private CheckBox webBackendCheck;
    @FXML
    private HBox toolkitBox;
    @FXML
    private CheckBox javafxCheck;
    @FXML
    private CheckBox swingCheck;
    @FXML
    private HBox backendBox;
    @FXML
    private CheckBox nodeCheck;
    @FXML
    private CheckBox djangoCheck;
    @FXML
    private CheckBox verifyCheck;
    @FXML
    private Label stepsHeader;
    @FXML
    private VBox stepsBox;
    @FXML
    private ScrollPane stepsScroll;
    @FXML
    private Label messageLabel;
    @FXML
    private Button prepareButton;
    @FXML
    private Label summaryLabel;
    @FXML
    private Label settingsLabel;
    @FXML
    private Button settingsButton;

    public MainController(PreparationRunner runner, BooleanProperty preparationRunning,
                          SettingsStore settingsStore, PathValidator pathValidator, UiPreferences uiPreferences) {
        this.runner = Objects.requireNonNull(runner, "runner");
        this.preparationRunning = Objects.requireNonNull(preparationRunning, "preparationRunning");
        this.settingsStore = Objects.requireNonNull(settingsStore, "settingsStore");
        this.pathValidator = Objects.requireNonNull(pathValidator, "pathValidator");
        this.uiPreferences = Objects.requireNonNull(uiPreferences, "uiPreferences");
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
        partChecks.put(Inf04Part.WEB_BACKEND, webBackendCheck);

        Set<Inf04Part> defaults = Inf04Part.defaults();
        partChecks.forEach((part, check) -> {
            check.setText(part.displayName());
            check.setSelected(defaults.contains(part));
            check.selectedProperty().addListener((obs, was, now) -> refresh());
        });
        toolkitChecks.put(DesktopToolkit.JAVAFX, javafxCheck);
        toolkitChecks.put(DesktopToolkit.SWING, swingCheck);
        // The last choice is remembered between runs (FR-021); several can be checked at once (FR-025)
        Set<DesktopToolkit> toolkits = uiPreferences.desktopToolkits();
        toolkitChecks.forEach((toolkit, check) -> {
            check.setText(toolkit.displayName());
            check.setSelected(toolkits.contains(toolkit));
            check.selectedProperty().addListener((obs, was, now) -> {
                uiPreferences.setDesktopToolkits(selectedToolkits());
                refresh();
            });
        });
        // The choice matters only for the desktop part (FR-020)
        toolkitBox.disableProperty().bind(desktopCheck.selectedProperty().not());
        backendChecks.put(BackendFramework.NODE, nodeCheck);
        backendChecks.put(BackendFramework.DJANGO, djangoCheck);
        Set<BackendFramework> backends = uiPreferences.backendFrameworks();
        backendChecks.forEach((framework, check) -> {
            check.setText(framework.displayName());
            check.setSelected(backends.contains(framework));
            check.selectedProperty().addListener((obs, was, now) -> {
                uiPreferences.setBackendFrameworks(selectedBackends());
                refresh();
            });
        });
        // The choice matters only for the web backend part (FR-025)
        backendBox.disableProperty().bind(webBackendCheck.selectedProperty().not());
        // Build verification of the created projects (FR-011), remembered like the technologies
        verifyCheck.setSelected(uiPreferences.verifyBuilds());
        verifyCheck.selectedProperty().addListener((obs, was, now) -> {
            uiPreferences.setVerifyBuilds(now);
            refresh();
        });
        // Empty notices take no space (otherwise they leave a gap above the steps)
        for (Label notice : List.of(settingsLabel, messageLabel)) {
            notice.managedProperty().bind(notice.textProperty().isNotEmpty());
            notice.visibleProperty().bind(notice.managedProperty());
        }
        // No plan to show: the card holds the centred message, not an empty list
        stepsScroll.managedProperty().bind(messageLabel.textProperty().isEmpty());
        stepsScroll.visibleProperty().bind(stepsScroll.managedProperty());
        examGroup.selectToggle(null);
        examGroup.selectedToggleProperty().addListener((obs, was, now) -> refresh());
        // Validated once when the screen opens and again before a run — not on every click (file I/O may block).
        checkSettings();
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
        reasonLabels.clear();
        currentPlan = List.of();
        summaryLabel.setText("");

        if (exam.isEmpty()) {
            showMessage(NO_EXAM_MESSAGE);
        } else {
            Set<Inf04Part> parts = selectedParts();
            Optional<String> error = PreparationPlanner.validate(exam.get(), parts, selectedToolkits(),
                    selectedBackends());
            if (error.isPresent()) {
                showMessage(error.get());
            } else {
                currentPlan = PreparationPlanner.plan(exam.get(), parts, selectedToolkits(), selectedBackends(),
                        verifyCheck.isSelected());
                renderSteps();
                messageLabel.setText("");
                setStepsHeaderShown(true);
            }
        }
        updatePrepareButton();
    }

    private void renderSteps() {
        for (int i = 0; i < currentPlan.size(); i++) {
            Label numberLabel = new Label((i + 1) + ".");
            numberLabel.getStyleClass().add("step-number");
            Label stepLabel = new Label(currentPlan.get(i).label());
            stepLabel.setWrapText(true);
            stepLabel.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(stepLabel, Priority.ALWAYS);
            // The status stays one short badge beside the step; an error reason gets its own full-width line below,
            // so a long reason never squeezes the step name. The badge shows only once a run starts.
            Label statusLabel = new Label();
            statusLabel.getStyleClass().add("status");
            statusLabel.setMinWidth(Region.USE_PREF_SIZE);
            statusLabel.managedProperty().bind(statusLabel.textProperty().isNotEmpty());
            statusLabel.visibleProperty().bind(statusLabel.managedProperty());
            HBox header = new HBox(8.0, numberLabel, stepLabel, statusLabel);
            header.setAlignment(Pos.CENTER_LEFT);
            Label reasonLabel = new Label();
            reasonLabel.setWrapText(true);
            reasonLabel.setMaxWidth(Double.MAX_VALUE);
            reasonLabel.getStyleClass().add("error-text");
            reasonLabel.setPadding(new Insets(0, 0, 0, 32));
            reasonLabel.managedProperty().bind(reasonLabel.textProperty().isNotEmpty());
            reasonLabel.visibleProperty().bind(reasonLabel.managedProperty());
            VBox row = new VBox(2.0, header, reasonLabel);
            row.getStyleClass().add("step-row");
            stepsBox.getChildren().add(row);
            statusLabels.add(statusLabel);
            reasonLabels.add(reasonLabel);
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
        // Settings may have changed on disk while the dialog was open; never run on invalid ones.
        Optional<StationPaths> runPaths = checkSettings();
        if (runPaths.isEmpty()) {
            updatePrepareButton();
            return;
        }
        startRun(runPaths.get());
    }

    @FXML
    private void openSettings() throws IOException {
        if (preparationRunning.get()) {
            return;
        }
        App.setRoot("settings");
    }

    /**
     * Re-loads and re-validates the settings, updates {@code validatedPaths} and {@code settingsLabel}, and returns
     * the validated snapshot (empty when the settings are unusable).
     */
    private Optional<StationPaths> checkSettings() {
        LoadResult result = settingsStore.load();
        // The load error, or the first validator message; empty when the settings are usable.
        Optional<String> problem = result.isOk()
                ? pathValidator.validate(result.paths().get()).stream().findFirst()
                : result.error();
        validatedPaths = problem.isEmpty() ? result.paths() : Optional.empty();
        settingsLabel.setText(problem.map(p -> INVALID_SETTINGS_PREFIX + p + INVALID_SETTINGS_SUFFIX).orElse(""));
        return validatedPaths;
    }

    private String confirmationText(Exam exam) {
        StringBuilder text = new StringBuilder("Przygotować stanowisko do ").append(exam.displayName());
        if (exam == Exam.INF_04) {
            // EnumSet iterates in Inf04Part declaration order.
            String parts = selectedParts().stream()
                    .map(part -> switch (part) {
                        case DESKTOP -> part.displayName() + " (" + selectedToolkits().stream()
                                .map(DesktopToolkit::displayName).collect(Collectors.joining(", ")) + ")";
                        case WEB_BACKEND -> part.displayName() + " (" + selectedBackends().stream()
                                .map(BackendFramework::displayName).collect(Collectors.joining(", ")) + ")";
                        default -> part.displayName();
                    })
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

    /**
     * @param paths the settings snapshot validated right after confirmation; passed to every step handler, which
     *              must never re-read {@code settings.properties} (impl-review F6).
     */
    private void startRun(StationPaths paths) {
        // Flag goes up before the background work starts, so the close guard has no gap.
        preparationRunning.set(true);
        setControlsDisabled(true);
        summaryLabel.setText("");
        finishedSteps.clear();
        statusLabels.forEach(label -> setStatus(label, StepStatus.PENDING));
        reasonLabels.forEach(label -> label.setText(""));

        List<PreparationStep> plan = currentPlan;
        // Runner callbacks arrive on the background thread; keep this to runLater only (it must never throw).
        Consumer<StepResult> progress = result -> Platform.runLater(() -> showStatus(result));
        Task<List<StepResult>> task = new Task<>() {
            @Override
            protected List<StepResult> call() {
                return runner.run(plan, paths, progress);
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
        setStatus(statusLabels.get(index), result.status());
        reasonLabels.get(index).setText(result.status() == StepStatus.ERROR ? result.reason().orElse("") : "");
        if (result.status() == StepStatus.OK || result.status() == StepStatus.ERROR) {
            finishedSteps.set(index);
        }
    }

    /** Shows {@code status} as the step's badge: its word and its colour class from atlas.css. */
    private static void setStatus(Label label, StepStatus status) {
        label.setText(status.displayName());
        label.getStyleClass().removeIf(styleClass -> styleClass.startsWith("status-"));
        label.getStyleClass().add("status-" + status.name().toLowerCase(Locale.ROOT));
    }

    private void markUnfinishedAsInterrupted() {
        for (int i = finishedSteps.nextClearBit(0); i < statusLabels.size(); i = finishedSteps.nextClearBit(i + 1)) {
            setStatus(statusLabels.get(i), StepStatus.ERROR);
            reasonLabels.get(i).setText(INTERRUPTED_REASON);
        }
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
        toolkitChecks.values().forEach(check -> check.setDisable(disabled));
        backendChecks.values().forEach(check -> check.setDisable(disabled));
        verifyCheck.setDisable(disabled);
        prepareButton.setDisable(disabled);
        settingsButton.setDisable(disabled);
    }

    private void updatePrepareButton() {
        prepareButton.setDisable(currentPlan.isEmpty() || preparationRunning.get() || validatedPaths.isEmpty());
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

    private Set<DesktopToolkit> selectedToolkits() {
        Set<DesktopToolkit> toolkits = EnumSet.noneOf(DesktopToolkit.class);
        toolkitChecks.forEach((toolkit, check) -> {
            if (check.isSelected()) {
                toolkits.add(toolkit);
            }
        });
        return toolkits;
    }

    private Set<BackendFramework> selectedBackends() {
        Set<BackendFramework> backends = EnumSet.noneOf(BackendFramework.class);
        backendChecks.forEach((framework, check) -> {
            if (check.isSelected()) {
                backends.add(framework);
            }
        });
        return backends;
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
