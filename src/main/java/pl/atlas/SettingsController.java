package pl.atlas;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.DirectoryChooser;
import pl.atlas.preparation.Inf04Part;
import pl.atlas.settings.LoadResult;
import pl.atlas.settings.ProjectNames;
import pl.atlas.settings.PathValidator;
import pl.atlas.settings.SettingsStore;
import pl.atlas.settings.StationPaths;
import pl.atlas.settings.SystemLocations;

public class SettingsController {

    private static final String SAVED_MESSAGE = "Zapisano";
    private static final String SAVE_FAILED_PREFIX = "Nie udało się zapisać ustawień: ";

    private final SettingsStore settingsStore;
    private final PathValidator pathValidator;
    private final SystemLocations locations;

    @FXML
    private TextField xamppField;
    @FXML
    private TextField screenshotsField;
    @FXML
    private TextField templatesField;
    @FXML
    private TextField workingField;
    @FXML
    private TextField consoleNameField;
    @FXML
    private TextField desktopNameField;
    @FXML
    private TextField mobileNameField;
    @FXML
    private TextField webNameField;
    @FXML
    private TextField webBackendNameField;
    @FXML
    private Label savedLabel;
    @FXML
    private Label errorLabel;

    public SettingsController(SettingsStore settingsStore, PathValidator pathValidator, SystemLocations locations) {
        this.settingsStore = Objects.requireNonNull(settingsStore, "settingsStore");
        this.pathValidator = Objects.requireNonNull(pathValidator, "pathValidator");
        this.locations = Objects.requireNonNull(locations, "locations");
    }

    @FXML
    private void initialize() {
        // Any edit (typed or chosen) invalidates an earlier "Zapisano".
        List<TextField> fields = new ArrayList<>(List.of(xamppField, screenshotsField, templatesField, workingField));
        fields.addAll(nameFields().values());
        fields.forEach(field -> field.textProperty().addListener((obs, old, now) -> savedLabel.setText("")));
        LoadResult result = settingsStore.load();
        if (result.isOk()) {
            fill(result.paths().get());
        } else {
            errorLabel.setText(result.error().orElse(""));
            fill(StationPaths.defaults(locations));
        }
    }

    @FXML
    private void chooseXampp() {
        choose(xamppField, "Folder XAMPP");
    }

    @FXML
    private void chooseScreenshots() {
        choose(screenshotsField, "Folder ze screenami");
    }

    @FXML
    private void chooseTemplates() {
        choose(templatesField, "Folder szablonów");
    }

    @FXML
    private void chooseWorking() {
        choose(workingField, "Folder roboczy");
    }

    private void choose(TextField field, String title) {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle(title);
        currentDirectory(field.getText()).ifPresent(dir -> chooser.setInitialDirectory(dir.toFile()));
        File selected = chooser.showDialog(field.getScene() == null ? null : field.getScene().getWindow());
        if (selected != null) {
            field.setText(selected.getAbsolutePath());
            savedLabel.setText("");
        }
    }

    private static Optional<Path> currentDirectory(String text) {
        String value = text == null ? "" : text.strip();
        if (value.isEmpty()) {
            return Optional.empty();
        }
        try {
            Path path = Path.of(value);
            return path.isAbsolute() && Files.isDirectory(path) ? Optional.of(path) : Optional.empty();
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }

    @FXML
    private void restoreDefaults() {
        fill(StationPaths.defaults(locations));
        savedLabel.setText("");
        errorLabel.setText("");
    }

    @FXML
    private void save() {
        savedLabel.setText("");
        errorLabel.setText("");

        List<String> errors = new ArrayList<>();
        Path xampp = parse(xamppField, "Folder XAMPP", errors);
        Path screenshots = parse(screenshotsField, "Folder ze screenami", errors);
        Path templates = parse(templatesField, "Folder szablonów", errors);
        Path working = parse(workingField, "Folder roboczy", errors);
        if (!errors.isEmpty()) {
            showErrors(errors);
            return;
        }

        ProjectNames names = ProjectNames.defaults();
        for (Map.Entry<Inf04Part, TextField> entry : nameFields().entrySet()) {
            String text = entry.getValue().getText();
            names = names.with(entry.getKey(), text == null ? "" : text.strip());
        }
        StationPaths paths = new StationPaths(xampp, screenshots, templates, working, names);
        List<String> violations = pathValidator.validate(paths);
        if (!violations.isEmpty()) {
            showErrors(violations);
            return;
        }
        try {
            settingsStore.save(paths);
        } catch (IOException e) {
            errorLabel.setText(SAVE_FAILED_PREFIX + reason(e));
            return;
        }
        savedLabel.setText(SAVED_MESSAGE);
    }

    @FXML
    private void back() throws IOException {
        App.setRoot("main");
    }

    private void fill(StationPaths paths) {
        xamppField.setText(paths.xampp().toString());
        screenshotsField.setText(paths.screenshots().toString());
        templatesField.setText(paths.templates().toString());
        workingField.setText(paths.working().toString());
        nameFields().forEach((part, field) -> field.setText(paths.names().forPart(part)));
    }

    /** Name field per INF.04 part, in part order. */
    private Map<Inf04Part, TextField> nameFields() {
        Map<Inf04Part, TextField> fields = new EnumMap<>(Inf04Part.class);
        fields.put(Inf04Part.CONSOLE, consoleNameField);
        fields.put(Inf04Part.DESKTOP, desktopNameField);
        fields.put(Inf04Part.MOBILE, mobileNameField);
        fields.put(Inf04Part.WEB, webNameField);
        fields.put(Inf04Part.WEB_BACKEND, webBackendNameField);
        return fields;
    }

    /** Returns the parsed path, or null after adding a message to {@code errors}. */
    private static Path parse(TextField field, String label, List<String> errors) {
        String value = field.getText() == null ? "" : field.getText().strip();
        if (value.isEmpty()) {
            errors.add(label + ": ścieżka jest wymagana");
            return null;
        }
        try {
            return Path.of(value);
        } catch (InvalidPathException e) {
            errors.add(label + ": nieprawidłowa ścieżka");
            return null;
        }
    }

    private void showErrors(List<String> errors) {
        errorLabel.setText(String.join("\n", errors));
    }

    private static String reason(IOException e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
