package pl.atlas;

import javafx.application.Application;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import pl.atlas.preparation.PreparationRunner;
import pl.atlas.preparation.StepKind;
import pl.atlas.security.AttemptThrottle;
import pl.atlas.security.SecurityState;
import pl.atlas.security.SecurityStore;
import pl.atlas.settings.LoadResult;
import pl.atlas.settings.PathValidator;
import pl.atlas.settings.SettingsStore;
import pl.atlas.settings.StationPaths;
import pl.atlas.settings.SystemLocations;
import pl.atlas.settings.UiPreferences;
import pl.atlas.steps.BootstrapStep;
import pl.atlas.steps.BundledTemplates;
import pl.atlas.steps.IntellijJdkStep;
import pl.atlas.steps.MysqlCleanStep;
import pl.atlas.steps.ProjectCreateStep;
import pl.atlas.steps.ProjectDeleteStep;
import pl.atlas.steps.ProjectVerifyStep;
import pl.atlas.steps.ScreenshotsCleanStep;

import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * JavaFX App
 */
public class App extends Application {

    private static Scene scene;
    private static SecurityStore securityStore;
    private static AttemptThrottle throttle;
    private static PreparationRunner preparationRunner;
    private static BooleanProperty preparationRunning;
    private static SystemLocations systemLocations;
    private static SettingsStore settingsStore;
    private static PathValidator pathValidator;
    private static UiPreferences uiPreferences;

    @Override
    public void start(Stage stage) throws IOException {
        securityStore = SecurityStore.createDefault();
        throttle = new AttemptThrottle(Clock.systemUTC());
        // Later changes register step handlers here.
        preparationRunner = new PreparationRunner(Map.of(
                StepKind.MYSQL_CLEAN, new MysqlCleanStep(),
                StepKind.IDE_JDK_SETUP, new IntellijJdkStep(),
                StepKind.PROJECT_DELETE, new ProjectDeleteStep(),
                StepKind.PROJECT_CREATE, new ProjectCreateStep(),
                StepKind.PROJECT_VERIFY, new ProjectVerifyStep(),
                StepKind.SCREENSHOTS_CLEAN, new ScreenshotsCleanStep(),
                StepKind.BOOTSTRAP_RECREATE, new BootstrapStep()));
        preparationRunning = new SimpleBooleanProperty(false);
        systemLocations = SystemLocations.fromEnvironment();
        settingsStore = SettingsStore.createDefault();
        pathValidator = new PathValidator(systemLocations);
        uiPreferences = UiPreferences.createDefault();
        List<String> templateProblems = installBundledTemplates();
        String first = securityStore.state() == SecurityState.FIRST_RUN ? "setup" : "lock";
        scene = new Scene(loadFXML(first), 820, 680);
        // One look for every screen: tokens and shared classes (ui-main-view)
        scene.getStylesheets().add(App.class.getResource("atlas.css").toExternalForm());
        stage.setTitle("Atlas");
        stage.setMinWidth(720);
        stage.setMinHeight(600);
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> {
            if (preparationRunning.get()) {
                event.consume();
                Alert alert = new Alert(Alert.AlertType.INFORMATION,
                        "Trwa przygotowanie stanowiska — poczekaj na zakończenie.");
                alert.setHeaderText(null);
                alert.initOwner(stage);
                alert.showAndWait();
            }
        });
        stage.show();
        if (!templateProblems.isEmpty()) {
            // Atlas.exe has no console, so stderr alone would hide these on a station
            Alert alert = new Alert(Alert.AlertType.WARNING, String.join("\n", templateProblems));
            alert.setHeaderText("Problemy z instalacją szablonów");
            alert.initOwner(stage);
            alert.showAndWait();
        }
    }

    /**
     * Puts the templates shipped with Atlas into the templates folder where they are missing (FR-022). Only a folder
     * that passes the templates rules is touched; any problem is reported on stderr, returned for the start dialog
     * (FR-024) and the start continues — the settings check and the preparation steps show what is still wrong.
     */
    private static List<String> installBundledTemplates() {
        List<String> problems = new ArrayList<>();
        LoadResult settings = settingsStore.load();
        if (!settings.isOk()) {
            return problems;
        }
        StationPaths paths = settings.paths().get();
        List<String> locationProblems = pathValidator.validateTemplatesLocation(paths);
        if (!locationProblems.isEmpty()) {
            problems.add("Szablony nie zostały zainstalowane: " + String.join("; ", locationProblems));
        } else {
            try {
                BundledTemplates.Result result = BundledTemplates.fromClasspath().install(paths.templates());
                if (!result.installed().isEmpty()) {
                    System.err.println("Zainstalowano szablony: " + String.join(", ", result.installed()));
                }
                problems.addAll(result.errors());
            } catch (IOException | RuntimeException e) {
                problems.add("Nie udało się zainstalować szablonów: " + e);
            }
        }
        problems.forEach(System.err::println);
        return problems;
    }

    static void setRoot(String fxml) throws IOException {
        scene.setRoot(loadFXML(fxml));
    }

    private static Parent loadFXML(String fxml) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(App.class.getResource(fxml + ".fxml"));
        fxmlLoader.setControllerFactory(App::createController);
        return fxmlLoader.load();
    }

    private static Object createController(Class<?> type) {
        if (type == SetupController.class) {
            return new SetupController(securityStore);
        }
        if (type == LockController.class) {
            return new LockController(securityStore, throttle);
        }
        if (type == MainController.class) {
            return new MainController(preparationRunner, preparationRunning, settingsStore, pathValidator, uiPreferences);
        }
        if (type == SettingsController.class) {
            return new SettingsController(settingsStore, pathValidator, systemLocations);
        }
        throw new IllegalArgumentException("Nieznany kontroler: " + type.getName());
    }

    public static void main(String[] args) {
        launch();
    }

}
