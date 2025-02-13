/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Project/Maven2/JavaApp/src/main/java/${packagePath}/${mainClassName}.java to edit this template
 */
package io.github.cewilkie.dockerloadbalancer.userportal;

import java.io.*;
import java.sql.*;

import java.util.*;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import io.github.cewilkie.dockerloadbalancer.universal.Logger;


import io.github.cewilkie.dockerloadbalancer.universal.DatabaseConnector;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.util.Pair;
import org.sqlite.SQLiteConfig;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;





public class sqliteDB {
    // Connection
    private final String fileName = "jdbc:sqlite:comp20081.db";

    // Encryption
    private final Random random = new SecureRandom();
    private final String characters = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private final int iterations = 10000;
    private final int keylength = 256;
    private String saltValue;

    // Sync Thread Locking
    public static Lock syncLock = new ReentrantLock();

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
            SQLiteConfig config = new SQLiteConfig();
            config.enforceForeignKeys(true);

            DriverManager.setLoginTimeout(5);
            Connection c = DriverManager.getConnection(fileName, config.toProperties());
            if (c != null) {
//                logger.log("Database Connection Successful");
            } else {
                logger.log("Failed to make Database connection. Cause? Unknown");
            }
            return c;
        } catch (SQLException e) {
            logger.log("sqlite Connection Failed: " + e.getMessage());
            return null;
        }
    }

    public User registerUser(String _user, String _encPass, boolean _admin) {
        String register = "insert into Users (name, password, admin) values (?,?,?)";
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(register)) {

            DatabaseConnector.prepareStatement(ps, register,
                    new DatabaseConnector.Type[]{DatabaseConnector.Type.STRING, DatabaseConnector.Type.STRING, DatabaseConnector.Type.BOOLEAN},
                    new Object[]{_user, _encPass, _admin});

            ps.executeUpdate();
        } catch (SQLException sqle) {
            logger.log("Failed to register new User %s. Cause: %s", _user, sqle.getMessage());
        }

        syncLock.unlock();

        Pair<Integer, Boolean> newUserInfo = validateUser(_user, _encPass);
        if (newUserInfo.getKey() == -1) return null;
        return new User(newUserInfo.getKey(), _user, newUserInfo.getValue());
    }


    public void removeUser(int _userID) {
        String remove = "delete from Users where id = ?";
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(remove)) {
            DatabaseConnector.prepareStatement(ps, remove,
                    new DatabaseConnector.Type[]{DatabaseConnector.Type.INT},
                    new Object[]{_userID});

            ps.executeUpdate();
        } catch (SQLException sqle) {
            logger.log("Failed to remove UserID %s. Cause: %s", _userID, sqle.getMessage());
        }

        syncLock.unlock();
    }

    public void userChangeName(int _userID, String _newName) {
        String update = "update Users set name = ? where id = ?";
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                    new DatabaseConnector.Type[]{DatabaseConnector.Type.STRING, DatabaseConnector.Type.INT},
                    new Object[]{_newName, _userID});

            ps.executeUpdate();
        } catch (SQLException sqle) {
            logger.log("Failed to Change UserID %d Name to %s. Cause: %s", _userID, _newName, sqle.getMessage());
        }

        syncLock.unlock();
    }

    public void userChangePassword(int _userID, String _password) {
        String update = "update Users set password = ? where id = ?";
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                    new DatabaseConnector.Type[]{DatabaseConnector.Type.STRING, DatabaseConnector.Type.INT},
                    new Object[]{_password, _userID});

            ps.executeUpdate();
        } catch (SQLException sqle) {
            logger.log("Failed to Change UserID %d Password. Cause: %s", _userID, sqle.getMessage());
        }

        syncLock.unlock();
    }

    public Pair<Integer, Boolean> validateUser(String _user, String _pass) {
        String query = "select id, admin from Users where name = ? and password = ?";
        Pair<Integer, Boolean> returnUser = new Pair<>(-1, false);
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new DatabaseConnector.Type[]{DatabaseConnector.Type.STRING, DatabaseConnector.Type.STRING},
                    new Object[] {_user, _pass});

            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                returnUser = new Pair<>(rs.getInt("id"), rs.getBoolean("admin"));
            }
        } catch (SQLException sqle) {
            logger.log("Failed to validate user %s. Cause: %s", _user, sqle.getMessage());
        }

        syncLock.unlock();
        return returnUser;
    }

    public int getUserID(String _userName) {
        String query = "select id from Users where name = ?";
        syncLock.lock();

        int result = -1;

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new DatabaseConnector.Type[]{DatabaseConnector.Type.STRING},
                    new Object[]{_userName});

            ResultSet rs = ps.executeQuery();
            if (rs.next()) result = rs.getInt("id");
        } catch (SQLException sqle) {
            logger.log("Failed to retrieve id for User Name %s. Cause: %s", _userName, sqle.getMessage());
        }

        syncLock.unlock();
        return result;
    }

    public ArrayList<User> getAllUsers() {
        String query = "select id, name, admin from Users";
        syncLock.lock();

        ArrayList<User> users = new ArrayList<>();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query, new DatabaseConnector.Type[]{}, new Object[]{});

            ResultSet rs = ps.executeQuery();
            while (!rs.next()) {
                int id = rs.getInt("id");
                String name = rs.getString("name");
                boolean admin = rs.getBoolean("admin");
                users.add(new User(id, name, admin));
            }

        } catch (SQLException sqle) {
            logger.log("Failed to retrieve User information. Cause: %s", sqle.getMessage());
        }

        syncLock.unlock();
        return users;
    }



    public boolean addUserFile(int _ownerID, String _fileName, int _accessLevel, int _remote, int _creatorID) {
        String update = "insert into Files (ownerID, fileName, accessLevel, remote, creatorID) values " +
                "(?, ?, ?, ?, ?)";
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                    new DatabaseConnector.Type[]{DatabaseConnector.Type.INT, DatabaseConnector.Type.STRING, DatabaseConnector.Type.INT,
                            DatabaseConnector.Type.INT, DatabaseConnector.Type.INT},
                    new Object[]{_ownerID, _fileName, _accessLevel, _remote, _creatorID});

            ps.executeUpdate();
            return true;
        } catch (SQLException sqle) {
            logger.log("Failed to add new File %s to User %d. Cause: %s %d", _fileName, _ownerID, sqle.getMessage(), sqle.getErrorCode());
            return false;
        } finally {
            syncLock.unlock();
        }
    }

    public boolean removeUserFile(int _ownerID, String _fileName) {
        String update = "delete from Files where ownerID = ? and fileName = ?";
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                new DatabaseConnector.Type[]{DatabaseConnector.Type.INT, DatabaseConnector.Type.STRING},
                new Object[]{_ownerID, _fileName, });

            ps.executeUpdate();
            return true;

        } catch (SQLException sqle) {
            logger.log("Failed to remove File %s from User %d. Cause: %s", _fileName, _ownerID, sqle.getMessage());
            return false;
        } finally {
            syncLock.unlock();
        }
    }

    public boolean fileExists(int _ownerID, String _fileName) {
        String query = "select fileName from Files where ownerID = ? and fileName = ?";
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                new DatabaseConnector.Type[]{DatabaseConnector.Type.INT, DatabaseConnector.Type.STRING},
                new Object[]{_ownerID, _fileName});

            return ps.executeQuery().next(); // true if file exists
        } catch (SQLException sqle) {
            logger.log("Failed to find File %s from User %d. Cause: %s", _fileName, _ownerID, sqle.getMessage());
            return false;
        } finally {
            syncLock.unlock();
        }
    }

    public ObservableList<UserFile> getUserFiles(int _userID) {
        String query = "select fileName, accessLevel, remote, creatorID, name from Files, Users where ownerID = ? and creatorID = id";
        ObservableList<UserFile> userFiles = FXCollections.observableArrayList();
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                new DatabaseConnector.Type[]{DatabaseConnector.Type.INT},
                new Object[]{_userID});

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String fileName = rs.getString("fileName");
                UserFile.AccessLevel accessLevel = UserFile.AccessLevel.values()[rs.getInt("accessLevel")];
                int remote = rs.getInt("remote");
                
                UserFile file = new UserFile(fileName, remote, accessLevel);
                if (rs.getInt("creatorID") != _userID)
                    file.setCreator(rs.getInt("creatorID"), rs.getString("name"));
                userFiles.add(file);
            }
        } catch (SQLException sqle) {
            logger.log("Failed to retrieve Files for user %d. Cause: %s", _userID, sqle.getMessage());
        }

        syncLock.unlock();
        return userFiles;
    }

    public ObservableList<UserFile> getSharedFiles(int _creatorID) {
        String query = "select ownerID, name, fileName, remote, accessLevel from Files, Users where creatorID = ? and creatorID != ownerID and ownerID = id";
        ObservableList<UserFile> userFiles = FXCollections.observableArrayList();
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new DatabaseConnector.Type[]{DatabaseConnector.Type.INT}, new Object[]{_creatorID});

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String fileName = rs.getString("fileName");
                UserFile.AccessLevel accessLevel = UserFile.AccessLevel.values()[rs.getInt("accessLevel")];
                int remote = rs.getInt("remote");
                
                UserFile file = new UserFile(fileName, remote, accessLevel);
                file.setOwner(rs.getInt("ownerID"), rs.getString("name"));
                userFiles.add(file);
            }
        } catch (SQLException sqle) {
            logger.log("Failed to retrieve Shared Files created by User %d. Cause: %s", _creatorID,
                    sqle.getMessage());
        }

        syncLock.unlock();
        return userFiles;
    }

    public void updateUserFilePermissions(int _accessLevel, String _fileName, int _userID) {
        String update = "update Files set accessLevel = ? where fileName = ? and ownerID = ?";
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                    new DatabaseConnector.Type[]{DatabaseConnector.Type.INT, DatabaseConnector.Type.STRING, DatabaseConnector.Type.INT},
                    new Object[]{_accessLevel, _fileName, _userID});

            ps.executeUpdate();
        } catch (SQLException sqle) {
            logger.log("Failed to execute File Permissions Update for User %d on File %s. Cause: %s",
                    _userID, _fileName, sqle.getMessage());
        }

        syncLock.unlock();
    }

    public int userHasFilePermissions(int _userID, String _fileName, int[] _accessLevel) {
        String query = "select accessLevel, creatorID from Files where fileName = ? and ownerID = ?";
        int permissionLevel;
        int creatorID;
        syncLock.lock();
        
        try {
            try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
                DatabaseConnector.prepareStatement(ps, query,
                        new DatabaseConnector.Type[]{DatabaseConnector.Type.STRING, DatabaseConnector.Type.INT},
                        new Object[]{_fileName, _userID});
                
                ResultSet rs = ps.executeQuery();
                if (!rs.next()) { // file not shared with user
                    UserInterfaceElements.raiseError("Error!", "The File Requested: " + _fileName +
                            " has not been shared with this user");
                    return -1;
                }
                
                creatorID = rs.getInt("creatorID");
                permissionLevel = rs.getInt("accessLevel");
                
            } catch (SQLException sqle) {
                logger.log("Failed to execute File Permissions Update for User %d on File %s. Cause: %s",
                        _userID, _fileName, sqle.getMessage());
                return -1;
            } 
            
            // check has permissions
            int result = -1;
            for (int level : _accessLevel) {
                if (level == permissionLevel) {
                    result = creatorID;
                    break;
                }
            }
            
            return result;
            
        } finally {
            syncLock.unlock();
        }
    }

    public int getUserFilePermissions(int _userID, String _fileName) {
        String query = "select accessLevel from Files where ownerID = ? and fileName = ?";
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new DatabaseConnector.Type[]{DatabaseConnector.Type.INT, DatabaseConnector.Type.STRING},
                    new Object[]{_userID, _fileName});

            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                UserInterfaceElements.raiseError("Error!", "The File Requested: " + _fileName +
                        " was not found in the database. Suggested Actions: try refreshing the database.");
                return -1;
            }

            // retrieve value for 'accessLevel'
            return rs.getInt("accessLevel");
        } catch (SQLException sqle) {
            logger.log("Error occured whilst attempting to determine if File exists Locally. Cause: %s",
                    sqle.getMessage());
            return -1;
        } finally {
            syncLock.unlock();
        }
    }

    public boolean checkFileRemote(int _userID, String _fileName, int[] _remoteValues) {
        // remote: 0 = local, 1 = remote, 2 = local/remote
        String query = "select remote from Files where ownerID = ? and fileName = ?";
        int remoteVal = -1;
        syncLock.lock();
        try {
            try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
                DatabaseConnector.prepareStatement(ps, query,
                        new DatabaseConnector.Type[]{DatabaseConnector.Type.INT, DatabaseConnector.Type.STRING},
                        new Object[]{_userID, _fileName});
                
                ResultSet rs = ps.executeQuery();
                if (!rs.next()) {
                    UserInterfaceElements.raiseError("Error!", "The File Requested: " + _fileName +
                            " was not found in the database. Suggested Actions: try refreshing the database.");
                    return false;
                }
                
                // retrieve value for 'remote'
                remoteVal = rs.getInt("remote");
           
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
            
        } catch (SQLException sqle) {
            logger.log("Error occured whilst attempting to determine if File exists Locally. Cause: %s", sqle.getMessage());
            return false;
        } finally {
            syncLock.unlock();
        }
      
    }

    public boolean updateFileRemote(int _userID, String _fileName, int _remote) {
        // remote: 0 = local, 1 = remote, 2 = local/remote
        String update = "update Files set remote = ? where ownerID = ? and fileName = ?";
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                    new DatabaseConnector.Type[]{DatabaseConnector.Type.INT, DatabaseConnector.Type.INT, DatabaseConnector.Type.STRING},
                    new Object[]{_remote, _userID, _fileName});

            ps.executeUpdate();
            return true;
        } catch (SQLException sqle) {
            logger.log("Failed to update remote value for User %d File %s. Cause: %s", _userID, _fileName,
                    sqle.getMessage());
            return false;
        } finally {
            syncLock.unlock();
        }
    }

    public boolean userOwnsFile(int _userID, String _fileName) {
        String query = "select creatorID from Files where fileName = ? and ownerID = ?";
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new DatabaseConnector.Type[]{DatabaseConnector.Type.STRING, DatabaseConnector.Type.INT},
                    new Object[]{_fileName, _userID});

            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                UserInterfaceElements.raiseError("Cannot Find File", "User does not have the file specified");
                return false;
            }

            return (rs.getInt("creatorID") == _userID);
        } catch (SQLException sqle) {
            logger.log("Error occured checking User %d 's ownership of file %s. Cause: %s", _userID, _fileName, sqle.getMessage());
            return false;
        } finally {
            syncLock.unlock();
        }
    }

    public ArrayList<UserFile> getAllFiles() {
        String query = "select ownerID, fileName, remote, creatorID from Files";
        ArrayList<UserFile> results = new ArrayList<>();
        syncLock.lock();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new DatabaseConnector.Type[]{}, new Object[]{});

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int ownerID = rs.getInt("ownerID");
                String fileName = rs.getString("fileName");
                int remote = rs.getInt("remote");
                int creatorID = rs.getInt("creatorID");

                UserFile userFile = new UserFile(fileName, remote, UserFile.AccessLevel.HIDDEN);
                userFile.setOwner(ownerID, "");
                userFile.setCreator(creatorID, "");
                results.add(userFile);
            }

        } catch (SQLException sqle) {
            logger.log("Failed to retrieve File Records. Cause: %s", sqle.getMessage());
        }
 
        syncLock.unlock();
        return results;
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
