package io.github.cewilkie.dockerloadbalancer.userportal;

import io.github.cewilkie.dockerloadbalancer.loadbalancer.LoadBalancer;
import io.github.cewilkie.dockerloadbalancer.universal.Logger;
import javafx.util.Pair;

import java.io.*;
import java.net.Socket;
import java.util.ArrayList;

public class User {
    private int userID = -1;
    private String username = "UNSET_NAME";
    private boolean isAdmin = false;

    // Connection to LoadBalancer
    private Socket userSocket;

    static Logger logger;
    static {
        try {
            logger = new Logger(".logFile.txt");
        } catch (FileNotFoundException e) {
            System.out.printf("Failed to initialise static User Logger: %s\n", e.getMessage());
        }
    }

    User(int _userID, String _user, boolean _isAdmin) {
        userID = _userID;
        username = _user;
        isAdmin = _isAdmin;

        // open connection to loadBalancer
        try {
            userSocket = new Socket("loadBalancer", 23);
        } catch (IOException e) {
            logger.log("User Failed to open connection to LoadBalancer. Cause: %s", e.getMessage());
        }
    }
    
    void logOut() { 
        try {
            if (userSocket != null) userSocket.close();
        } catch (IOException e) {
            logger.log("User Failed to close connection to LoadBalancer. Cause: %s", e.getMessage());
        }
    }

    public boolean instructLoadBalancer(LoadBalancer.UserFunctions _function, String _fileName) {
        String message = String.format("%d %d %s", _function.ordinal(), userID, _fileName);

        if (userSocket == null) {
            logger.log("Failed to send instruction [%s] to loadBalancer. Cause: No Valid Socket Connection",
                    message);
            return false;
        }

        try {
            OutputStream os = userSocket.getOutputStream();
            PrintWriter messageWriter = new PrintWriter(os, true);

            messageWriter.println(message);
            messageWriter.flush(); // Backup for autoflush
            
            return true;
        } catch (IOException e) {
            logger.log("Failed to send instruction [%s] to loadBalancer. Cause: %s",
                    message, e.getMessage());
            return false;
        }
    }

    public boolean instructLoadBalancer(int _creatorID, LoadBalancer.UserFunctions _function, String _fileName) {
        String message = String.format("%d %d %s %d", _function.ordinal(), userID, _fileName, _creatorID);

        if (userSocket == null) {
            logger.log("Failed to send instruction [%s] to loadBalancer. Cause: No Valid Socket Connection",
                    message);
            return false;
        }

        try {
            OutputStream os = userSocket.getOutputStream();
            PrintWriter messageWriter = new PrintWriter(os, true);

            messageWriter.println(message);
            messageWriter.flush(); // Backup for autoflush
            
            return true;
        } catch (IOException e) {
            logger.log("Failed to send instruction [%s] to loadBalancer. Cause: %s",
                    message, e.getMessage());
            return false;
        }
    }
    
    public String retrieveLoadBalancerMessage(String _waitForMessage) {
        try {
            InputStreamReader isr =  new InputStreamReader(userSocket.getInputStream());
            BufferedReader messageReader = new BufferedReader(isr);

            // Will hang whilst waiting for a message
            return messageReader.readLine();
        } catch (IOException e) {
            logger.log("Failed to retrive messages from loadBalancer. Cause: %s", e.getMessage());
            return null;
        }
    }

    public ArrayList<FileContainerInfo> retrieveContainerStatuses() {
        if (userSocket == null) return new ArrayList<>();

        ArrayList<FileContainerInfo> fileContainerInfos = new ArrayList<>();

        try {
            InputStreamReader isr =  new InputStreamReader(userSocket.getInputStream());
            BufferedReader messageReader = new BufferedReader(isr);
            
            // Wait for buffer to be ready
            while (!messageReader.ready()) {
                System.out.printf("WAITING \n");
                try {
                  Thread.sleep(500);
                } catch (Exception e) {}
            }
            
            System.out.printf("READING\n");
            
            String line;
            while ((line = messageReader.readLine()) != null) {
                System.out.printf("%s\n", line);
                String[] lineArgs = line.split(" ");

                // Is info in line for File Container
                if (lineArgs[0].equals("FC")) {
                    System.out.printf("LA1 : %s\n", lineArgs[1]);
                    if (lineArgs[1].equals("END")) break;

                    int id = Integer.parseInt(lineArgs[1]);
                    int tasks = Integer.parseInt(lineArgs[2]);
                    int totalTaskTime = Integer.parseInt(lineArgs[3]);

                    FileContainerInfo fci = new FileContainerInfo(id, tasks, totalTaskTime);
                    fileContainerInfos.add(fci);
                }

                // line doesnt begin with FC, discard
            }
        } catch (IOException e) {
            logger.log("Failed to retrieve File Container Info from loadBalancer. Cause: %s", e.getMessage());
            return new ArrayList<>();
        }

        //
        for (int i = 0; i < fileContainerInfos.size(); i++) {
            FileContainerInfo fci = fileContainerInfos.get(i);
            fci.calculateRelativeLoad(fileContainerInfos);
        }

        return fileContainerInfos;
    }


    public int getID() { return userID; }
    public String getName() { return username; }
    public boolean isAdmin() { return isAdmin; }

    /*
    Access local sqlite db to attempt login
     */

    public static User attemptLogin(String _user, String _pass) {
        sqliteDB db = new sqliteDB();

        try {
            // encrypt password
            _pass = db.generateSecurePassword(_pass);
            Pair<Integer, Boolean> user = db.validateUser(_user, _pass);
            if (user.getKey() != -1) {
                return new User(user.getKey(), _user, user.getValue());
            }
            else return null;
        } catch (Exception e) {
            logger.log("Validation Error when user %s attempted login. %s", _user, e.getMessage());
            return null;
        }
    }
}
