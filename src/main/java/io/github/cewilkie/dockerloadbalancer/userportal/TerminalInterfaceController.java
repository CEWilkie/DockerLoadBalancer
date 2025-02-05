package io.github.cewilkie.dockerloadbalancer.userportal;

import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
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
import java.util.concurrent.TimeUnit;

public class TerminalInterfaceController {
    User currentUser;
    Logger logger;
    File workingDirectory = null;

    @FXML private ComboBox<String> containerSelection;
    @FXML private TextField commandInput;
    @FXML private TextArea commandOutput;
    @FXML private Button commandButton;

    private String[] validCommands = new String[]{
            "ls", "mv", "cp", "cd", "mkdir", "ps", "whoami", "tree", "nano"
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

        // set working directory (and make if not exists)
        workingDirectory = new File("" + currentUser.getID());
        if (workingDirectory.isDirectory()) return;

        if (!workingDirectory.mkdir()) {
            logger.log("Failed to Set/Create User %d 's Working Directory", currentUser.getID());
        }

        writeOutput("");
    }

    @FXML
    private void executeCommand() {
        String commandStr = commandInput.getText().strip();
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
        // nano, mv, cp, mkdir

        if (Objects.equals(cmdArg, "ls")) executeCommand("wsl " + commandStr);
//        else if (Objects.equals(cmdArg, "tree")) executeCommand(commandStr);
        else if (Objects.equals(cmdArg, "ps")) executeCommand("wsl " + commandStr);
        else if (Objects.equals(cmdArg, "whoami")) whoami();
        else if (Objects.equals(cmdArg, "cd")) cd(commandStr);
        else if (Objects.equals(cmdArg, "mkdir")) executeCommand("wsl " + commandStr);
        else if (Objects.equals(cmdArg, "mv")) mv(commandStr);
        else if (Objects.equals(cmdArg, "cp")) cp(commandStr);
        else if (Objects.equals(cmdArg, "nano")) nano(commandStr);

        commandInput.clear();
    }

    private String currentDirectoryStr() {
        // split abs path on userDir
        String workingPath =  workingDirectory.getAbsolutePath().split("" + currentUser.getID(), 2)[1];
        return String.format("%d\\%s", currentUser.getID(), workingPath);
    }

    private void writeCommand(String _commandStr) {
        // split abs path on userDir
        commandOutput.appendText(String.format("%s #%s\n", currentDirectoryStr(), _commandStr));
        commandOutput.setScrollTop(1.0); // scroll to bottom
    }

    private void writeOutput(String _msg) {
        commandOutput.appendText(String.format("%s #%s\n", currentDirectoryStr(), _msg));
        commandOutput.setScrollTop(1.0); // scroll to bottom
    }

    private boolean executeCommand(String _commandStr) {
        writeCommand(_commandStr);

        String[] args = _commandStr.split("\\s+");
        ProcessBuilder process = new ProcessBuilder(args);
        process.directory(workingDirectory);

        try {
            Process p = process.start();
            if (!p.waitFor(3L, TimeUnit.SECONDS)) {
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

    private void executeRemoteCommand(String _remoteName, String _commandStr) {
        JSch remoteExecutor = new JSch();
        Session session;

        String[] remoteArgs = _remoteName.split("@", 2);

        try {
            // set host and ssh links for container
            remoteExecutor.setKnownHosts("/home/ntu-user/.ssh/known_hosts");
            session = remoteExecutor.getSession(remoteArgs[0], remoteArgs[1], 22);
            session.setPassword("ntu-user");

            // Connect to remote
            session.connect();
        } catch (JSchException je) {
            return;
        }
    }

    private void whoami() {
        String result = String.format("[%s | ID] | [%s | %d]",
                (currentUser.isAdmin() ? "ADMIN" : "USER"), currentUser.getName(), currentUser.getID());
        writeCommand("whoami");
        writeOutput(result);
    }

    private void cd(String _commandStr) {
        writeCommand(_commandStr);

        String[] args = _commandStr.split("\\s+", 2);
        if (args.length == 1) { // do nothing as no path
            writeOutput("");
            return;
        }

        // Handle moving through tree
        String[] moves = args[1].split("/");
        for (String move : moves) {
            // Move to parent dir only if not at root dir
            if (move.equals("..")) {
                if (!workingDirectory.getName().equals("" + currentUser.getID()))
                    workingDirectory = workingDirectory.getParentFile();
            }

            // Move to subdir
            else {
                File workingDir = new File(workingDirectory.getAbsolutePath() + "/" + move);
                if (workingDir.isDirectory()) {
                    workingDirectory = workingDir;
                }
                else {
                    writeOutput("Directory " + workingDir.getName() + " not found");
                    break;
                }
            }
        }

        writeOutput("");
    }

    private void mv(String _commandStr) {

    }

    private void cp(String _commandStr) {

    }

    private void nano(String _commandStr) {
        executeCommand(_commandStr);
    }


}