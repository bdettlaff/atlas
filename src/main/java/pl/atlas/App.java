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
import pl.atlas.steps.ScreenshotsCleanStep;

import java.io.IOException;
import java.time.Clock;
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
                StepKind.SCREENSHOTS_CLEAN, new ScreenshotsCleanStep(),
                StepKind.BOOTSTRAP_RECREATE, new BootstrapStep()));
        preparationRunning = new SimpleBooleanProperty(false);
        systemLocations = SystemLocations.fromEnvironment();
        settingsStore = SettingsStore.createDefault();
        pathValidator = new PathValidator(systemLocations);
        uiPreferences = UiPreferences.createDefault();
        installBundledTemplates();
        String first = securityStore.state() == SecurityState.FIRST_RUN ? "setup" : "lock";
        scene = new Scene(loadFXML(first), 640, 480);
        stage.setTitle("Atlas");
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
    }

    /**
     * Puts the templates shipped with Atlas into the templates folder where they are missing (FR-022). Only a folder
     * that passes the templates rules is touched; any problem is reported on stderr and the start continues — the
     * settings check and the preparation steps show what is still wrong.
     */
    private static void installBundledTemplates() {
        LoadResult settings = settingsStore.load();
        if (!settings.isOk()) {
            return;
        }
        StationPaths paths = settings.paths().get();
        List<String> problems = pathValidator.validateTemplatesLocation(paths);
        if (!problems.isEmpty()) {
            System.err.println("Szablony nie zostały zainstalowane: " + String.join("; ", problems));
            return;
        }
        try {
            BundledTemplates.Result result = BundledTemplates.fromClasspath().install(paths.templates());
            if (!result.installed().isEmpty()) {
                System.err.println("Zainstalowano szablony: " + String.join(", ", result.installed()));
            }
            result.errors().forEach(System.err::println);
        } catch (IOException | RuntimeException e) {
            System.err.println("Nie udało się zainstalować szablonów: " + e);
        }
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
