package pl.atlas;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import pl.atlas.preparation.Exam;
import pl.atlas.preparation.Inf04Part;
import pl.atlas.preparation.PreparationPlanner;
import pl.atlas.preparation.PreparationStep;

public class MainController {

    private static final String NO_EXAM_MESSAGE = "Wybierz egzamin";

    private final Map<Exam, RadioButton> examRadios = new EnumMap<>(Exam.class);
    private final Map<Inf04Part, CheckBox> partChecks = new EnumMap<>(Inf04Part.class);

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
        Optional<Exam> exam = selectedExam();
        boolean inf04 = exam.orElse(null) == Exam.INF_04;
        partsBox.setVisible(inf04);
        partsBox.setManaged(inf04);
        stepsBox.getChildren().clear();

        if (exam.isEmpty()) {
            showMessage(NO_EXAM_MESSAGE);
            return;
        }
        Set<Inf04Part> parts = selectedParts();
        Optional<String> error = PreparationPlanner.validate(exam.get(), parts);
        if (error.isPresent()) {
            showMessage(error.get());
            return;
        }
        List<PreparationStep> steps = PreparationPlanner.plan(exam.get(), parts);
        for (int i = 0; i < steps.size(); i++) {
            Label stepLabel = new Label((i + 1) + ". " + steps.get(i).label());
            stepLabel.setWrapText(true);
            stepsBox.getChildren().add(stepLabel);
        }
        messageLabel.setText("");
        setStepsHeaderShown(true);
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
