import java.awt.image.BufferedImage;
import java.io.File;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DialogPane;
import javafx.scene.control.RadioButton;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javafx.stage.Window;
import javax.imageio.ImageIO;

import pl.atlas.App;
import pl.atlas.LockController;
import pl.atlas.MainController;
import pl.atlas.SettingsController;
import pl.atlas.SetupController;
import pl.atlas.preparation.PreparationRunner;
import pl.atlas.preparation.StepHandler;
import pl.atlas.preparation.StepKind;
import pl.atlas.security.AttemptThrottle;
import pl.atlas.security.SecurityStore;
import pl.atlas.settings.PathValidator;
import pl.atlas.settings.SettingsStore;
import pl.atlas.settings.SystemLocations;
import pl.atlas.settings.UiPreferences;

/**
 * Kitchen sink of Atlas screens: renders the real FXML and controllers to PNG files. Read-only (no setting saved);
 * the preparation run uses fake step handlers that touch nothing.
 */
public class Shots extends Application {

    static String out;
    static double width = 820;
    static double height = 680;
    static boolean withCss = true;

    /** Released to let the fake "running" step finish. */
    private final CountDownLatch release = new CountDownLatch(1);
    private final CountDownLatch running = new CountDownLatch(1);

    public static void main(String[] args) {
        out = args[0];
        if (args.length > 2) {
            width = Double.parseDouble(args[1]);
            height = Double.parseDouble(args[2]);
        }
        if (args.length > 3) {
            withCss = !args[3].equals("nocss");
        }
        launch(Shots.class, args);
    }

    private Object controller(Class<?> type) {
        SecurityStore security = SecurityStore.createDefault();
        SystemLocations locations = SystemLocations.fromEnvironment();
        SettingsStore settings = SettingsStore.createDefault();
        PathValidator validator = new PathValidator(locations);
        if (type == SetupController.class) {
            return new SetupController(security);
        }
        if (type == LockController.class) {
            return new LockController(security, new AttemptThrottle(Clock.systemUTC()));
        }
        if (type == MainController.class) {
            Map<StepKind, StepHandler> handlers = new HashMap<>();
            handlers.put(StepKind.MYSQL_CLEAN, (step, paths) -> { });
            handlers.put(StepKind.SCREENSHOTS_CLEAN, (step, paths) -> { });
            handlers.put(StepKind.BOOTSTRAP_RECREATE, (step, paths) -> {
                throw new java.io.IOException("Nie można usunąć folderu „bootstrap” — plik index.html jest otwarty "
                        + "w innym programie");
            });
            handlers.put(StepKind.IDE_JDK_SETUP, (step, paths) -> {
                running.countDown();
                release.await();
            });
            handlers.put(StepKind.PROJECT_DELETE, (step, paths) -> { });
            handlers.put(StepKind.PROJECT_CREATE, (step, paths) -> { });
            handlers.put(StepKind.PROJECT_VERIFY, (step, paths) -> { });
            return new MainController(new PreparationRunner(handlers), new SimpleBooleanProperty(false), settings,
                    validator, UiPreferences.createDefault());
        }
        if (type == SettingsController.class) {
            return new SettingsController(settings, validator, locations);
        }
        throw new IllegalArgumentException(type.getName());
    }

    private Scene load(String fxml) throws Exception {
        FXMLLoader loader = new FXMLLoader(App.class.getResource(fxml + ".fxml"));
        loader.setControllerFactory(this::controller);
        Parent root = loader.load();
        Scene scene = new Scene(root, width, height);
        if (withCss) {
            scene.getStylesheets().add(App.class.getResource("atlas.css").toExternalForm());
        }
        return scene;
    }

    @Override
    public void start(Stage stage) throws Exception {
        for (String view : new String[] {"setup", "lock", "settings"}) {
            Scene scene = load(view);
            stage.setScene(scene);
            stage.show();
            save(scene, view);
        }
        Scene scene = load("main");
        stage.setScene(scene);
        stage.show();
        save(scene, "main-1-empty");
        ((RadioButton) scene.lookup("#inf04Radio")).setSelected(true);
        for (String id : new String[] {"#desktopCheck", "#mobileCheck", "#webBackendCheck"}) {
            ((CheckBox) scene.lookup(id)).setSelected(true);
        }
        scene.lookup("#mobileCheck").requestFocus();
        save(scene, "main-2-default-focus");

        // Confirm the dialog that "Przygotuj" opens, from inside its nested event loop
        Platform.runLater(Shots::confirmDialog);
        ((Button) scene.lookup("#prepareButton")).fire();
        new Thread(() -> {
            try {
                running.await();
                Thread.sleep(400);
                Platform.runLater(() -> {
                    try {
                        save(scene, "main-3-running-disabled-error");
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    release.countDown();
                });
                Thread.sleep(1500);
                Platform.runLater(() -> {
                    try {
                        save(scene, "main-4-finished");
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    Platform.exit();
                });
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();
    }

    private static void confirmDialog() {
        for (Window window : Window.getWindows()) {
            Node root = window.getScene() == null ? null : window.getScene().getRoot();
            if (root instanceof DialogPane pane) {
                for (ButtonType type : pane.getButtonTypes()) {
                    if (type.getButtonData().isDefaultButton()) {
                        ((Button) pane.lookupButton(type)).fire();
                        return;
                    }
                }
            }
        }
        Platform.runLater(Shots::confirmDialog);
    }

    private static void save(Scene scene, String name) throws Exception {
        WritableImage image = scene.snapshot(null);
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        BufferedImage buffered = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        PixelReader reader = image.getPixelReader();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                buffered.setRGB(x, y, reader.getArgb(x, y));
            }
        }
        ImageIO.write(buffered, "png", new File(out, name + ".png"));
    }
}
