package io.github.cewilkie.dockerloadbalancer.userportal;

import io.github.cewilkie.dockerloadbalancer.loadbalancer.LoadBalancer;
import io.github.cewilkie.dockerloadbalancer.universal.Logger;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.sql.ResultSet;
import java.sql.SQLException;

public class UserHomepageController {
    // nonUI Elements
    private User currentUser = null;
    private Logger logger;
    
    @FXML
    private TableView dataTableView;

    @FXML
    private Button uploadLocalFileButton, secondaryButton;

    @FXML
    private TextField retrieveFileNameField, removeFileNameField;

    public UserHomepageController() {
        try {
            logger = new Logger(".logFile.txt");
        } catch (FileNotFoundException fnfe) {
            System.out.printf("Failed to open Logger '.logFile.txt'. Cause: %s", fnfe.getMessage());
        }
    }

    @FXML
    private void RefreshBtnHandler(ActionEvent event){

    }
        
    @FXML
    private void switchToPrimary() {
        // effectively log out
        logger.log("User %s has Logged Out.", currentUser.getID());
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
    private void retrieveCloudFile() {
        String fileName = retrieveFileNameField.getText();
        if (fileName.isBlank()) return; // no filename provided

        // Ensure file in remote storage
        sqliteDB db = new sqliteDB();
        boolean isRemote = db.checkFileRemote(currentUser.getID(), fileName, new int[]{1, 2});
        if (!isRemote) {
            UserInterfaceElements.dialogue("Failed to Retrieve File", "File specified is not remote.");
            return;
        }

        currentUser.instructLoadBalancer(LoadBalancer.UserFunctions.DOWNLOAD_FILE, fileName);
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
            UserInterfaceElements.dialogue("Failed to Remove File", "File specified is not remote.");
            return;
        }

        currentUser.instructLoadBalancer(LoadBalancer.UserFunctions.REMOVE_FILE, fileName);
        logger.log("User %d has requested file %s to be removed from File Servers.", currentUser.getID(), fileName);
    }

    @FXML
    private void uploadLocalFile() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select Local File for upload");
        File selectedFile = fileChooser.showOpenDialog(uploadLocalFileButton.getScene().getWindow());
        if(selectedFile == null) return; // no file provided

        // Ensure file belongs to user
        sqliteDB db = new sqliteDB();
        boolean isRemote = db.checkFileRemote(currentUser.getID(), selectedFile.getName(), new int[]{0, 2});
        if (!isRemote) {
            UserInterfaceElements.dialogue("Failed to Upload File", "File specified is not yours.");
            return;
        }

        // scp file to loadBalancer
        // all files expected to be in Java Proj Root
        ProcessBuilder transferFile = new ProcessBuilder("scp", selectedFile.getName(), "loadBalancer:~/NetBeansProjects/DockerLoadBalancer");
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
                    selectedFile.getName(), e.getMessage());
            UserInterfaceElements.dialogue("Failed to Upload File", "file transfer process failed unexpectedly.");
            return;
        }

        // Instruct LoadBalancer
        currentUser.instructLoadBalancer(LoadBalancer.UserFunctions.DOWNLOAD_FILE, selectedFile.getName());
        logger.log("User %d has requested file %s to be uploaded to File Servers.", currentUser.getID(), selectedFile.getName());
    }

    @FXML
    private void updateFileAccessPermissions() {

    }

    @FXML
    private void userTerminalInterface() {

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

        // Populates table with all Cloud / Local Files belonging to User
        dataTableView.getColumns().addAll(fileName, local, accessLevel);
        dataTableView.getItems().addAll(userFiles);
    }
}
