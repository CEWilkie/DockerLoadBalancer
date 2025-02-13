package io.github.cewilkie.dockerloadbalancer.userportal;

import com.jcraft.jsch.Channel;
import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import io.github.cewilkie.dockerloadbalancer.loadbalancer.MySQLDB;
import io.github.cewilkie.dockerloadbalancer.universal.Logger;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.*;
import java.lang.reflect.Array;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * JavaFX App
 */

public class App extends Application {
    private static Thread syncThread = new Thread(App::syncDatabase);
    private static AtomicBoolean runSync = new AtomicBoolean(true);

    private static final sqliteDB sqliteDB = new sqliteDB();
    private static final MySQLDB mySQLDB = new MySQLDB(".logFile.txt");

    @Override
    public void start(Stage stage) throws IOException {
        Stage secondaryStage = new Stage();

        // Load FXML
        FXMLLoader loader = new FXMLLoader();
        loader.setLocation(getClass().getResource("login.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 640, 480);
        secondaryStage.setScene(scene);
        secondaryStage.setTitle("Login Page");
        secondaryStage.setOnCloseRequest(event -> {
            try {
                runSync.set(false);
                syncThread.join();
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        });

        secondaryStage.show();
    }

    public static void main(String[] args) {
        // Start thread to sync databases every few minutes
        // joins on window closure
        syncThread.start();
        
        // GUI
        launch(args);


    }

    private static void syncDatabase() {
        try {
            new Logger(".logFile.txt").log("Begin Database Sync");
        } catch (FileNotFoundException fnfe) {
            System.out.printf("Beggining Database Sync. LogFile not found. Cause: %s", fnfe.getMessage());
        }
        
        
        // Users - ensure record of each user exists in remote.
        ArrayList<User> users = sqliteDB.getAllUsers();
        for (User user : users) {
            boolean exists = mySQLDB.userExists(user.getID());
            if (!exists) {
                // Create remote record of User if it doesnt already exist
                mySQLDB.addUser(user.getID(), user.getName(), user.isAdmin());
            }
            else {
                // Ensure remote details match
                mySQLDB.updateUser(user.getID(), user.getName(), user.isAdmin());
            }
        }

        // If user Doesnt exist in local, remove from Remote.
        ArrayList<Integer> remoteIDs = mySQLDB.getAllUserIDs();
        for (int id : remoteIDs) {
            boolean inLocal = false;
            for (User user : users) {
                if (user.getID() == id) {
                    inLocal = true;
                    break;
                }
            }

            if (!inLocal) {
                mySQLDB.removeUser(id);
            }
        }

        // Files
        ArrayList<UserFile> localFiles = sqliteDB.getAllFiles();
        for (UserFile file : localFiles) {
            // Recieve update on if file is remote
            boolean remote = mySQLDB.fileIsRemote(file.getCreatorID(), file.getName());
            if (remote) {
                sqliteDB.updateFileRemote(file.getOwnerID(), file.getName(), 2);
            }
        }

        // No requirement to upload local file info to Remote, that is handled if a file is sent to LoadBalancer

        // Wait, before recursive calling
        try {
            int sleptTime = 0;
            while (sleptTime < 5 * 60 * 1000) { // 5mins
                Thread.sleep(10 * 1000);
                sleptTime += (10*1000);
                if (!runSync.get()) break;
            }
        } catch (InterruptedException ie) {};

        if (runSync.get()) syncDatabase();
        // else exits recursive chain
    }
}