package io.github.cewilkie.dockerloadbalancer.userportal;

import io.github.cewilkie.dockerloadbalancer.loadbalancer.LoadBalancer;
import io.github.cewilkie.dockerloadbalancer.universal.Logger;
import java.io.File;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

import java.io.FileNotFoundException;
import java.io.IOException;

public class UserHomepageController {
    // nonUI Elements
    private User currentUser = null;
    private Logger logger;
    
    @FXML
    private TableView dataTableView;

    @FXML
    private Button uploadLocalFileButton, secondaryButton;

    @FXML
    private TextField retrieveFileNameField, removeFileNameField, uploadFileNameField;

    public UserHomepageController() {
        try {
            logger = new Logger(".logFile.txt");
        } catch (FileNotFoundException fnfe) {
            System.out.printf("Failed to open Logger '.logFile.txt'. Cause: %s", fnfe.getMessage());
        }
    }
        
    @FXML
    private void switchToPrimary() {
        // effectively log out
        logger.log("User %s has Logged Out.", currentUser.getID());
        currentUser.logOut();
        currentUser = null;

        Stage secondaryStage = new Stage();
        Stage primaryStage = (Stage) secondaryButton.getScene().getWindow();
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

    @FXML
    private void switchToInfoPage() {
        Stage secondaryStage = new Stage();
        Stage primaryStage = (Stage) secondaryButton.getScene().getWindow();
        try {
            // Return to Login page
            FXMLLoader loader = new FXMLLoader();
            loader.setLocation(getClass().getResource("userinfopage.fxml"));
            Parent root = loader.load();

            UserInfoPageController infoPageController = loader.getController();
            infoPageController.initialise(currentUser);

            Scene scene = new Scene(root, 640, 480);
            secondaryStage.setScene(scene);
            secondaryStage.setTitle("User Details for " + currentUser.getName());
            secondaryStage.show();
            primaryStage.close();

            currentUser = null;
        } catch (Exception e) {
            logger.log("Failed to return to User Info Page. Cause: %s", e.getMessage());
        }
    }

    @FXML
    private void updateFileAccessPermissions() {
        Stage secondaryStage = new Stage();
        Stage primaryStage = (Stage) secondaryButton.getScene().getWindow();
        try {
            // Move To File Sharing Page
            FXMLLoader loader = new FXMLLoader();
            loader.setLocation(getClass().getResource("userfilesharepage.fxml"));
            Parent root = loader.load();

            // Initialise with current User
            FileShareController controller = loader.getController();
            controller.initialise(currentUser);

            Scene scene = new Scene(root, 640, 480);
            secondaryStage.setScene(scene);
            secondaryStage.setTitle("Share Files");
            secondaryStage.show();
            primaryStage.close();

        } catch (Exception e) {
            logger.log("Failed to load File Permissions Page. Cause: %s", e.getMessage());
        }
    }

    @FXML
    private void userTerminalInterface() {
        Stage secondaryStage = new Stage();
        Stage primaryStage = (Stage) secondaryButton.getScene().getWindow();
        try {
            // Move To Terminal Interface Page
            FXMLLoader loader = new FXMLLoader();
            loader.setLocation(getClass().getResource("userterminalpage.fxml"));
            Parent root = loader.load();

            // Initialise with current User
            TerminalInterfaceController controller = loader.getController();
            controller.initialise(currentUser);

            Scene scene = new Scene(root, 640, 480);
            secondaryStage.setScene(scene);
            secondaryStage.setTitle("User Terminal");
            secondaryStage.show();
            primaryStage.close();

        } catch (Exception e) {
            logger.log("Failed to load User Terminal Page. Cause: %s", e.getMessage());
        }
    }


    public void initialise(User _user) {
        // Assign logged in user
        currentUser = _user;

        // Retrieve Cloud and Local User Files
        sqliteDB myObj = new sqliteDB();
        ObservableList<UserFile> userFiles = myObj.getUserFiles(currentUser.getID());

        // File, Local or Remote, Access Level
        TableColumn<UserFile, String> fileName = new TableColumn<>("FileName");
        fileName.setCellValueFactory(new PropertyValueFactory<>("name"));
        TableColumn<UserFile, String> local = new TableColumn<>("Local File?");
        local.setCellValueFactory(new PropertyValueFactory<>("local"));
        TableColumn<UserFile, String> accessLevel = new TableColumn<>("Access Level");
        accessLevel.setCellValueFactory(new PropertyValueFactory<>("accessLevel"));
        TableColumn<UserFile, String> originalOwner = new TableColumn<>("Original Creator");
        originalOwner.setCellValueFactory(new PropertyValueFactory<>("creatorName"));

        // Populates table with all Cloud / Local Files belonging to User
        dataTableView.getColumns().addAll(fileName, local, accessLevel, originalOwner);
        dataTableView.getItems().addAll(userFiles);
    }

    @FXML
    private void retrieveCloudFile() {
        String fileName = retrieveFileNameField.getText();
        if (fileName.isBlank()) return; // no filename provided

        // Ensure file in remote storage
        sqliteDB db = new sqliteDB();
        boolean isRemote = db.checkFileRemote(currentUser.getID(), fileName, new int[]{1, 2});
        if (!isRemote) {
            UserInterfaceElements.raiseError("Failed to Retrieve File", "File specified is not remote.");
            return;
        }

        // Ensure user can access file
        int creatorID = db.userHasFilePermissions(currentUser.getID(), fileName, new int[]{1, 3});
        if (creatorID == -1) {
            UserInterfaceElements.raiseError("Failed to Download File", "You do not have the write permissions required" +
                    " to upload this file.");
            return;
        }

        if (creatorID != currentUser.getID()) {
            currentUser.instructLoadBalancer(creatorID, LoadBalancer.UserFunctions.DOWNLOAD_FILE, fileName);
        } else {
            currentUser.instructLoadBalancer(LoadBalancer.UserFunctions.DOWNLOAD_FILE, fileName);
        }
        
        UserInterfaceElements.raiseConfirm("Requested File Successful", "The requested file will be " +
                "automatically downloaded to your home directory soon");
        logger.log("User %d has requested file %s from File Servers.", currentUser.getID(), fileName);
    }

    @FXML
    private void removeCloudFile() {
        String fileName = removeFileNameField.getText();
        if (fileName.isBlank()) return; // no filename provided

        // Ensure file in remote storage
        sqliteDB db = new sqliteDB();
        boolean isRemote = db.checkFileRemote(currentUser.getID(), fileName, new int[]{1, 2});
        if (!isRemote) {
            UserInterfaceElements.raiseError("Failed to Remove File", "File specified is not remote.");
            return;
        }

        // Ensure user is the creator of the file
        if (!db.userOwnsFile(currentUser.getID(), fileName)) {
            UserInterfaceElements.raiseError("Failed to Remove File", "Only the creator of files can remove them");
            return;
        }

        currentUser.instructLoadBalancer(LoadBalancer.UserFunctions.REMOVE_FILE, fileName);
        logger.log("User %d has requested file %s to be removed from File Servers.", currentUser.getID(), fileName);
    }

    @FXML
    private void uploadLocalFile() {
        String fileName = uploadFileNameField.getText();
        if(fileName.isBlank()) return; // no file provided

        File userFile = new File("../../" + currentUser.getID() + "/" + fileName);
        if (!userFile.exists()) {
            UserInterfaceElements.raiseError("Failed to find File", 
                    "Please ensure you use a relative path for the file from your userDirectory root");
            return;
        }
        
        // Ensure file is locally stored (non-req)
        sqliteDB db = new sqliteDB();
//        boolean isLocal = db.checkFileRemote(currentUser.getID(), userFile.getName(), new int[]{0, 2});
//        if (!isLocal) {
//            UserInterfaceElements.raiseError("Failed to Upload File", "File specified is not stored locally!");
//            return;
//        }

        // Ensure user has permissions to write to file, else cannot upload
        int creatorID = db.userHasFilePermissions(currentUser.getID(), userFile.getName(), new int[]{2, 3});
        if (creatorID == -1) {
            UserInterfaceElements.raiseError("Failed to Upload File", "You do not have the write permissions required" +
                    " to upload this file.");
            return;
        }
        
        // scp file to loadBalancer
        // uses absolute path of file to avoid issues with transfer from non-root files
        // change destination file name to add prefix userID
        String destination = "loadBalancer:~/NetBeansProjects/DockerLoadBalancer/" + creatorID + "_" + userFile.getName();
        ProcessBuilder transferFile = new ProcessBuilder("scp", userFile.getAbsolutePath(), destination);
        try {
            // scps the encrypted fileChunk into the load balancer
            Process process = transferFile.start();
            if (process.waitFor() != 0) {
                byte[] errBytes = process.getErrorStream().readAllBytes();
                String errStr = new String(errBytes);
                throw new IOException(errStr);
            }
        } catch (Exception e) {
            logger.log("Failed to upload file %s from UserPortal to LoadBalancer. Cause: %s",
                    fileName, e.getMessage());
            UserInterfaceElements.raiseError("Failed to Upload File", "An unexpected error occured whilst attempting to transfer");
            return;
        }

        // Instruct LoadBalancer
        if (creatorID != currentUser.getID()) {
            User creator = new User(creatorID, "", false);
            creator.instructLoadBalancer(LoadBalancer.UserFunctions.UPLOAD_FILE, fileName);
        } else {
            currentUser.instructLoadBalancer(LoadBalancer.UserFunctions.UPLOAD_FILE, fileName);
        }
        
        logger.log("User %d has requested file %s to be uploaded to File Servers.", creatorID, userFile.getName());
        UserInterfaceElements.raiseConfirm("Upload Sent!", "");
    }
}
