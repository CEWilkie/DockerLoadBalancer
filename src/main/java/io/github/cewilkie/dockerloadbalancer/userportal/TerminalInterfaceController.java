package io.github.cewilkie.dockerloadbalancer.userportal;

import io.github.cewilkie.dockerloadbalancer.universal.Logger;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.*;
import java.util.Objects;

public class TerminalInterfaceController {
    User currentUser;
    Logger logger;

    @FXML private ComboBox<String> containerSelection;
    @FXML private TextField commandInput;
    @FXML private TextArea commandOutput;
    @FXML private Button commandButton;

    private String[] validCommands = new String[]{
            "ls", "mv", "cp", "mkdir", "ps", "whoami", "tree", "nano"
    };

    public TerminalInterfaceController() {
        try {
            logger = new Logger(".logFile.txt");
        } catch (FileNotFoundException fnfe) {
            System.out.printf("Failed to create logger for Terminal Interface. Cause: %s\n", fnfe.getMessage());
        }
    }

    @FXML
    private void returnToHomepage() {
        Stage secondaryStage = new Stage();
        Stage primaryStage = (Stage) commandButton.getScene().getWindow();
        try {
            // Move To File Sharing Page
            FXMLLoader loader = new FXMLLoader();
            loader.setLocation(getClass().getResource("userhomepage.fxml"));
            Parent root = loader.load();

            // Initialise with current User
            FileShareController controller = loader.getController();
            controller.initialise(currentUser);

            Scene scene = new Scene(root, 640, 480);
            secondaryStage.setScene(scene);
            secondaryStage.setTitle("Welcome User " + currentUser.getName());
            secondaryStage.show();
            primaryStage.close();

            currentUser = null;
        } catch (Exception e) {
            logger.log("Failed to load User HomePage. Cause: %s", e.getMessage());
        }
    }

    public void initialise(User _currentUser) {
        currentUser = _currentUser;

        // populate containerSelection
        containerSelection.getItems().clear();
        containerSelection.getItems().addAll("Local", "Load Balancer");
    }

    @FXML
    private void executeCommand() {
        String commandStr = commandInput.getText();
        if (commandStr.isBlank()) {
            UserInterfaceElements.raiseError("Invalid Command",
                    "Please use the valid commands shown on the right");
            return;
        }

        // split cmd, check valid
        String cmdArg = commandStr.split("\\s", 2)[0];
        boolean valid = false;
        for (String cmd : validCommands) {
            if (Objects.equals(cmd, cmdArg)) {
                valid = true;
                break;
            }
        }

        if (!valid) {
            UserInterfaceElements.raiseError("Invalid Command",
                    "Please use the valid commands shown on the right");
            return;
        }

        // Do command
        if (Objects.equals(cmdArg, "ls")) ls(commandStr);
        else if (Objects.equals(cmdArg, "tree")) tree(commandStr);

    }

    private void writeCommand(String _commandStr) {
        commandOutput.appendText(String.format("%s #%s\n", currentUser.getName(), _commandStr));
        commandOutput.setScrollTop(1.0); // scroll to bottom
    }

    private void writeOutput(String _msg) {
        commandOutput.appendText(_msg + "\n");
        commandOutput.setScrollTop(1.0); // scroll to bottom
    }

    private boolean executeCommand(String _commandStr) {
        writeCommand(_commandStr);
        String[] args = _commandStr.split("\\s+");
        ProcessBuilder process = new ProcessBuilder(args);
        try {
            Process p = process.start();
            if (p.waitFor() != 0) {
                byte[] errBytes = p.getErrorStream().readAllBytes();
                String errStr = new String(errBytes);
                throw new IOException(errStr);
            }

            // Process Success, Get Output
            InputStream is = p.getInputStream();
            BufferedInputStream br = new BufferedInputStream(is);
            writeOutput(new String(br.readAllBytes()));

            return true;
        } catch (Exception e) {
            writeCommand("ERROR: " + e.getMessage());
            return false;
        }
    }

    private void ls(String _commandStr) {
        // Validate

        if (!executeCommand(_commandStr)) {
            //
        }


    }

    private void tree(String _commandStr) {
        executeCommand(_commandStr);
    }

}
