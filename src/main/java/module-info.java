module pl.atlas {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.prefs;
    requires java.xml;

    opens pl.atlas to javafx.fxml;
    exports pl.atlas;
}
