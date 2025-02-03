package io.github.cewilkie.dockerloadbalancer.userportal;

import io.github.cewilkie.dockerloadbalancer.universal.Logger;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

import java.io.FileNotFoundException;

public class UserInfoPageController {
    User currentUser = null;
    Logger logger;

    public UserInfoPageController() {
        try {
            logger = new Logger(".logFile.txt");
        } catch (FileNotFoundException fnfe) {

        }
    }

    @FXML private Button switchToHomepageButton;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private TableView userInfoTable;

    @FXML
    private void switchToHomepage() {
        Stage secondaryStage = new Stage();
        Stage primaryStage = (Stage) switchToHomepageButton.getScene().getWindow();
        try {
            // Return to Login page
            FXMLLoader loader = new FXMLLoader();
            loader.setLocation(getClass().getResource("userhomepage.fxml"));
            Parent root = loader.load();

            UserHomepageController userHomepageController = loader.getController();
            userHomepageController.initialise(currentUser);

            Scene scene = new Scene(root, 640, 480);
            secondaryStage.setScene(scene);
            secondaryStage.setTitle("Welcome User " + currentUser.getName());
            secondaryStage.show();
            primaryStage.close();

            currentUser = null;
        } catch (Exception e) {
            logger.log("Failed to return to Homepage Page. Cause: %s", e.getMessage());
        }
    }

    private boolean validateCurrentPassword() {
        boolean success = UserInterfaceElements.raisePasswordPrompt(currentUser.getName());
        if (!success) {
            UserInterfaceElements.raiseError("Wrong Password", "Make sure to enter your current " +
                    "password to save any changes.");
        }
        return success;
    }

    @FXML
    private void updateUsername() {
        String username = usernameField.getText();

        // Validate input
        if (username.isBlank() || username.length() > 30) {
            UserInterfaceElements.raiseError("Please enter a valid New Username",
                    "Username cannot be blank or more than 30 characters");
            return;
        }

        // Validate Unique
        sqliteDB db = new sqliteDB();
        if (db.getUserID(username) != -1) {
            UserInterfaceElements.raiseError("Username is already taken!",
                    "Usernames must be unique, and this name is already in use.");
            return;
        }

        if (validateCurrentPassword()) {
            db.userChangeName(currentUser.getID(), username);
            UserInterfaceElements.raiseConfirm("Username changed Successfully!", "");
            logger.log("User %d has changed their Username from %s to %s.", currentUser.getID(),
                    currentUser.getName(), username);

            // update currentUser class
            currentUser = new User(currentUser.getID(), username, currentUser.isAdmin());
            refreshUserInfo();
        }
    }

    @FXML
    private void updatePassword() {
        String password = passwordField.getText();

        // Validate input
        if (password.isBlank()) {
            UserInterfaceElements.raiseError("Please enter a valid New Password", "");
            return;
        }

        if (validateCurrentPassword()) {
            try {
                sqliteDB db = new sqliteDB();
                db.userChangePassword(currentUser.getID(), db.generateSecurePassword(password));
            } catch (Exception e) {}

            UserInterfaceElements.raiseConfirm("Password changed Successfully!", "");
            logger.log("User %d has changed their Password.", currentUser.getID());
            refreshUserInfo();
        }
    }

    @FXML
    private void deleteAccount() {
        if (!validateCurrentPassword()) return;

        // Remove User and References from Database
        sqliteDB db = new sqliteDB();
        db.removeUser(currentUser.getID());
        UserInterfaceElements.raiseConfirm("User Account Deleted!",
                "Returning to Login Screen");

        // Log
        logger.log("User %s has Deleted their account.", currentUser.getName());
        currentUser = null;

        Stage secondaryStage = new Stage();
        Stage primaryStage = (Stage) passwordField.getScene().getWindow();
        try {
            // Return to Login page
            FXMLLoader loader = new FXMLLoader();
            loader.setLocation(getClass().getResource("login.fxml"));
            Parent root = loader.load();

            Scene scene = new Scene(root, 640, 480);
            secondaryStage.setScene(scene);
            secondaryStage.setTitle("Login");
            secondaryStage.show();
            primaryStage.close();

        } catch (Exception e) {
            logger.log("Failed to return to Login Page. Cause: %s", e.getMessage());
        }
    }

    private void refreshUserInfo() {
        userInfoTable.getItems().clear();
        userInfoTable.getItems().add(currentUser);
    }

    public void initialise(User _currentUser) {
        currentUser = _currentUser;

        TableColumn<User, String> userID = new TableColumn<>("ID");
        userID.setCellValueFactory(new PropertyValueFactory<>("iD"));
        TableColumn<User, String> userName = new TableColumn<>("Username");
        userName.setCellValueFactory(new PropertyValueFactory<>("name"));
        TableColumn<User, Boolean> userAdmin = new TableColumn<>("Admin");
        userAdmin.setCellValueFactory(new PropertyValueFactory<>("admin"));

        userInfoTable.getColumns().addAll(userID, userName, userAdmin);
        userInfoTable.getItems().add(currentUser);
    }
}
