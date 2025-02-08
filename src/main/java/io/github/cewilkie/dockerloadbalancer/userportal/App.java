package io.github.cewilkie.dockerloadbalancer.userportal;

import com.jcraft.jsch.Channel;
import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.*;
import java.net.Socket;
import java.util.Scanner;

/**
 * JavaFX App
 */

public class App extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        Stage secondaryStage = new Stage();

        // Load FXML
        FXMLLoader loader = new FXMLLoader();
        loader.setLocation(getClass().getResource("login.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 640, 480);
        secondaryStage.setScene(scene);
        secondaryStage.setTitle("Login Page");
        secondaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}