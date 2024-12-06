package com.mycompany.javafxapplication;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * JavaFX App
 */

public class App extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        Stage secondaryStage = new Stage();

        // Load FXML
        FXMLLoader loader = new FXMLLoader();
        loader.setLocation(getClass().getResource("primary.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 640, 480);
        secondaryStage.setScene(scene);
        secondaryStage.setTitle("Primary View");
        secondaryStage.show();
    }

    public static void main(String[] args) {
        // Launch JavaFX window
        launch(args);
    }



}