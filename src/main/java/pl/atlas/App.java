package pl.atlas;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import pl.atlas.security.AttemptThrottle;
import pl.atlas.security.SecurityState;
import pl.atlas.security.SecurityStore;

import java.io.IOException;
import java.time.Clock;

/**
 * JavaFX App
 */
public class App extends Application {

    private static Scene scene;
    private static SecurityStore securityStore;
    private static AttemptThrottle throttle;

    @Override
    public void start(Stage stage) throws IOException {
        securityStore = SecurityStore.createDefault();
        throttle = new AttemptThrottle(Clock.systemUTC());
        String first = securityStore.state() == SecurityState.FIRST_RUN ? "setup" : "lock";
        scene = new Scene(loadFXML(first), 640, 480);
        stage.setTitle("Atlas");
        stage.setScene(scene);
        stage.show();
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
            return new MainController();
        }
        throw new IllegalArgumentException("Nieznany kontroler: " + type.getName());
    }

    public static void main(String[] args) {
        launch();
    }

}
