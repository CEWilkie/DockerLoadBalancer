module com.mycompany.javafxapplication {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;
    requires java.base;
    requires java.sql; // added

    opens com.mycompany.javafxapplication to javafx.fxml;
    exports com.mycompany.javafxapplication;
}
