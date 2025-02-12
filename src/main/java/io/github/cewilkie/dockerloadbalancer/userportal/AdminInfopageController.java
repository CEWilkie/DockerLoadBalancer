package io.github.cewilkie.dockerloadbalancer.userportal;

import io.github.cewilkie.dockerloadbalancer.loadbalancer.LoadBalancer;
import io.github.cewilkie.dockerloadbalancer.universal.Logger;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;

public class AdminInfopageController {
    Logger logger;
    User currentUser = null;

    @FXML private Button returnToTerminal, refreshContainerHealth;
    @FXML private TableView fileContainerInfoTable;
    @FXML private TextArea logText;
    @FXML private TextField logShowLines, containerInfoRefreshTime;

    public AdminInfopageController() {
        try {
            logger = new Logger(".logFile.txt");
        } catch (FileNotFoundException fnfe) {
            System.out.printf("Failed to create Logger for Admin Info Page. Cause: %s", fnfe.getMessage());
        }
    }

    public void initialise(User _currentUser) {
        currentUser = _currentUser;

        TableColumn<FileContainerInfo, Integer> containerIDs = new TableColumn<>("Container ID");
        containerIDs.setCellValueFactory(new PropertyValueFactory<>("containerID"));
        TableColumn<FileContainerInfo, Integer> totalTasks = new TableColumn<>("Total Tasks");
        totalTasks.setCellValueFactory(new PropertyValueFactory<>("totalTasks"));
        TableColumn<FileContainerInfo, Integer> totalTaskTimes = new TableColumn<>("Total Task Time");
        totalTaskTimes.setCellValueFactory(new PropertyValueFactory<>("totalTaskTime"));
        TableColumn<FileContainerInfo, Integer> taskLoad = new TableColumn<>("% Task Load");
        taskLoad.setCellValueFactory(new PropertyValueFactory<>("taskLoad"));
        TableColumn<FileContainerInfo, String> containerHealths = new TableColumn<>("Health Status");
        containerHealths.setCellValueFactory(new PropertyValueFactory<>("healthStatus"));

        fileContainerInfoTable.getItems().clear();
        fileContainerInfoTable.getColumns().clear();
        fileContainerInfoTable.getColumns().addAll(containerIDs, totalTasks, totalTaskTimes, taskLoad, containerHealths);
    }

    @FXML
    private void loadTerminalPage() {
        Stage secondaryStage = new Stage();
        Stage primaryStage = (Stage) returnToTerminal.getScene().getWindow();
        try {
            // Move To File Sharing Page
            FXMLLoader loader = new FXMLLoader();
            loader.setLocation(getClass().getResource("userterminalpage.fxml"));
            Parent root = loader.load();

            // Initialise with current User
            TerminalInterfaceController controller = loader.getController();
            controller.initialise(currentUser);

            Scene scene = new Scene(root, 846, 480);
            secondaryStage.setScene(scene);
            secondaryStage.setTitle("User Terminal");
            secondaryStage.show();
            primaryStage.close();

            currentUser = null;
        } catch (Exception e) {
            logger.log("Failed to load Admin Info Page. Cause: %s", e.getMessage());
        }
    }

    @FXML
    private void getFileContainerStatus() {
        boolean success = currentUser.instructLoadBalancer(LoadBalancer.UserFunctions.RETURN_CONTAINER_STATUS, "_._");
        if (!success) {
            UserInterfaceElements.raiseError("Failed to Get Statuses",
                    "Failed to send message to Load Balancer");
            return;
        }

        // refresh File Container Statuses
        ArrayList<FileContainerInfo> containerStatuses = currentUser.retrieveContainerStatuses();
        fileContainerInfoTable.getItems().clear();
        fileContainerInfoTable.getItems().addAll(containerStatuses);

        containerInfoRefreshTime.clear();
        String dateStr = new SimpleDateFormat("dd-MM HH:mm:ss").format(new Date());
        containerInfoRefreshTime.setText(dateStr);
    }

    @FXML
    private void refreshLogsPane() {
        logText.clear();

        if (logger == null) {
            UserInterfaceElements.raiseError("Cannot Open logFile", "Log File does not exist");
            return;
        }

        File logFile = new File(logger.getLogFileName());
        try {
            FileReader fr = new FileReader(logFile);
            BufferedReader br = new BufferedReader(fr);

            String line;
            while ((line = br.readLine()) != null) {
                logText.appendText(line + "\n");
            }

        } catch (IOException e) { /* This will not occur*/ }
    }
}
