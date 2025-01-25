package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import io.github.cewilkie.dockerloadbalancer.universal.Logger;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

/*
Constantly running on a docker container
recieves user function + argument string
 */


class Instruction {
    public LoadBalancer.UserFunctions function;
    public int userID;
    public String fileName;
    public String extension;

    public Instruction(LoadBalancer.UserFunctions _userFunction, int _userID, String _fileName, String _extension) {
        function = _userFunction;
        userID = _userID;
        fileName = _fileName;
        extension = "." + _extension;
    }

    public Instruction() {
        function = LoadBalancer.UserFunctions.NO_INSTRUCTION;
        userID = -1;
        fileName = "";
    }
}

public class LoadBalancer {
    // Server
    public static final int port = 23;
    private ServerSocket serverSocket;
    private String logFile = ".logFile.txt";
    private MySQLDB mySQLDB = new MySQLDB(".logFile.txt");
    private Logger logger;
    private Logger testLogger;

    // User
    private Socket userSocket;
    private UserFunctions currentInstruction = UserFunctions.NO_INSTRUCTION;
    public enum UserFunctions {
        // Files
        UPLOAD_FILE, DOWNLOAD_FILE,

        // Further Server Instructions
        CLOSE_SERVER, NO_INSTRUCTION,
    }

    // FileServers
    private ArrayList<FileServer> fileServers;
    private final Thread userFunctionThread = new Thread(this::HandleUserFunctions);

    // Tasks
    Random taskTimeRandom = new Random();
    Task currentTask = null;
    long lastLogTime = 0;
    final ArrayList<Task> waitingTasks = new ArrayList<>();
    ArrayList<Task> processingTasks = new ArrayList<>();
    Queue<Task> processingQueue = new LinkedList<>();
    ArrayList<Task> completedTasks = new ArrayList<>();

    SchedulingAlgorithm currentAlgorithm = SchedulingAlgorithm.ROUND_ROBIN;
    public enum SchedulingAlgorithm {
        ROUND_ROBIN, FCFS, SHORTEST_FIRST,
    }


    private void AwaitUserConnection() throws IOException {
        userSocket = serverSocket.accept();
        logger.log("User Connected via port %d", userSocket.getPort());
    }

    /*
    Setup LoadBalancer
     */

    public LoadBalancer() {
        try {
            // set up loggers
            logger = new Logger(logFile);
            testLogger = new Logger(".testLogFile.txt");
            
            serverSocket = new ServerSocket(port);
            System.out.printf("Server Started. Listening on port %d\n", port);
            logger.log("Server Started. Listening on port %d", port);
           
        } catch (FileNotFoundException e) {
            System.out.printf("Failed to create Loggers for %s, %s. Cause: %s\n", logFile, ".testLogFile.txt", e.getMessage());
            return;
        } catch (IOException e) {
            logger.log("Failed to open server on port %d. Exception: %s", port, e.getMessage());
            return;
        }
        
        // Set Up FileServers 1, 2, 3, 4
        fileServers = new ArrayList<>();
        for (int f = 1; f < 4+1; f++) {
            fileServers.add(new FileServer(f));
        }
        
        try {
            // Await for user portal connection
            AwaitUserConnection();
        } catch (IOException e) {
            logger.log("Failed to retrieve User Connection. Cause: %s", e.getMessage());
        }
    }




    /*
    Thread one, recieve user signals
     */

    public void Run() {
        // Startup thread to retrieve user instructions
        userFunctionThread.start();

        // Now process tasks
        boolean running = true;
        while (running) {
            // Sort tasks by priority
            // ...

            // Move task out of waiting if fileServer for the task is not currently busy
            synchronized (waitingTasks) {
                for (var task : waitingTasks) {
                    if (!task.server.isBusy()) {
                        processingTasks.add(task);
                        processingQueue.add(task);
                        task.server.markBusy(true);
                    }
                }

                waitingTasks.removeAll(processingTasks);
            }


            // Process Tasks, method of processing depends on current scheduling algorithm
            switch (currentAlgorithm) {
                case ROUND_ROBIN:
                    ProcessRoundRobin();
                    break;

                case FCFS:
                    ProcessFCFS();
                    break;

                case SHORTEST_FIRST:
                    ProcessShortestJob();
                    break;
            }

            // Finalise the processed task and drop from completedTasks list
            for (Task task : completedTasks) {
                switch (task.instruction.function) {
                    case UPLOAD_FILE:
                        FinaliseUploadTask(task);
                        break;

                    case DOWNLOAD_FILE:
                        // Cast to subclass
                        FinaliseDownloadTask((DownloadTask) task);
                        break;
                }
            }
            completedTasks.clear();


        }


        try {
            // waits for remaining fileServer tasks to complete
            userFunctionThread.join();
            serverSocket.close();
        }
        catch (IOException | InterruptedException e) {
            // Join or Close failed somehow
            System.out.printf("Failed to end thread properly. %s\n", e.getMessage());
        }
    }




    /*
    SCHEDULING ALGORITHMS
     */

    public void ProcessRoundRobin() {
        // Retrieve waitingTask for a non-busy FileServer
        for (FileServer server : fileServers) {
            if (server.isBusy()) {
                
            }
        }
        
        if (processingTasks.isEmpty()) return; // no tasks

        if (System.currentTimeMillis() - lastLogTime > 5000) {
            lastLogTime = System.currentTimeMillis();
            String logStr = "Currently Processing " + processingTasks.size() + " Tasks\n";
            for (var task : processingTasks) {
                String containerStatus = "fc %d has %d Tasks for Times: %f Curr %f Total\n";
                String formatted = String.format(containerStatus, task.server.getContainerID(), task.server.getIncomingRequests(), 
                        task.processingTime, task.server.getIncomingTaskTime());
                
                logStr += formatted;
            }
            logger.log(logStr);
        }
        
        // Suggest a time difference of 17ms since task last processed. This amount of time is then split amongst
        // each ongoing task proportionally. Hence for 3 tasks, each task would be processed for ~6ms
        float proportion = 1.0f / processingTasks.size();

        for (var task : processingTasks) {
            if (task.startTime == 0) task.StartTask();

            // Process until complete -> move into completedTasks
            task.ProcessTask(proportion);
            if (task.TaskComplete()) {
                completedTasks.add(task);
            }
        }

        processingQueue.removeAll(completedTasks);
        processingTasks.removeAll(completedTasks);
    }

    public void ProcessFCFS() {
        // fully process task before moving onto the next one
        Task workingTask = processingQueue.peek();
        if (workingTask == null) return; // no tasks yet

        if (workingTask.startTime == 0) workingTask.StartTask();

        // Proportion remains as 1 as work time is solely upon singular task
        workingTask.ProcessTask(1);

        // Task complete, move into completedList and remove from processingQueue/List
        if (workingTask.TaskComplete()) {
            completedTasks.add(workingTask);
            processingTasks.remove(workingTask);
            processingQueue.remove(workingTask);
        }
    }

    public void ProcessShortestJob() {
        if (processingTasks.isEmpty()) return; // no tasks

        // if there is no currentTask, set to the shortest task in processing queue
        if (currentTask == null) {
            // Determine shortest task and set as currentTask
            Task shortestTask = processingTasks.get(0);
            for (var task : processingTasks) {
                if (task.processingTime < shortestTask.processingTime)
                    shortestTask = task;
            }

            // new currentTask
            currentTask = shortestTask;
        }

        // Process currentTask, proportion remains as 1 as whole processing time goes to singular task
        if (currentTask.startTime == 0) currentTask.StartTask();
        currentTask.ProcessTask(1.0f);

        if (currentTask.TaskComplete()) {
            completedTasks.add(currentTask);
            processingTasks.remove(currentTask);
            currentTask = null;
        }
    }

    private void addToLeastBusyContainer(Task _task) {
        // assigns task to the least busy fileServer initially
        // this may change later should the fileServer be overwhelmed

        FileServer leastBusy = fileServers.get(0);
        long leastBusyTime = leastBusy.getIncomingTaskTime();
        for (var fileServer : fileServers) {
            if (fileServer.getIncomingTaskTime() < leastBusyTime) {
                leastBusy = fileServer;
                leastBusyTime = leastBusy.getIncomingTaskTime();
            }
        }

        // Add task to waiting queue
        synchronized (waitingTasks) {
            _task.AssignFileServer(leastBusy);
            waitingTasks.add(_task);
        }
    }

    private void addToContainer(int _containerID, Task _task) {
        for (var fileServer : fileServers) {
            if (fileServer.getContainerID() == _containerID) {
                synchronized (waitingTasks) {
                    _task.AssignFileServer(fileServer);
                    waitingTasks.add(_task);
                }
                return;
            }
        }

        logger.log("Failed to retrieve file chunk, no such fileContainer %d", _containerID);
    }


    private Instruction GetInstruction() {
        // default to no instruction
        Instruction result = new Instruction();
        
        try {
            // receive incoming instruction argument string from user   
            InputStreamReader isr =  new InputStreamReader(userSocket.getInputStream());
            String instructionStr = new BufferedReader(isr).readLine();
            if (instructionStr == null ) {
                // End of Stream, User has disconnected
                logger.log("User Disconnected from socket %d", userSocket.getPort());
                
                AwaitUserConnection();
                return result;
            }
                              
            // ArgString format: [Function] [userID] [fileName]
            System.out.printf("instruction:%s:\n", instructionStr);
            String[] instructionArgs = instructionStr.split(" ", 3);
            int args = instructionArgs.length;

            // Convert first argument into instruction code
            UserFunctions instruction = UserFunctions.values()[Integer.parseInt(instructionArgs[0])];

            // split filename into name and extension
            String fileName, fileExtension;
            fileName = instructionArgs[2].split("\\.")[0];
            fileExtension = instructionArgs[2].split("\\.")[1];

            if (args > 1)
                result = new Instruction(instruction, Integer.parseInt(instructionArgs[1]),
                        fileName, fileExtension);
            else // bad instruction
                result = new Instruction();
        }
        catch (IOException e) {
            // failed to read line, default to no instruction
            System.out.printf("Failed to read input: %s\n", e.getMessage());
        }

        logger.log("Recieved Instruction: %d %d %s", result.function.ordinal(), result.userID, result.fileName + result.extension);
        return result;
    }

    private void CreateUploadTasks(Instruction _instruction) {
        // File to Upload should be scp'd into the container before making an instruction

        ArrayList<String> fileChunkNames = new ArrayList<>();
        try {
            // Encrypts and splits file into 4 chunks
            File fileToEncrypt = new File(_instruction.fileName + _instruction.extension);
            fileChunkNames = FileEncrypter.encryptFile(fileToEncrypt, Integer.toString(_instruction.userID));
        }
        catch (Exception e) {
            logger.log("Failed to create Upload Task: %s\n", e.getMessage());
            return;
        }

        // Create task for each of the chunks to be processed
        for (String fileChunkName : fileChunkNames) {
            long processingTime = taskTimeRandom.nextInt(60) + 30;
            Task fileTask = new Task(_instruction, fileChunkName, processingTime);

            addToLeastBusyContainer(fileTask);
        }
    }

    private void FinaliseUploadTask(Task _task) {
        // Ensure chunk locations are recorded in database
        mySQLDB.UploadFileChunk(_task.instruction.userID, _task.getFullFileName(), _task.server.getContainerID(),
                _task.chunkIndex);

        // Set command to scp
        ProcessBuilder chunkTransfer = new ProcessBuilder();
        String transferChunk = "scp " + _task.chunkName + " root@fileContainer" + _task.server.getContainerID() + ":~";
        chunkTransfer.command(transferChunk);

        try {
            // scps the encrypted fileChunk into the destination fileContainer
            Process process = chunkTransfer.start();
            if (process.waitFor() != 0) {
                String error = Arrays.toString(process.getErrorStream().readAllBytes());
                throw new IOException(error);
            }

            // Set command to remove local chunk copy
            String removeLocalChunk = "rm " + _task.chunkName;
            chunkTransfer.command(removeLocalChunk);

            // remove local copy of chunk
            process = chunkTransfer.start();
            if (process.waitFor() != 0) {
                String error = Arrays.toString(process.getErrorStream().readAllBytes());
                throw new IOException(error);
            }

            logger.log("Completed Task: Upload fileChunk %s to Container %d",
                    _task.chunkName, _task.server.getContainerID());
        } catch (Exception e) {
            logger.log("Failed to move fileChunk %s to container %d. Cause: %s", _task.chunkName,
                    _task.server.getContainerID(), e.getMessage());
        }
    }

    private void CreateDownloadTasks(Instruction _instruction) {
        // Retrieve the file's chunks + fileServer locations from sql database
        ResultSet chunks = mySQLDB.retrieveFileChunks(_instruction.userID, _instruction.fileName + _instruction.extension);

        List<DownloadTask> downloadTasks = new ArrayList<>();
        List<Integer> containerIDs = new ArrayList<>();

        try {
            // Create tasks for each chunk, chunks stored as format: [userID]_[fileOriginalName][chunkNumber].en
            while (chunks.next()) {
                int container = chunks.getInt("container");
                int index = chunks.getInt("chunkIndex");
                long processingTime = taskTimeRandom.nextInt(60) + 30;
                String chunkName = _instruction.userID + "_" + _instruction.fileName + index + ".en";
                DownloadTask newTask = new DownloadTask(_instruction, chunkName, processingTime);

                downloadTasks.add(newTask);
                containerIDs.add(container);
            }
        } catch (SQLException sqle) {
            logger.log("Error retrieving file Chunks: %s", sqle.getMessage());
            return;
        }

        for (int i = 0; i < downloadTasks.size(); i++) {
            downloadTasks.get(i).assignAssociatedTasks(downloadTasks);
            addToContainer(containerIDs.get(i), downloadTasks.get(i));
        }
    }

    private void FinaliseDownloadTask(DownloadTask _task) {
        // scp file from fileContainer into loadBalancer local
        String transferChunk = "scp root@fileContainer" + _task.server.getContainerID() + ":" + _task.chunkName + " .";
        ProcessBuilder chunkTransfer = new ProcessBuilder();
        chunkTransfer.command(transferChunk);

        try {
            // scps the encrypted fileChunk into the loadBalancer
            Process process = chunkTransfer.start();
            if (process.waitFor() != 0) {
                String error = Arrays.toString(process.getErrorStream().readAllBytes());
                throw new IOException(error);
            }
        } catch (Exception e) {
            logger.log("Failed to move fileChunk %s to container %d. Cause: %s", _task.chunkName,
                    _task.server.getContainerID(), e.getMessage());
        }

        // cannot merge chunks into 1 file untill all chunks retrieved
        if (!_task.allAssociatedDownloadsComplete()) {
            logger.log("Completed Task: Download fileChunk %s from Container %d",
                    _task.chunkName, _task.server.getContainerID());
            return;
        }

        // Merge into file of format [userID]_[fileOriginalName][chunkNumber].type
        String fileName = FileEncrypter.decryptFile(Integer.toString(_task.instruction.userID),
                _task.instruction.fileName, _task.instruction.extension, _task.getNumChunks());
        if (fileName.isEmpty()) {
            logger.log("Failed to combine fileChunks for file: %s.", _task.instruction.fileName);
            return;
        }

        // scp file from loadBalancer into userPortal local
        String transferFile = "scp " + fileName + " userPortal:~";
        ProcessBuilder fileTransfer = new ProcessBuilder();
        fileTransfer.command(transferFile);

        try {
            // scps the encrypted fileChunk into the loadBalancer
            Process process = fileTransfer.start();
            if (process.waitFor() != 0) {
                String error = Arrays.toString(process.getErrorStream().readAllBytes());
                throw new IOException(error);
            }

            // Set command to remove local file copy
            String removeLocalChunk = "rm " + fileName;
            fileTransfer.command(removeLocalChunk);

            // remove local copy of chunk
            process = fileTransfer.start();
            if (process.waitFor() != 0) {
                String error = Arrays.toString(process.getErrorStream().readAllBytes());
                throw new IOException(error);
            }
        } catch (Exception e) {
            logger.log("Failed to move fileChunk %s to container %d. Cause: %s", _task.chunkName,
                    _task.server.getContainerID(), e.getMessage());
        }

        logger.log("Completed Task: Retrieve user file %s", _task.instruction.fileName);
    }

    /*
    Thread Two, awaits user's instructions and creates tasks from them.
     */

    private void HandleUserFunctions() {
        // Enter into
        boolean running = true;
        while (running) {
            // retrieve user instruction
            Instruction instruction = GetInstruction();
            switch (instruction.function) {
                case UPLOAD_FILE:
                    CreateUploadTasks(instruction);
                    break;
                case DOWNLOAD_FILE:
                    CreateDownloadTasks(instruction);
                    break;

                case CLOSE_SERVER:
                    running = false;
                    break;

                default: // NO_INSTRUCTION
            }
        }

        // End of thread
        System.out.println("HandleUserFunction thread has reached end.");
    }



    public static void main(String[] args) {
        LoadBalancer loadBalancer = new LoadBalancer(); // Awaits User Connection
        loadBalancer.Run();
    }
}