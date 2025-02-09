package io.github.cewilkie.dockerloadbalancer.userportal;

import io.github.cewilkie.dockerloadbalancer.universal.Logger;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

import java.io.File;
import java.io.FileNotFoundException;

public class FileShareController {
    User currentUser = null;
    File selectedFile = null;
    Logger logger;

    public FileShareController() {
        try {
            logger = new Logger(".logFile.txt");
        } catch (FileNotFoundException fnfe) {
            System.out.printf("Failed to open Logger '.logFile.txt'. Cause: %s", fnfe.getMessage());
        }
    }

    @FXML private Button returnToHomepageButton, selectShareFileButton;
    @FXML private TextField shareWithUserName, fileNameInput;
    @FXML private CheckBox sharedUserCanWrite, sharedUserCanRead;
    @FXML private TableView dataTableView;

    @FXML
    private void validateFile() {
        selectedFile = null;

        String fileName = fileNameInput.getText();
        if (fileName.isBlank()) {
            UserInterfaceElements.raiseError("Failed to Select File", "No file name has been specified");
            return;
        }


        // no file found
        sqliteDB db = new sqliteDB();
        if (!db.fileExists(currentUser.getID(), fileName)) {
            UserInterfaceElements.raiseError("File Not Found",
                    "This file was not found in the database. Try refreshing the database on the homepage");
            return;
        }

        // ensure user owns file
        boolean ownsFile = db.userOwnsFile(currentUser.getID(), fileName);
        if (!ownsFile) {
            UserInterfaceElements.raiseError("Cannot Share File","This file is not owned by you, " +
                    "and so you cannot edit its permissions or share it");
            return;
        }
        // ensure file is remote
        boolean remote = db.checkFileRemote(currentUser.getID(), fileName, new int[]{1, 2});
        if (!remote) {
            UserInterfaceElements.raiseError("Cannot Share File", "File must be uploaded to remote" +
                    "fileContainers before it can be shared.");
            return;
        }

        selectedFile = new File(fileName);
        UserInterfaceElements.raiseConfirm("File Valid!", "");
    }

    private User validateUsername(String _username) {
        // no name input
        if (_username.isBlank()) {
            UserInterfaceElements.raiseError("No User Specified", "Please enter a valid Username");
            return null;
        }

        // Get User Id
        sqliteDB db = new sqliteDB();
        int userID = db.getUserID(_username);
        if (userID == -1) {
            // invalid userName
            UserInterfaceElements.raiseError("Invalid User Name", "the username specified is not " +
                    "valid. Please check the username spelling.");
            return null;
        }

        // valid user
        return new User(userID, _username, false);
    }

    @FXML
    private void shareFile() {
        if (selectedFile == null) {
            UserInterfaceElements.raiseError("Cannot Share File","No File has been Selected");
            return;
        }

        // Validate Username Input
        String username = shareWithUserName.getText();
        User shareUser = validateUsername(username);
        if (shareUser == null) return;

        // ensure user has not already been shared the file
        sqliteDB db = new sqliteDB();
        if (db.fileExists(shareUser.getID(), selectedFile.getName())) {
            UserInterfaceElements.raiseError("Cannot Share File", "User has already been shared this file");
            return;
        }

        // Ensure the user sharing the file is the file creator
        if (!db.userOwnsFile(currentUser.getID(), selectedFile.getName())) {
            UserInterfaceElements.raiseError("Cannot Share File", "Only the file creator can share a file");
            return;
        }

        // Determine new Access Level
        boolean read = sharedUserCanRead.isSelected();
        boolean write = sharedUserCanWrite.isSelected();
        UserFile.AccessLevel accessLevel = UserFile.AccessLevel.HIDDEN;

        if (read && write) accessLevel = UserFile.AccessLevel.READWRITE;
        else if (read) accessLevel = UserFile.AccessLevel.READONLY;
        else if (write) accessLevel = UserFile.AccessLevel.WRITEONLY;

        boolean shareSuccess = db.addUserFile(shareUser.getID(), selectedFile.getName(),
                accessLevel.ordinal(), 1, currentUser.getID());
        if (shareSuccess) {
            UserInterfaceElements.raiseConfirm("File Shared", "User " + username + " has recieved the file: " + selectedFile.getName());
        }
        else UserInterfaceElements.raiseError("Cannot Share File", "Encountered an unexpected Error whilst sharing the file.");
    }

    @FXML
    private void unshareFile() {
        if (selectedFile == null) {
            UserInterfaceElements.raiseError("Cannot Unshare File","No File has been Selected");
            return;
        }

        // Validate Username Input
        String username = shareWithUserName.getText();
        User shareUser = validateUsername(username);
        if (shareUser == null) return;

        // ensure user has already been shared the file
        sqliteDB db = new sqliteDB();
        if (!db.fileExists(shareUser.getID(), selectedFile.getName())) {
            UserInterfaceElements.raiseError("Cannot Unshare File", "User has not been shared this file");
            return;
        }

        // Ensure the user unsharing the file is the file creator
        if (!db.userOwnsFile(currentUser.getID(), selectedFile.getName())) {
            UserInterfaceElements.raiseError("Cannot Unshare File", "Only the file creator can share / unshare a file");
            return;
        }

        boolean success = db.removeUserFile(shareUser.getID(), selectedFile.getName());
        if (!success) {
            UserInterfaceElements.raiseError("Unshared File",
                    "User " + shareUser.getName() + " No longer can access file " + selectedFile.getName());
        }
        else UserInterfaceElements.raiseError("Failed to Unshare File",
                "Encountered an unexpected Error whilst unsharing the file");
    }

    @FXML
    private void updateUserPermissions() {
        boolean read = sharedUserCanRead.isSelected();
        boolean write = sharedUserCanWrite.isSelected();

        // Validate Username Input
        String username = shareWithUserName.getText();
        User shareUser = validateUsername(username);
        if (shareUser == null) return;

        if (selectedFile == null) {
            UserInterfaceElements.raiseError("Select File to Share", "You have not yet selected a " +
                    "valid file to share.");
            return; // no selected file to change permissions for
        }

        // Ensure user has file
        sqliteDB db = new sqliteDB();
        if (!db.fileExists(shareUser.getID(), selectedFile.getName())) {
            String msg = String.format("The specified user [%s] does not have the file [%s] shared with them. Please share the file first.",
                    shareUser.getName(), selectedFile.getName());
            UserInterfaceElements.raiseError("Failed to Change Permissions", msg);
            return;
        }

        // Determine new Access Level
        UserFile.AccessLevel accessLevel;
        if (read && write) accessLevel = UserFile.AccessLevel.READWRITE;
        else if (read) accessLevel = UserFile.AccessLevel.READONLY;
        else if (write) accessLevel = UserFile.AccessLevel.WRITEONLY;
        else accessLevel = UserFile.AccessLevel.HIDDEN;

        db.updateUserFilePermissions(accessLevel.ordinal(), selectedFile.getName(), shareUser.getID());
        UserInterfaceElements.raiseError(shareUser.getName() + "'s Access Permissions Changed",
                String.format("That user can: %s Write, %s Read for the file: %s.", write ? "" : "not", read ? "" : "not", selectedFile.getName()));
    }

    @FXML
    private void returnToHomepage() {
        Stage secondaryStage = new Stage();
        Stage primaryStage = (Stage) returnToHomepageButton.getScene().getWindow();
        try {
            // Move To File Sharing Page
            FXMLLoader loader = new FXMLLoader();
            loader.setLocation(getClass().getResource("userhomepage.fxml"));
            Parent root = loader.load();

            UserHomepageController homepageController = loader.getController();
            homepageController.initialise(currentUser);

            Scene scene = new Scene(root, 640, 480);
            secondaryStage.setScene(scene);
            secondaryStage.setTitle("Welcome User " + currentUser.getName());
            secondaryStage.show();
            primaryStage.close();

            currentUser = null;
        } catch (Exception e) {
            logger.log("Failed to return to User Homepage Page. Cause: %s", e.getMessage());
        }
    }

    public void initialise(User _user) {
        currentUser = _user;

        // Populate Table with Files that have been shared to others
        ObservableList<UserFile> sharedFiles = new sqliteDB().getSharedFiles(currentUser.getID());

        // File, Local or Remote, Access Level
        TableColumn<UserFile, String> fileName = new TableColumn<>("FileName");
        fileName.setCellValueFactory(new PropertyValueFactory<>("name"));
        TableColumn<UserFile, String> accessLevel = new TableColumn<>("Access Level");
        accessLevel.setCellValueFactory(new PropertyValueFactory<>("accessLevel"));
        TableColumn<UserFile, String> sharedWith = new TableColumn<>("Shared With");
        sharedWith.setCellValueFactory(new PropertyValueFactory<>("ownerName"));

        // Populates table with all Cloud / Local Files belonging to User
        dataTableView.getColumns().addAll(fileName, accessLevel, sharedWith);
        dataTableView.getItems().addAll(sharedFiles);

        // Add listener to fileName input
        // selectedFile becomes null on fileName text change
        fileNameInput.textProperty().addListener((observable) -> {
            selectedFile = null;
        });
    }
}
