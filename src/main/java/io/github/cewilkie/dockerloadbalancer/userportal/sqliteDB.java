/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Project/Maven2/JavaApp/src/main/java/${packagePath}/${mainClassName}.java to edit this template
 */
package io.github.cewilkie.dockerloadbalancer.userportal;

import java.io.*;
import java.sql.*;

import java.util.Base64;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Arrays;
import java.util.Random;
import java.util.Scanner;

import io.github.cewilkie.dockerloadbalancer.universal.Logger;


import io.github.cewilkie.dockerloadbalancer.universal.DatabaseConnector;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.util.Pair;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;


public class sqliteDB {
    // Connection
    private String fileName = "jdbc:sqlite:comp20081.db";

    // Encryption
    private Random random = new SecureRandom();
    private String characters = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private int iterations = 10000;
    private int keylength = 256;
    private String saltValue;

    // Logger
    Logger logger;
    
    /**
     * @brief constructor - generates the salt if it doesn't exists or load it from the file .salt
     */

    sqliteDB() {
        try {
            // set up logger
            logger = new Logger(".logFile.txt");

            // set up salt file
            File fp = new File(".salt");
            if (!fp.exists()) {
                saltValue = this.getSaltvalue(30);
                FileWriter myWriter = new FileWriter(fp);
                myWriter.write(saltValue);
                myWriter.close();
            } else {
                Scanner myReader = new Scanner(fp);
                while (myReader.hasNextLine()) {
                    saltValue = myReader.nextLine();
                }
            }
        } catch (FileNotFoundException fnfe) {
            logger.log("Failed to open Log File '.logFile.txt'. Cause: %s", fnfe.getMessage());
        } catch (IOException e) {
            logger.log("'.salt' File Missing. Failed to create Salt File. Cause: %s", e.getMessage());
        }
    }

    private Connection openConnection() {
        try {
            // DriverManager: The basic service for managing a set of JDBC drivers.
            DriverManager.setLoginTimeout(5);
            Connection c = DriverManager.getConnection(fileName);
            if (c != null) {
                logger.log("Database Connection Successful");
            } else {
                logger.log("Failed to make Database connection. Cause? Unknown");
            }
            return c;
        } catch (SQLException e) {
            logger.log("sqlite Connection Failed: " + e.getMessage());
            return null;
        }
    }

    public ResultSet retrieveTableData(String _table) {
        String query = "select * from ?";
        PreparedStatement ps = DatabaseConnector.prepareStatement(openConnection(), query,
                new DatabaseConnector.Type[]{DatabaseConnector.Type.STRING}, new Object[]{_table});

        ResultSet rs = null;

        try {
            rs = ps.executeQuery();
        } catch (SQLException sqle) {
            logger.log("Failed to retrieve data for table %s, Cause: %s", _table, sqle.getMessage());
        }

        return rs;
    }



    public User registerUser(String _user, String _encPass, boolean _admin) {
        String register = "insert into Users (name, password, admin) values (?,?,?)";
        PreparedStatement ps = DatabaseConnector.prepareStatement(openConnection(), register,
                new DatabaseConnector.Type[]{DatabaseConnector.Type.STRING, DatabaseConnector.Type.STRING, DatabaseConnector.Type.BOOLEAN},
                new Object[]{_user, _encPass, _admin});

        try {
            ps.executeUpdate();
        } catch (SQLException sqle) {
            logger.log("Failed to register new User %s. Cause: %s", _user, sqle.getMessage());
        }

        Pair<Integer, Boolean> newUserInfo = validateUser(_user, _encPass);
        if (newUserInfo.getKey() == -1) return null;
        return new User(newUserInfo.getKey(), _user, newUserInfo.getValue());
    }


    public void removeUser(int _userID) {
        String remove = "delete from Users where id = ?";
        PreparedStatement ps = DatabaseConnector.prepareStatement(openConnection(), remove,
                new DatabaseConnector.Type[]{DatabaseConnector.Type.INT}, new Object[]{_userID});

        try {
            ps.executeUpdate();
        } catch (SQLException sqle) {
            logger.log("Failed to remove UserID %s. Cause: %s", _userID, sqle.getMessage());
        }
    }


    public Pair<Integer, Boolean> validateUser(String _user, String _pass) {
        String query = "select id, admin from Users where name = ? and password = ?";
        PreparedStatement ps = DatabaseConnector.prepareStatement(openConnection(), query,
                new DatabaseConnector.Type[]{DatabaseConnector.Type.STRING, DatabaseConnector.Type.STRING},
                new Object[] {_user, _pass});

        Pair<Integer, Boolean> returnUser = new Pair<>(-1, false);

        try {
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                returnUser = new Pair<>(rs.getInt("id"), rs.getBoolean("admin"));
            }
        } catch (SQLException sqle) {
            logger.log("Failed to validate user %s. Cause: %s", _user, sqle.getMessage());
        }

        return returnUser;
    }

    public boolean getUserAdminPriv(int _userID) {
        String query = "select admin from Users where id = ? and admin = true";
        PreparedStatement ps = DatabaseConnector.prepareStatement(openConnection(), query,
                new DatabaseConnector.Type[]{DatabaseConnector.Type.INT}, new Object[]{_userID});
        ResultSet rs;
        try {
            rs = ps.executeQuery();
            if (!rs.next()) return false; // no data
            else return rs.getBoolean("admin");
        } catch (SQLException sqle) {

        }
        return false;
    }





    public ObservableList<UserFile> getUserFiles(int _userID) {
        ObservableList<UserFile> userFiles = FXCollections.observableArrayList();

        String query = "select fileName, accessLevel from Files where ownerID = ?";
        PreparedStatement ps = DatabaseConnector.prepareStatement(openConnection(), query,
                new DatabaseConnector.Type[]{DatabaseConnector.Type.INT},
                new Object[]{_userID});

        ResultSet rs = null;
        try {
            rs = ps.executeQuery();
            while (rs.next()) {
                String fileName = rs.getString("fileName");
                UserFile.AccessLevel accessLevel = UserFile.AccessLevel.values()[rs.getInt("accessLevel")];
                userFiles.add(new UserFile(fileName, false, accessLevel));
            }
        } catch (SQLException sqle) {
            logger.log("Failed to retrieve Files for user %d. Cause: %s", _userID, sqle.getMessage());
        }

        return userFiles;
    }

    public ResultSet getFileRecord(int _userID, String _fileName) {
        String query = "select * from Files where ownerID = ? and fileName = ? and remote >= 1";
        PreparedStatement ps = DatabaseConnector.prepareStatement(openConnection(), query,
                new DatabaseConnector.Type[]{DatabaseConnector.Type.INT, DatabaseConnector.Type.STRING},
                new Object[]{_userID, _fileName});

        ResultSet rs;

        try {
            rs = ps.executeQuery();
            return rs;
        } catch (SQLException sqle) {
            logger.log("Failed to find User %d File %s. Cause: %s", _userID, _fileName, sqle.getMessage());
            return null;
        }
    }

    public boolean checkFileRemote(int _userID, String _fileName, int[] _remoteValues) {
        // remote: 0 = local, 1 = remote, 2 = local/remote
        ResultSet rs = getFileRecord(_userID, _fileName);
        int remoteVal = -1;

        try {
            if (!rs.next()) {
                UserInterfaceElements.dialogue("Error!", "The File Requested: " + fileName +
                        " was not found in the local database. Suggested Actions: try refreshing the database.");
                return false;
            }

            // retrieve value for 'remote'
            remoteVal = rs.getInt("remote");

        } catch (SQLException sqle) {
            logger.log("Error occured whilst attempting to determine if File exists Locally. Cause: %s", sqle.getMessage());
        }

        // Check remote value in _remoteValues list

        boolean match = false;
        for (int value : _remoteValues) {
            if (value == remoteVal) {
                match = true;
                break;
            }
        }

        return match;
    }




















    private String getSaltvalue(int length) {
        StringBuilder finalval = new StringBuilder(length);

        for (int i = 0; i < length; i++) {
            finalval.append(characters.charAt(random.nextInt(characters.length())));
        }

        return new String(finalval);
    }

    /* Method to generate the hash value */
    private byte[] hash(char[] password, byte[] salt) throws InvalidKeySpecException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keylength);
        Arrays.fill(password, Character.MIN_VALUE);
        try {
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
            return skf.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new AssertionError("Error while hashing a password: " + e.getMessage(), e);
        } finally {
            spec.clearPassword();
        }
    }

    public String generateSecurePassword(String password) throws InvalidKeySpecException {
        String finalval = null;

        byte[] securePassword = hash(password.toCharArray(), saltValue.getBytes());

        finalval = Base64.getEncoder().encodeToString(securePassword);

        return finalval;
    }
}
