package io.github.cewilkie.dockerloadbalancer.userportal;

import javafx.application.Platform;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import java.util.Optional;

public class UserInterfaceElements {

    public static void raiseError(String _headerMsg, String _contentMsg) {
        Stage secondaryStage = new Stage();
        Group root = new Group();
        Scene scene = new Scene(root, 300, 300, Color.DARKGRAY);

        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Confirmation Dialog");
        alert.setHeaderText(_headerMsg);
        alert.setContentText(_contentMsg);

        Optional<ButtonType> result = alert.showAndWait();
    }

    public static void raiseConfirm(String _headerMsg, String _contentMsg) {
        Stage secondaryStage = new Stage();
        Group root = new Group();
        Scene scene = new Scene(root, 300, 300, Color.DARKGRAY);

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Info");
        alert.setHeaderText(_headerMsg);
        alert.setContentText(_contentMsg);

        Optional<ButtonType> result = alert.showAndWait();
    }

    public static boolean raisePasswordPrompt(String _userName) {
        Stage secondaryStage = new Stage();
        Group root = new Group();
        Scene scene = new Scene(root, 300, 300, Color.DARKGRAY);

        Dialog<String> alert = new Dialog<>();
        alert.setTitle("Enter Current Password");
        alert.setHeaderText("Please enter your current password to make these changes:");

        ButtonType confirm = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        alert.getDialogPane().getButtonTypes().addAll(confirm, ButtonType.CANCEL);

        // Create password input field
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("password");
        GridPane gridPane = new GridPane();
        gridPane.add(passwordField, 0, 0);

        // Set content and focus of user input to password field
        alert.getDialogPane().setContent(gridPane);
        Platform.runLater(passwordField::requestFocus);

        alert.setResultConverter(dialogButton -> {
            if (dialogButton == confirm) {
                return passwordField.getText();
            }
            return null;
        });


        Optional<String> result = alert.showAndWait();
        if (result.isPresent()) {
            String password = result.get();
            if (password.isBlank()) return false;

            User loginUser = User.attemptLogin(_userName, password);
            return (loginUser != null);
        }

        return false;
    }
}
