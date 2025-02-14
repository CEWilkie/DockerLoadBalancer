package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import io.github.cewilkie.dockerloadbalancer.universal.Logger;
import javafx.util.Pair;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.Array;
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
    public int recipientID;
    public String fileName;
    public String extension;

    public Instruction(LoadBalancer.UserFunctions _userFunction, int _userID, String _fileName, String _extension) {
        function = _userFunction;
        userID = _userID;
        recipientID = userID;
        fileName = _fileName;
        extension = "." + _extension;
    }

    public Instruction() {
        function = LoadBalancer.UserFunctions.NO_INSTRUCTION;
        userID = -1;
        fileName = "";
    }

    public String getFileName() { return fileName + extension; }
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
        UPLOAD_FILE, DOWNLOAD_FILE, REMOVE_FILE,

        // Further Server Instructions
        RETURN_CONTAINER_STATUS, CLOSE_SERVER, NO_INSTRUCTION,
    }

    // FileServers
    private ArrayList<FileServer> fileServers;
    private final Thread userFunctionThread = new Thread(this::HandleUserFunctions);

    // Artificial Delay Simulation
    Random taskTimeRandom = new Random();
    private final double delayModifier = 1.1;

    // Task Processing
    long lastLogTime = 0;
    boolean lastLogEmpty = false;
    int ongoingTasks = 0;
    FileServer currentProcessingServer = null;
    final Queue<FileServer> serverProcessingOrder = new LinkedList<>();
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
                        FinaliseDownloadTask(task);
                        break;

                    case REMOVE_FILE:
                        finaliseRemovalTask(task);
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
        // Determine ongoing Tasks. Remains at 0 if no server has tasks to process
        ongoingTasks = 0;
        for (FileServer server : fileServers) {
            ongoingTasks += (server.isBusy()) ? 1 : 0;
        }

        if (System.currentTimeMillis() - lastLogTime > 5000) {
            lastLogTime = System.currentTimeMillis();
            StringBuilder logStr = new StringBuilder("Currently Processing " + ongoingTasks + " Tasks\n");
            boolean thisLogEmpty = true;
            for (FileServer server : fileServers) {
                Task serverTask = server.getCurrentTask();
                if (serverTask == null) continue; // server has no tasks
                
                thisLogEmpty = false;
                String containerStatus = "fc %d has %d Tasks for Times: %f Curr %f Total\n";
                String formatted = String.format(containerStatus, server.getContainerID(), server.getIncomingRequests(),
                        serverTask.processingTime, server.getIncomingTaskTime());
                logStr.append(formatted);
            }
            if (!thisLogEmpty) {
                logger.log(logStr.toString());
                lastLogEmpty = false;
            }
            else if (!lastLogEmpty) {
                logger.log(logStr.toString());
                lastLogEmpty = true;
            }
        }

        // no tasks to process yet
        if (ongoingTasks == 0) return;
        
        // Suggest a time difference of 17ms since task last processed. This amount of time is then split amongst
        // each ongoing task proportionally. Hence for 3 tasks, each task would be processed for ~6ms
        double proportion = 1.0 / ongoingTasks;

        for (FileServer server : fileServers) {
            Task completedTask = server.processTask(proportion);

            // notNull Task = completed Task -> move into completedTasks
            if (completedTask != null) {
                completedTasks.add(completedTask);
            }
        }
    }

    public void ProcessFCFS() {
        synchronized (serverProcessingOrder) {
            FileServer processingServer = serverProcessingOrder.peek();

            if (System.currentTimeMillis() - lastLogTime > 5000) {
                lastLogTime = System.currentTimeMillis();
                StringBuilder logStr = new StringBuilder("FCFS Task Processing Status Update:\n");
                for (FileServer server : fileServers) {
                    if (!server.isBusy()) continue;
                    String containerStatus = "fc %d has %d Tasks for Times: %f Curr %f Total\n";
                    String formatted = String.format(containerStatus, server.getContainerID(), server.getIncomingRequests(),
                            server.getCurrentTask().processingTime, server.getIncomingTaskTime());

                    logStr.append(formatted);
                }
                if (processingServer != null) {
                    logStr.append("Currently Processing fc" + processingServer.getContainerID() + "'s Task");
                }
                logger.log(logStr.toString());
            }

            if (processingServer == null) return; // no tasks yet

            // Proportion remains as 1 as work time is solely upon singular task
            Task processedTask = processingServer.processTask(1.0f);

            // Task complete, remove server from front of processing order
            if (processedTask != null) {
                serverProcessingOrder.poll();
                completedTasks.add(processedTask);
            }
        }
    }

    public void ProcessShortestJob() {
        // no Current Task, Determine Shortest Task
        if (currentProcessingServer == null) {
            for (FileServer server : fileServers) {
                if (!server.isBusy()) continue; // no tasks for current server, check next

                // Apply modifiers to prevent long-duration requests from being left indefinitely
                double serverTaskTime = server.getCurrentTask().processingTime;
                // serverTaskTime *=

                if (currentProcessingServer == null) {
                    currentProcessingServer = server;
                }
                else if (currentProcessingServer.getCurrentTask().processingTime > serverTaskTime) {
                    currentProcessingServer = server;
                }
            }
        }

        if (System.currentTimeMillis() - lastLogTime > 5000) {
            lastLogTime = System.currentTimeMillis();
            StringBuilder logStr = new StringBuilder("Shortest Task First Processing Status Update:\n");
            for (FileServer server : fileServers) {
                if (!server.isBusy()) continue;
                String containerStatus = "fc %d has %d Tasks for Times: %f Curr %f Total\n";
                String formatted = String.format(containerStatus, server.getContainerID(), server.getIncomingRequests(),
                        server.getCurrentTask().processingTime, server.getIncomingTaskTime());

                logStr.append(formatted);
            }
            if (currentProcessingServer != null) {
                logStr.append("Currently Processing fc" + currentProcessingServer.getContainerID() + "'s Task");
            }
            logger.log(logStr.toString());
        }

        if (currentProcessingServer == null) return; // no tasks

        // Process currentTask, proportion remains as 1 as whole processing time goes to singular task
        Task completedTask = currentProcessingServer.processTask(1.0f);
        if (completedTask != null) {
            completedTasks.add(completedTask);
            currentProcessingServer = null;
        }
    }

    private void addToLeastBusyContainer(Task _task) {
        // assigns task to the least busy fileServer initially
        // this may change later should the fileServer be overwhelmed

        FileServer leastBusy = fileServers.get(0);
        double leastBusyTime = leastBusy.getIncomingTaskTime();
        for (var fileServer : fileServers) {
            if (fileServer.getIncomingTaskTime() < leastBusyTime) {
                leastBusy = fileServer;
                leastBusyTime = leastBusy.getIncomingTaskTime();
            }
        }

        // Add task to server's processing queue and add Server into processingOrderQueue if using FCFS
        leastBusy.assignTask(_task);
        if (currentAlgorithm == SchedulingAlgorithm.FCFS) {
            synchronized (serverProcessingOrder) {
                serverProcessingOrder.add(leastBusy);
            }
        }
    }

    private void addToContainer(int _containerID, Task _task) {
        for (var fileServer : fileServers) {
            if (fileServer.getContainerID() == _containerID) {
                // Add task to server's processing queue and add Server into processingOrderQueue if using FCFS
                synchronized (serverProcessingOrder) {
                    fileServer.assignTask(_task);
                    serverProcessingOrder.add(fileServer);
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
            // or [Function] [userID] [fileName] [recipientUserID]
            String[] instructionArgs = instructionStr.split(" ", 4);
            int args = instructionArgs.length;

            // Convert first argument into instruction code
            UserFunctions instruction = UserFunctions.values()[Integer.parseInt(instructionArgs[0])];

            if (args > 1) {
                // split filename into name and extension
                String fileName, fileExtension;
                fileName = instructionArgs[2].split("\\.")[0];
                fileExtension = instructionArgs[2].split("\\.")[1];
                
                // Ensure creator exists
                int userID = Integer.parseInt(instructionArgs[1]);
                MySQLDB db = new MySQLDB(".logFile.txt");
                if (!db.userExists(userID)) {
                    logger.log("Instruction Ignored. Failed to register User %d.", userID);
                    return result;
                }
                        
                result = new Instruction(instruction, userID, fileName, fileExtension);
                if (args == 4) {
                    // Different recipient to owner
                    result.recipientID = Integer.parseInt(instructionArgs[3]);
                }
                
            }
            else {
                logger.log("Bad Instruction Recieved. %s", instructionStr);
                result = new Instruction();
            }  // bad instruction
        }
        catch (IOException e) {
            // failed to read line, default to no instruction
            System.out.printf("Failed to read input: %s\n", e.getMessage());
        }

        if (result.function != UserFunctions.NO_INSTRUCTION) {
            logger.log("Recieved Instruction: %d %d %s", result.function.ordinal(), result.userID, result.fileName + result.extension);
        }
        return result;
    }
    
    private void ReturnFileContainerInfo() {
        if (userSocket == null) return;
        
        try {
            OutputStream os = userSocket.getOutputStream();
            PrintWriter messageWriter = new PrintWriter(os, true);
            
            for (var fileServer : fileServers) {
                int id = fileServer.getContainerID();
                int tasks = fileServer.getIncomingRequests();
                int totalTaskTime = (int)fileServer.getIncomingTaskTime();
                
                String msg = String.format("FC %d %d %d", id, tasks, totalTaskTime);
                
                messageWriter.println(msg);
                messageWriter.flush();
            }
            
            messageWriter.println("FC END");
            messageWriter.flush();
            
            logger.log("Sent fileContainer info to user");
        } catch (IOException e) {
            logger.log("Failed to return FileContainerInfo to user. Cause: %s", e.getMessage());
        }
    }

    private void CreateUploadTasks(Instruction _instruction) {
        // File to Upload should be scp'd into the container before making an instruction

        // Produce File Record
        MySQLDB db = new MySQLDB(".logFile.txt");
        boolean exists = db.ensureFileExists(_instruction.userID, _instruction.getFileName());
        if (!exists) {
            logger.log("Failed to recognise or create File Record for User %d File %s", 
                    _instruction.userID, _instruction.getFileName());
            return;
        }

        // Retrieve any existing fileChunk locations
        var chunkContainerIndexes = db.retrieveFileChunks(_instruction.userID, _instruction.getFileName());

        ArrayList<String> fileChunkNames;
        try {
            // Encrypts and splits file into 4 chunks
            fileChunkNames = FileEncrypter.encryptFile(_instruction.getFileName(), _instruction.userID);
        }
        catch (Exception e) {
            logger.log("Failed to create Upload Task: %s\n", e.getMessage());
            return;
        }

        // Create task for each of the chunks to be processed
        long lockID = System.currentTimeMillis();
        ArrayList<Task> uploadTasks = new ArrayList<>();
        ArrayList<String> msgs = new ArrayList<>();

        int chunkIndex = 1;
        for (String fileChunkName : fileChunkNames) {
            int processingTime = taskTimeRandom.nextInt(60) + 30;
            processingTime = (int)(processingTime * delayModifier);

            Task fileTask = new Task(_instruction, fileChunkName, chunkIndex, processingTime, lockID);
            uploadTasks.add(fileTask);

            String msg = String.format("Task Created: Upload Chunk %s index %d\n", fileChunkName, chunkIndex);
            msgs.add(msg);
            chunkIndex++;
        }
        logger.log(Arrays.toString(msgs.toArray()));
        
        int nChunks = uploadTasks.size();
        
        // Assign all tasks to file containers:
        msgs.clear();
        while (!uploadTasks.isEmpty()) {
            Task task = uploadTasks.get(0);
            task.nChunks = nChunks;
            uploadTasks.remove(0);

            // Check if a chunk of index already stored
            boolean added = false;
            for (var ci : chunkContainerIndexes) {
                if (ci.getValue() == task.chunkIndex) {
                    addToContainer(ci.getKey(), task);
                    added = true;
                    break;
                }
            }

            // no chunks of this index yet stored, add to least busy
            if (!added) addToLeastBusyContainer(task);
            msgs.add(String.format("Chunk %s assigned Container %d\n", 
                    task.chunkName, task.fileServerID));
        }

        logger.log(Arrays.toString(msgs.toArray()));
    }

    private void FinaliseUploadTask(Task _task) {
        // Ensure chunk locations are recorded in database
        mySQLDB.UploadFileChunk(_task.instruction.userID, _task.getFullFileName(), _task.fileServerID,
                _task.chunkIndex);

        // Set command to scp
        ProcessBuilder chunkTransfer = new ProcessBuilder(
                "scp", _task.chunkName, "root@fileContainer" + _task.fileServerID + ":~");

        try {
            // scps the encrypted fileChunk into the destination fileContainer
            Process process = chunkTransfer.start();
            if (process.waitFor() != 0) {
                byte[] errBytes = process.getErrorStream().readAllBytes();
                String errStr = new String(errBytes);
                throw new IOException(errStr);
            }

            // Set command to remove local chunk copy
            chunkTransfer.command("rm", _task.chunkName);

            // remove local copy of chunk
            process = chunkTransfer.start();
            if (process.waitFor() != 0) {
                byte[] errBytes = process.getErrorStream().readAllBytes();
                String errStr = new String(errBytes);
                throw new IOException(errStr);
            }
        } catch (Exception e) {
            logger.log("Failed to move fileChunk %s to container %d. Cause: %s", _task.chunkName,
                    _task.fileServerID, e.getMessage());
        }

        logger.log("Completed Task: Upload fileChunk %s to Container %d",
                _task.chunkName, _task.fileServerID);

        
        // if all chunks completed
        MySQLDB db = new MySQLDB(".logFile.txt");
        int remainingChunks = db.remainingChunks(_task.instruction.userID, _task.instruction.getFileName());
        
        if (remainingChunks == -1) {
            db.confirmFileUpload(_task.instruction.userID, _task.instruction.getFileName());
        }
    }

    private void CreateDownloadTasks(Instruction _instruction) {
        // Retrieve the file's chunks + fileServer locations from sql database
        ArrayList<Pair<Integer, Integer>> chunks;
        chunks = mySQLDB.retrieveFileChunks(_instruction.userID, _instruction.getFileName());

        long lockID = System.currentTimeMillis();
        ArrayList<Task> downloadTasks = new ArrayList<>();

        // Create tasks for each chunk, chunks stored as format: [userID]_[fileOriginalName][chunkNumber].en
        for (var ciPair : chunks) {
            int container = ciPair.getKey();
            int index = ciPair.getValue();
            int processingTime = taskTimeRandom.nextInt(60) + 30;
            processingTime = (int)(processingTime * delayModifier);
            String chunkName = _instruction.userID + "_" + _instruction.fileName + index + ".en";
            Task newTask = new Task(_instruction, chunkName, index, processingTime, lockID);
            newTask.fileServerID = container;
                    
            downloadTasks.add(newTask);
        }
        
        if (downloadTasks.isEmpty()) {
            logger.log("Error Creating Download Task: no Chunks for File %s were Found", _instruction.fileName);
            return;
        }
        
        int nChunks = downloadTasks.size();
        System.out.printf("%d chunks to process\n", nChunks);
        
        ArrayList<String> msgs = new ArrayList<>();
        while (!downloadTasks.isEmpty()) {
            Task dt = downloadTasks.get(0);
            downloadTasks.remove(0);
            int containerID = dt.fileServerID;
            dt.nChunks = nChunks;
            
            addToContainer(containerID, dt);
            
            String msg = String.format("Task Created: Retrieve Chunk %s from FileContainer %d\n", 
                    dt.chunkName, dt.fileServerID);
            msgs.add(msg);
        }
        
        
        logger.log(Arrays.toString(msgs.toArray()));
    }

    private void FinaliseDownloadTask(Task _task) {
        // scp encrypted file chunk from fileContainer into loadBalancer
        String fetch = "root@fileContainer" + _task.fileServerID + ":" + _task.chunkName;
        ProcessBuilder chunkTransfer = new ProcessBuilder("scp", fetch, ".");

        try {
            // scps the encrypted fileChunk into the load balancer
            Process process = chunkTransfer.start();
            if (process.waitFor() != 0) {
                byte[] errBytes = process.getErrorStream().readAllBytes();
                String errStr = new String(errBytes);
                throw new IOException(errStr);
            }
        } catch (Exception e) {
            logger.log("Failed to move fileChunk %s from container %d to Load Balancer. Cause: %s",
                    _task.chunkName, _task.fileServerID, e.getMessage());
        }

        // cannot merge chunks into 1 file untill all chunks retrieved
        MySQLDB db = new MySQLDB(".logFile.txt");
        int remainingChunks = db.remainingChunks(_task.instruction.userID, _task.instruction.getFileName());
        
        if (remainingChunks > 0) {
            logger.log("Completed Task: Download fileChunk %s from Container %d",
                    _task.chunkName, _task.fileServerID);
            return;
        }

        // Merge into file of format [userID]_[fileOriginalName].type
        String fileName = FileEncrypter.decryptFile(_task.instruction.userID,
                _task.instruction.fileName, _task.instruction.extension, _task.nChunks);
        if (fileName.isEmpty()) {
            logger.log("Failed to combine fileChunks for file: %s.", _task.instruction.fileName);
            return;
        }

        // scp file from loadBalancer into userPortal local as [fileOriginalName].type
        String destination = "userPortal:~/" + _task.instruction.recipientID + "/" + _task.instruction.getFileName();
        ProcessBuilder fileTransfer = new ProcessBuilder("scp", fileName, destination);

        try {
            // scps the encrypted fileChunk into the loadBalancer
            Process process = fileTransfer.start();
            if (process.waitFor() != 0) {
                byte[] errBytes = process.getErrorStream().readAllBytes();
                String errStr = new String(errBytes);
                throw new IOException(errStr);
            }

            // Set command to remove local file copy
            fileTransfer.command("rm", fileName);

            // remove local copy of file
            process = fileTransfer.start();
            if (process.waitFor() != 0) {
                byte[] errBytes = process.getErrorStream().readAllBytes();
                String errStr = new String(errBytes);
                throw new IOException(errStr);
            }
        } catch (Exception e) {
            logger.log("Failed to move file %s to UserPortal. Cause: %s", _task.instruction.getFileName(),
                e.getMessage());
        }
        
        

        logger.log("Completed Task: Retrieve user file %s", _task.instruction.fileName);
    }

    private void createRemovalTask(Instruction _instruction) {
        // Retrieve the file's chunks + fileServer locations from sql database
        ArrayList<Pair<Integer, Integer>> chunks;
        chunks = mySQLDB.retrieveFileChunks(_instruction.userID, _instruction.fileName + _instruction.extension);

        // Create tasks for each chunk, chunks stored as format: [userID]_[fileOriginalName][chunkNumber].en
        long lockID = System.currentTimeMillis();
        ArrayList<Task> removeTasks = new ArrayList<>();

        for (var ciPair : chunks) {
            int container = ciPair.getKey();
            int index = ciPair.getValue();
            int processingTime = taskTimeRandom.nextInt(60) + 30;
            processingTime = (int)(processingTime * delayModifier);

            String chunkName = _instruction.userID + "_" + _instruction.fileName + index + ".en";
            Task newTask = new Task(_instruction, chunkName, index, processingTime, lockID);
            newTask.fileServerID = container;
            
            removeTasks.add(newTask);
        }

        // Failed to find any filechunks for specified file
        if (removeTasks.isEmpty()) {
            logger.log("Error Creating Removal Task: no Chunks for File %s were Found", _instruction.fileName);
            return;
        }

        
        
        ArrayList<String> msgs = new ArrayList<>();
        while (!removeTasks.isEmpty()) {
            Task dt = removeTasks.get(0);
            removeTasks.remove(0);
            
            int containerID = dt.fileServerID;
            addToContainer(containerID, dt);

            String msg = String.format("Task Created: Remove Chunk %s from FileContainer %d\n",
                    dt.chunkName, dt.fileServerID);
            msgs.add(msg);
        }

        logger.log(Arrays.toString(msgs.toArray()));
    }

    private void finaliseRemovalTask(Task _task) {
        // ssh and remove fileChunk from container
        String container = "root@fileContainer" + _task.fileServerID;
        String action = "rm " + _task.chunkName;
        ProcessBuilder removeFile = new ProcessBuilder("ssh", container, action);

        try {
            Process removeProcess = removeFile.start();
            if (removeProcess.waitFor() != 0) {
                byte[] errBytes = removeProcess.getErrorStream().readAllBytes();
                String errStr = new String(errBytes);
                throw new IOException(errStr);
            }

        } catch (Exception e) {
            logger.log("Failed to remove Chunk file %s from container %d. Cause: %s",
                    _task.chunkName, _task.fileServerID, e.getMessage());
            return;
        }

         MySQLDB db = new MySQLDB(".logFile.txt");
         db.fileRemoveRemote(_task.instruction.userID, _task.instruction.getFileName());
        
        logger.log("Completed Task: Remove file %s.", _task.instruction.fileName + _task.instruction.extension);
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
                case REMOVE_FILE:
                    createRemovalTask(instruction);
                    break;

                case RETURN_CONTAINER_STATUS:
                    ReturnFileContainerInfo();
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