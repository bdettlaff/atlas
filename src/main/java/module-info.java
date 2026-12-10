module pl.atlas {
    requires javafx.controls;
    requires javafx.fxml;

    opens pl.atlas to javafx.fxml;
    exports pl.atlas;
}
