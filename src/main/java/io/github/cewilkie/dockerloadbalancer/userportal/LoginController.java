package io.github.cewilkie.dockerloadbalancer.userportal;

import io.github.cewilkie.dockerloadbalancer.universal.Logger;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.event.ActionEvent;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.io.FileNotFoundException;

public class LoginController {
    Logger logger;

    public LoginController() {
        try {
            logger = new Logger(".logFile.txt");
        } catch (FileNotFoundException fnfe) {
            System.out.printf("Failed to create LogFile for LoginController. Cause: %s\n", fnfe.getMessage());
        }
    }

    @FXML
    private Button registerBtn;

    @FXML
    private TextField userTextField;

    @FXML
    private PasswordField passPasswordField;

    @FXML
    private void registerBtnHandler(ActionEvent event) {
        Stage secondaryStage = new Stage();
        Stage primaryStage = (Stage) registerBtn.getScene().getWindow();

        try {
            // load user registry window
            FXMLLoader loader = new FXMLLoader();
            loader.setLocation(getClass().getResource("register.fxml"));
            Parent root = loader.load();

            // setup user registry window
            Scene scene = new Scene(root, 640, 480);
            secondaryStage.setScene(scene);
            secondaryStage.setTitle("Register a new User");
            secondaryStage.show();

            // close current window
            primaryStage.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML
    private void switchToSecondary() {
        Stage secondaryStage = new Stage();
        Stage primaryStage = (Stage) registerBtn.getScene().getWindow();
        try {
            String[] credentials = {userTextField.getText(), passPasswordField.getText()};

            User user = User.attemptLogin(credentials[0], credentials[1]);
            if(user != null) {
                FXMLLoader loader = new FXMLLoader();
                loader.setLocation(getClass().getResource("userhomepage.fxml"));
                Parent root = loader.load();

                Scene scene = new Scene(root, 640, 480);
                secondaryStage.setScene(scene);

                UserHomepageController controller = loader.getController();
                controller.initialise(user);
                secondaryStage.setTitle("Welcome User " + user.getName());
                String msg="some data sent from Primary Controller";
                secondaryStage.setUserData(msg);
                secondaryStage.show();
                primaryStage.close();

                logger.log("User %d has logged in", user.getID());
            }
            else{
                UserInterfaceElements.raiseError("Invalid User Name / Password","Please try again!");
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
