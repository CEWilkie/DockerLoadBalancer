package io.github.cewilkie.dockerloadbalancer.userportal;

import io.github.cewilkie.dockerloadbalancer.loadbalancer.LoadBalancer;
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
        loader.setLocation(getClass().getResource("primary.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 640, 480);
        secondaryStage.setScene(scene);
        secondaryStage.setTitle("Primary View");
        secondaryStage.show();
    }

    public static void main(String[] args) {
        // connect to LoadBalancer
        try (Socket socket = new Socket("localhost", LoadBalancer.port)) {
            OutputStream output = socket.getOutputStream();
            PrintWriter writer = new PrintWriter(output, true);

            InputStream socketInputStream = socket.getInputStream();
            BufferedReader socketReader = new BufferedReader(new InputStreamReader(socketInputStream));

            // Launch JavaFX window
            // Program execution remains here until window closure
            launch(args);

            Scanner reader = new Scanner(System.in);

            String input = "";
            while (true) {
                System.out.printf("What Function: ");
                input = reader.nextLine();

                // exit case
                if (input.equals("bye"))
                    break;
                else
                    writer.println(input);
            }


            // ...
            // closure of window on scope exit
            writer.println(LoadBalancer.UserFunctions.CLOSE_SERVER);
        }
        catch (IOException e) {
            System.out.printf("Failed to connect to server: %s\n", e.getMessage());
        }
    }
}