package io.github.cewilkie.dockerloadbalancer.userportal;

import com.jcraft.jsch.*;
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
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class TerminalInterfaceController {
    User currentUser;
    Logger logger;
    File workingDirectory = null;

    @FXML private ComboBox<String> containerSelection;
    @FXML private TextField commandInput;
    @FXML private TextArea commandOutput;
    @FXML private Button commandButton, adminPageButton;

    private final String[] validCommands = new String[]{
            "ls", "mv", "cp", "cd", "mkdir", "ps", "whoami", "tree", "nano", "rm"
    };

    private ArrayList<String> validContainers = new ArrayList<>(
            Arrays.asList("Local", "LoadBalancer", "fileContainer1", "fileContainer2", "fileContainer3",
                    "fileContainer4"));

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
            UserHomepageController controller = loader.getController();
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

    @FXML
    private void loadAdminPage() {
        Stage secondaryStage = new Stage();
        Stage primaryStage = (Stage) adminPageButton.getScene().getWindow();
        try {
            // Move To File Sharing Page
            FXMLLoader loader = new FXMLLoader();
            loader.setLocation(getClass().getResource("admininfopage.fxml"));
            Parent root = loader.load();

            // Initialise with current User
            AdminInfopageController controller = loader.getController();
            controller.initialise(currentUser);

            Scene scene = new Scene(root, 846, 480);
            secondaryStage.setScene(scene);
            secondaryStage.setTitle("Admin Window");
            secondaryStage.show();
            primaryStage.close();

            currentUser = null;
        } catch (Exception e) {
            logger.log("Failed to load Admin Info Page. Cause: %s", e.getMessage());
        }
    }

    public void initialise(User _currentUser) {
        currentUser = _currentUser;

        // set working directory (and make if not exists) to ~/[userID]
        Paths.get("~/", "" + currentUser.getID());
        workingDirectory = new File("../../" + currentUser.getID());
        if (!workingDirectory.isDirectory()) {
            if (!workingDirectory.mkdir()) {
                logger.log("Failed to Set/Create User %d 's Working Directory", currentUser.getID());
            }
        }

        // Button to open FileContainer HealthChecking / Logs
        adminPageButton.setVisible(currentUser.isAdmin());

        // Reset command output
        commandInput.clear();
        commandOutput.clear();
        writeOutput("");

        // Populate containerSelection
        containerSelection.getItems().clear();
        containerSelection.setValue(validContainers.get(0));

        if (currentUser.isAdmin()) {
            containerSelection.getItems().addAll(validContainers);
        }
    }

    @FXML
    private void openRemoteFromSelection() {
        System.out.printf("%s", containerSelection.getValue());
    }

    @FXML
    private void executeCommand() {
        String commandStr = commandInput.getText().strip();
        if (commandStr.isBlank()) {
            UserInterfaceElements.raiseError("Invalid Command",
                    "Please use the valid commands shown on the right");
            return;
        }

        // Admin is executing remotely (container != "Local")
        if (currentUser.isAdmin() && !containerSelection.getValue().equals(validContainers.get(0))) {
            // Executing in fileContainer?
            if (!containerSelection.getValue().equals(validContainers.get(1))) {
                commandStr = String.format("ssh root@%s %s", containerSelection.getValue(), commandStr);
            }

            executeRemoteCommand(commandStr);
            commandInput.clear();
            return;
        }

        // Executing locally
        switch (commandStr.split("\\s", 2)[0]) {
            case "ls":
            case "tree":
            case "ps":
            case "mkdir":
                writeCommand(commandStr);
                executeCommand(commandStr);
                break;

            case "whoami": whoami();
                break;
            case "cd": cd(commandStr);
                break;
            case "mv": mv(commandStr);
                break;
            case "cp": cp(commandStr);
                break;
            case "rm": rm(commandStr);
                break;
            case "nano": nano(commandStr);
                break;

            default:
                UserInterfaceElements.raiseError("Invalid Command",
                        "Please use the valid commands shown on the right");
        }

        commandInput.clear();
    }

    private String currentDirectoryStr() {
        // split abs path on userDir
        String workingPath =  workingDirectory.getAbsolutePath().split("" + currentUser.getID(), 2)[1];
        if (workingPath.isEmpty())
            return String.format("%d", currentUser.getID());
        else
            return String.format("%d/%s", currentUser.getID(), workingPath);
    }

    private void writeCommand(String _commandStr) {
        // split abs path on userDir
        commandOutput.appendText(String.format("%s\n", _commandStr));
        commandOutput.setScrollTop(1.0); // scroll to bottom
    }

    private void writeOutput(String _msg) {
        commandOutput.appendText(String.format("%s%s #", _msg, currentDirectoryStr()));
        commandOutput.setScrollTop(1.0); // scroll to bottom
    }

    private File makeValidDirectory(String _path) {
        // Handle moving through tree
        String[] moves = _path.split("/");
        File validDir = new File(workingDirectory.getAbsolutePath());

        for (String move : moves) {
            // Move to parent dir only if not at root dir
            if (move.equals("..")) {
                if (!validDir.getName().equals("" + currentUser.getID()))
                    validDir = validDir.getParentFile();
            }

            // Move to subdir
            else {
                File subDir = new File(Paths.get(validDir.getAbsolutePath(), move).toUri());
                if (subDir.isDirectory()) {
                    validDir = subDir;
                }

                // invalid directory name. FileNames at end of dirPath are still considered valid but
                // wont change directory to fileName
                else if (move.equals(moves[moves.length - 1]) || subDir.isFile())
                    return validDir; // End of path, return parent dir of file
                else
                    return null; // not end of path, bad path. Return null
            }
        }

        return validDir;
    }

    private File makeValidFile(String _path) {
        File dir = makeValidDirectory(_path);
        if (dir == null) return null;

        String fileName = Paths.get(_path).getFileName().toString();
        Path filePath = Paths.get(dir.getAbsolutePath(), fileName);
        return new File(filePath.toUri());
    }

    private boolean executeCommand(String _commandStr) {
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

    private Session openRemoteConnection() {
        String[] remoteArgs = "ntu-user@loadBalancer".split("@", 2);
        JSch remoteExecutor = new JSch();
        Session remoteSession;

        try {
            // set host and ssh links for container
            remoteExecutor.setKnownHosts("/home/ntu-user/.ssh/known_hosts");
            remoteSession = remoteExecutor.getSession(remoteArgs[0], remoteArgs[1], 22);
            remoteSession.setPassword("ntu-user");

            // Connect to loadBalancer and open cmd execution channel
            remoteSession.connect(5000);
            return remoteSession;
        } catch (JSchException je) {
            return null;
        }
    }

    private void executeRemoteCommand(String _commandStr) {
        Session session = openRemoteConnection();

        writeCommand(_commandStr);
        
        try {
            if (session == null) throw new JSchException("");

            // Open cmd execute channel and set command
            Channel exec = session.openChannel("exec");
            ((ChannelExec) exec).setCommand(_commandStr);
            exec.setInputStream(null);
            ((ChannelExec) exec).setErrStream(System.err);

            exec.connect();

            // Get Process output
            InputStream is = exec.getInputStream();
            BufferedInputStream br = new BufferedInputStream(is);
            writeOutput(new String(br.readAllBytes()));

            exec.disconnect();
        } catch (JSchException je) {
            writeOutput("ERROR: Failed to make remote connection. Cause: " + je.getMessage());
        } catch (IOException e) {
            writeOutput("ERROR: Failed to obtain results. Cause: " + e.getMessage());
        } finally {
            if (session != null) session.disconnect();
        }
    }

    private void whoami() {
        String result = String.format("[%s | ID] | [%s | %d]\n",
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
        File validDir = makeValidDirectory(args[1]);
        if (validDir == null)
            writeOutput("ERROR: Invalid Directory");
        else
            workingDirectory = validDir;

        writeOutput("");
    }

    private void mv(String _commandStr) {
        writeCommand(_commandStr);
        String[] args = _commandStr.split("\\s+", 3);

        File original = makeValidFile(args[1]);
        File destination = makeValidFile(args[2]);

        // Ensure can find file
        if (original == null || destination == null || !original.exists()) {
            writeOutput("ERROR: Failed to find file specified\n");
            return;
        }

        // Is destination not a directory ? (means file name change)
        // Additional ensurance through file requireing .extension
        if (!destination.isDirectory() && destination.getName().split("\\.").length > 1) {
            // Create new record for file
            sqliteDB db = new sqliteDB();
            boolean recordMade = db.addUserFile(currentUser.getID(), destination.getName(), 3,
                    0, currentUser.getID());
            if (!recordMade) {
                writeOutput("ERROR: Failed to make record of new file name\n");
                return;
            }
            else writeOutput("Created new file record");

            // Update record of old file name
            boolean localRemote = db.checkFileRemote(currentUser.getID(), original.getName(), new int[]{2});
            if (!localRemote) { // no remote copy of file, remove record
                db.removeUserFile(currentUser.getID(), original.getName());
            }
            else db.updateFileRemote(currentUser.getID(), original.getName(), 1);

        }

        executeCommand(_commandStr);
        writeOutput("moved file\n");
    }

    private void cp(String _commandStr) {
        writeCommand(_commandStr);
        String[] args = _commandStr.split("\\s+", 3);

        File original = makeValidFile(args[1]);
        File copy = makeValidFile(args[2]);

        // Ensure can find file
        if (original == null || copy == null || !original.exists()) {
            writeOutput("ERROR: Failed to find file specified");
            return;
        }

        // Ensure copy has unique name
        sqliteDB db = new sqliteDB();
        boolean fileAlreadyExists = db.fileExists(currentUser.getID(), copy.getName());
        if (original.getName().equals(copy.getName()) || fileAlreadyExists) {
            writeOutput("ERROR: File copy must have unique name");
            return;
        }

        // make copy
        boolean success = db.addUserFile(currentUser.getID(), copy.getName(), 3,
                0, currentUser.getID());
        if (!success) {
            writeOutput("ERROR: Failed to make Record of new File");
            return;
        }

        executeCommand(_commandStr);
    }

    private void rm(String _commandStr) {
        writeCommand(_commandStr);
        String fileToRemove = _commandStr.split("\\s+", 2)[1];

        File removeFile = makeValidFile(fileToRemove);
        if (removeFile == null || !removeFile.exists()) {
            writeOutput("ERROR: Failed to find file specified");
            return;
        }

        sqliteDB db = new sqliteDB();

        // Update record if remote file exists
        boolean localRemote = db.checkFileRemote(currentUser.getID(), removeFile.getName(), new int[]{2});
        if (!localRemote) { // no remote copy of file, remove record
            db.removeUserFile(currentUser.getID(), removeFile.getName());
        }
        else db.updateFileRemote(currentUser.getID(), removeFile.getName(), 1);
        executeCommand(_commandStr);
    }

    private void nano(String _commandStr) {
        writeCommand(_commandStr);
        
        // Check valid directory path (remains in user dirs)
        String path = _commandStr.split("\\s+")[1].strip();
        File dir = makeValidDirectory(path);
        if (dir == null) {
            writeOutput("ERROR: Invalid Directory");
            return;
        }

        // get file name, check unique
        File file = new File(workingDirectory.getAbsolutePath() + "/" + path);
        sqliteDB db = new sqliteDB();
        boolean exists = db.fileExists(currentUser.getID(), file.getName());

        // File Record doesnt exist, create new file:
        if (!exists) {
            boolean success = db.addUserFile(currentUser.getID(), file.getName(), 3,
                    0, currentUser.getID());
            if (!success) {
                UserInterfaceElements.raiseError("Failed to Create New File",
                        "An unexpected error occured");
                writeOutput("ERROR: Failed to Create File Record");
                return;
            }

            // Create file if not created
            try {
                file.createNewFile();
            } catch (IOException e) {
                logger.log("Failed to create new file: %s for user %d. Cause: %s",
                        file.getName(), currentUser.getID(), e.getMessage());
                // dont exit early, nano may still create file successfully
            }
        }

        // File Record already exists, is it local?
        boolean local = db.checkFileRemote(currentUser.getID(), file.getName(), new int[]{0,2});
        if (!local) {
            UserInterfaceElements.raiseError("File Not Local", "Please download the file to access it " +
                    "locally");
            writeOutput("ERROR: File Not Local.");
            return;
        }

        // File is local, does path match?
        if (!file.exists()) {
            // path not to local file copy of File in records
            writeOutput("ERROR: File with name '" + file + "' already exists, but not at this location.");
            return;
        }

        // Ensure user has permissions for opening the file
        if (exists) {
            int accessLevel = db.getUserFilePermissions(currentUser.getID(), file.getName());
            if (accessLevel == -1 || accessLevel >= UserFile.AccessLevel.values().length) {
                writeOutput("ERROR: Invalid Access Level: " + accessLevel + ". Sharing User must fix.");
            }

            UserFile.AccessLevel level = UserFile.AccessLevel.values()[accessLevel];
            switch (level) {
                case READWRITE:
                    break;

                case READONLY:
                    _commandStr += " -v";
                    break;

                case WRITEONLY:
                    writeOutput("This is a write-only file.. if nano opens it you will read it!");
                    return;

                default: // HIDDEN
                    writeOutput("File Hidden");
                    return;
            }
        }


        ProcessBuilder process = new ProcessBuilder("terminator", "-e", _commandStr);
        process.directory(workingDirectory);

        try {
            Process p = process.start();
            if (!p.waitFor(3L, TimeUnit.SECONDS)) {
//                byte[] errBytes = p.getErrorStream().readAllBytes();
//                String errStr = new String(errBytes);
//                throw new IOException(errStr);
            }
        } catch (Exception e) {
            writeCommand("ERROR: " + e.getMessage());
        }
    }
}