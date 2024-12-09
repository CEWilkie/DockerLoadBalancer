package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import javafx.util.Pair;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;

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
        CREATE_FILE, RETRIEVE_FILE, APPEND_FILE, WRITE_FILE,
        FILE_NAME, FILE_CONTENTS, END_FILE,

        // Further Server Instructions
        DATA, CLOSE_SERVER, NO_INSTRUCTION, END_INSTRUCTION,
    }

    // FileServers
    private int numFileServers;
    private final Thread fileManagementThread = new Thread(this::HandleFiles);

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
        // Startup threads
        fileManagementThread.start();
        UserFunctions[] ufValues = UserFunctions.values();

        // Mainloop
        boolean running = true;
        while (running) {
            // start of instruction chain
            Instruction instruction = GetInstruction();
            switch (instruction.getKey()) {
                case CREATE_FILE:
                    CreateFile(instruction.getValue());
                    break;

                case RETRIEVE_FILE:
                    RetrieveFile(instruction.getValue());
                    break;

                default: // NO_INSTRUCTION
            }


        }

        try {
            // waits for remaining fileServer tasks to complete
            fileManagementThread.join();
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
        Instruction result = new Instruction(UserFunctions.NO_INSTRUCTION, "");

        try {
            // recieve incoming requests from user
            String instructionStr = userInputStream.readLine();
            String[] instructionArgs = instructionStr.split(" ", 2);

            try {
                // Convert first argument into instruction
                UserFunctions instruction = UserFunctions.values()[Integer.parseInt(instructionArgs[0])];
                if (instructionArgs.length > 1)
                    result = new Instruction(instruction, instructionArgs[1]);
                else
                    result = new Instruction(instruction, "");
            }
            catch (NumberFormatException e) {
                result = new Instruction(UserFunctions.DATA, instructionStr);
            }
            catch (NullPointerException e) {
                return result;
            }
        }
        catch (IOException e) {
            // failed to read line
            System.out.printf("Failed to read input: %s\n", e.getMessage());
        }

        return result;
    }

    private void CreateFile(String _fileName) {
        System.out.printf("Creating file %s\n", _fileName);
        Instruction contents = new Instruction(UserFunctions.DATA, "");
        ArrayList<String> fileStrings = new ArrayList<>();
        while (contents.getKey() != UserFunctions.END_INSTRUCTION) {
            contents = GetInstruction();
            fileStrings.add(contents.getValue());
        }

        File createFile = new File("Files/" + _fileName);
        try {
            createFile.createNewFile();
            FileOutputStream cfWriter = new FileOutputStream(createFile);

            for (String s : fileStrings) {
                cfWriter.write((s + "\n").getBytes());
            }
        }
        catch (IOException e) {
            System.out.printf("Failed to create file: %s. Error: %s\n", _fileName, e.getMessage());
        }
    }

    private void RetrieveFile(String _fileName) {

    }


    /*
    Thread Two, perform tasks on files
     */

    private void HandleFiles() {
        // Process files
        // + implement algorithms
        // + prevent fileserver overloading
    }






    public static void main(String[] args) {
        LoadBalancer loadBalancer = new LoadBalancer();
        loadBalancer.Run();
    }
}