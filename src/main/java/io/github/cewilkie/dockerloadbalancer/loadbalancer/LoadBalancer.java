package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import javafx.util.Pair;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Random;

/*
Constantly running on a docker container
recieves user function + argument string
 */


class Instruction extends Pair<LoadBalancer.UserFunctions, String> {
    public Instruction(LoadBalancer.UserFunctions _userFunction, String _s) {
        super(_userFunction, _s);
    }
}

public class LoadBalancer {
    // Server
    public static final int port = 6969;
    private ServerSocket serverSocket;

    // User
    private Socket user;
    private BufferedReader userInputStream;
    private UserFunctions currentInstruction = UserFunctions.NO_INSTRUCTION;
    public enum UserFunctions {
        // Files
        UPLOAD_FILE, DOWNLOAD_FILE, UPDATE_FILE,

        // Further Server Instructions
        CLOSE_SERVER, NO_INSTRUCTION,
    }

    // FileServers
    private ArrayList<FileServer> fileServers;
    private final Thread userFunctionThread = new Thread(this::HandleUserFunctions);

    // Tasks
    Random taskTimeRandom = new Random();
    ArrayList<Task> waitingTasks = new ArrayList<>();
    ArrayList<Task> processingTasks = new ArrayList<>();
    ArrayList<Task> completedTasks = new ArrayList<>();

    private void AwaitUserConnection() throws IOException {
        user = serverSocket.accept();
        System.out.printf("User Connected via port %d\n", user.getPort());

        InputStream input = user.getInputStream();
        userInputStream = new BufferedReader(new InputStreamReader(input));
    }

    /*
    Setup LoadBalancer
     */

    public LoadBalancer() {
        try {
            serverSocket = new ServerSocket(port);
            System.out.printf("Server Listening via port %d\n", port);

            // Await for user portal connection
            AwaitUserConnection();

            // Await however many fileServer connections
//            numFileServers = 4;
//            AwaitFileServerConnections();
        }
        catch (IOException e) {
            System.out.printf("Failed to open server on port %d. Exception: %s\n", port, e.getMessage());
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
            // Move task out of waiting if resource is free
            for (var task : waitingTasks) {
                // Determine priority task
            }


            // Process Tasks
            for (var task : processingTasks) {

            }


            // Finalise



        }


        try {
            // waits for remaining fileServer tasks to complete
            userFunctionThread.join();
            serverSocket.close();
        }
        catch (IOException e) {
            // Close failed somehow
        }
        catch (InterruptedException e) {
            System.out.printf("Failed to close thread properly. %s\n", e.getMessage());
        }
    }

    private Instruction GetInstruction() {
        // default to no instruction
        Instruction result = new Instruction(UserFunctions.NO_INSTRUCTION, "");

        try {
            // receive incoming instruction arguments from user and split
            // second argument should be a filename
            String instructionStr = userInputStream.readLine();
            String[] instructionArgs = instructionStr.split(" ", 2);

            // Convert first argument into instruction code
            UserFunctions instruction = UserFunctions.values()[Integer.parseInt(instructionArgs[0])];

            if (instructionArgs.length > 1)
                result = new Instruction(instruction, instructionArgs[1]);
            else
                result = new Instruction(instruction, "");
        }
        catch (IOException e) {
            // failed to read line, default to no instruction
            System.out.printf("Failed to read input: %s\n", e.getMessage());
        }

        return result;
    }

    private void UploadFile(String _fileName) {
        // Read the file from Waiting directory. This file should be scp'd into the container before making an
        // instruction

        ArrayList<String> fileChunkNames = new ArrayList<>();

        try {
            // Encrypts and splits file into 4 chunks
            File fileToEncrypt = new File("loadBalancerLocal/Waiting/" + _fileName);
            fileChunkNames = FileEncrypter.encryptFile(fileToEncrypt, "loadBalancerLocal/Waiting/");
        }
        catch (Exception e) {
            System.out.printf("Error: %s\n", e.getMessage());
        }

        // Create task for each of the chunks to be processed
        for (String fileChunkName : fileChunkNames) {
            Task fileTask = new Task(UserFunctions.UPLOAD_FILE, fileChunkName,
                    taskTimeRandom.nextInt(30, 90));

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
            fileTask.AssignFileServer(leastBusy);
            waitingTasks.add(fileTask);
        }
    }

    private void DownloadFile(String _fileName) {

    }

    private void UpdateFile(String _fileName) {
        // TODO: UpdateFile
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
            switch (instruction.getKey()) {
                case UPLOAD_FILE:
                    UploadFile(instruction.getValue());
                    break;
                case DOWNLOAD_FILE:
                    DownloadFile(instruction.getValue());
                    break;
                case UPDATE_FILE:
                    UpdateFile(instruction.getValue());
                    break;

                case CLOSE_SERVER:
                    break;

                default: // NO_INSTRUCTION
            }
        }

        // End of thread
        System.out.println("HandleUserFunction thread has reached end.");
    }






    public static void main(String[] args) {
        LoadBalancer loadBalancer = new LoadBalancer();
        loadBalancer.Run();
    }
}