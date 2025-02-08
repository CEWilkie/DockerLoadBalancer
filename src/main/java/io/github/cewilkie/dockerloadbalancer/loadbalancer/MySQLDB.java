package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import io.github.cewilkie.dockerloadbalancer.universal.DatabaseConnector;
import io.github.cewilkie.dockerloadbalancer.universal.DatabaseConnector.Type;
import io.github.cewilkie.dockerloadbalancer.universal.Logger;
import javafx.util.Pair;

import java.io.FileNotFoundException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;


public class MySQLDB {
    // connection info
    static protected String databaseName = "LoadBalancerDB";
    static protected String userName = "admin";
    static protected String password = "PU4JJ6Nn5Zss";

    // Logging
    protected Logger logger;

    public MySQLDB(String _logFileName) {
        try {
            logger = new Logger(_logFileName);
        } catch (FileNotFoundException fnfe) {
            // Somehow failed to create using filename. Use console output for log instead.
            logger = new Logger();
        }
    }

    private Connection openConnection() {
        try {
            Class.forName("com.mysql.jdbc.Driver");
        } catch (ClassNotFoundException cnfe) {
            logger.log("Failed to register JDBC Driver");
        }

        try {
            // DriverManager: The basic service for managing a set of JDBC drivers.
            DriverManager.setLoginTimeout(5);
            Connection c = DriverManager.getConnection("jdbc:mysql://databaseContainer1/"+databaseName+"?useSSL=false", userName, password);
            if (c != null) {
                //
            } else {
                logger.log("Failed to make Database connection");
            }
            return c;
        } catch (SQLException e) {
            logger.log("MySQL Connection Failed: " + e.getMessage());
            return null;
        }
    }
    
    public boolean addUser(int _id, String _name, boolean _admin) {
        String insert = "insert into Users values (?,?,?)";
        
        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(insert)) {
            DatabaseConnector.prepareStatement(ps, insert,
                    new Type[]{Type.INT, Type.STRING, Type.BOOLEAN},
                    new Object[]{_id, _name, _admin});

            ps.executeUpdate();
            return true;
        } catch (SQLException sqle) {
            logger.log("Failed to add new User %s. Cause: %s", _name, sqle.getMessage());
            return false;
        }
    }
    
    public void updateUser(int _id, boolean _admin) {
        
    }
    
    public void removeUser(int _id) {
        
    }
    
    public boolean userExists(int _id) {
        String query = "select name from Users where id = ?";
        
        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT}, new Object[]{_id});

            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                return addUser(_id, "NAME_NOT_SET", false);
            }
            
            return true;
        } catch (SQLException sqle) {
            logger.log("Failed to find User %d. Cause: %s", _id, sqle.getMessage());
            return false;
        }
    }
            
    public boolean uploadFile(int _userID, String _fileName) {
        String insert = "insert into Files (ownerID, fileName, accessLevel, status) values (?,?,3,0)";

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(insert)) {
            DatabaseConnector.prepareStatement(ps, insert,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ps.executeUpdate();
            return true;
        } catch (SQLException sqle) {
            logger.log("File %s Upload Failed. Failed to retrieve File Record. Cause: %s", _fileName, sqle.getMessage());
            return false;
        }
    }
    
    public boolean ensureFileExists(int _userID, String _fileName) {
        String query = "select fileName from Files where ownerID = ? and fileName = ?";
        String insert = "insert into Files (ownerID, fileName, accessLevel, status) values (?,?,3,0)";
        
        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ResultSet file = ps.executeQuery();
            if (!file.next()) {
                // create File Record
                return uploadFile(_userID, _fileName);
            }

            return true;

        } catch (SQLException sqle) {
            logger.log("File %s Upload Failed. Failed to retrieve File Record. Cause: %s", _fileName, sqle.getMessage());
            return false;
        }
    }

    public void UploadFileChunk(int _userID, String _fileName, int _serverID, int _chunkIndex) {
        String query = "select fileName from Files where ownerID = ? and fileName = ?";

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ResultSet file = ps.executeQuery();
            if (!file.next()) {
                // if no fileName found, upload file info
                String update = "insert into Files (ownerID, fileName, accessLevel) values (?, ?, -1)";
                DatabaseConnector.prepareStatement(ps, update,
                        new Type[]{Type.INT, Type.STRING},
                        new Object[]{_userID, _fileName});
                ps.executeUpdate();
            }

            // Upload FileChunk record
            String update = "insert into FileChunks values (?,?,?,?)";
            DatabaseConnector.prepareStatement(ps, update,
                    new Type[]{Type.INT, Type.STRING, Type.INT, Type.INT},
                    new Object[]{_userID, _fileName, _serverID, _chunkIndex});
            ps.executeUpdate();

        } catch (SQLException sqle) {
            logger.log("File %s Upload Failed. Failed to retrieve File Record. Cause: %s", _fileName, sqle.getMessage());
            return;
        }
        logger.log("File %s Uploaded.", _fileName);
    }

    public boolean attemptLockFile(int _userID, String _fileName, LoadBalancer.FileStatus _status) {
        String query = "select status from Files where ownerID = ? and fileName = ?";
        String update = "update Files set status = ? where ownerID = ? and fileName = ?";

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ResultSet rs = ps.executeQuery();
            if (!rs.next()) return false; // No such file

            if (_status.ordinal() == rs.getInt("status")) return true; // Already locked under same action
            else if (LoadBalancer.FileStatus.STABLE.ordinal() == rs.getInt("status")) {
                // File is Lockable -> Lock file
                PreparedStatement psu = c.prepareStatement(update);
                DatabaseConnector.prepareStatement(psu, update,
                        new Type[]{Type.INT, Type.INT, Type.STRING},
                        new Object[]{_status.ordinal(), _userID, _fileName}
                        );

                psu.executeUpdate();
                psu.close();
                return true;
            }
            else return false; // Already locked by another process

        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve status for File %s user %d. Cause: %s", _fileName,
                    _userID, sqle.getMessage());
            return false;
        }
    }

    public boolean canLockFile(int _userID, String _fileName, LoadBalancer.FileStatus _status) {
        String query = "select status from Files where ownerID = ? and fileName = ?";

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ResultSet rs = ps.executeQuery();
            if (!rs.next()) return false;
            if (_status.ordinal() == rs.getInt("status")) return true; // Already locked under same action
            else return LoadBalancer.FileStatus.STABLE.ordinal() == rs.getInt("status"); // Not locked, and is lockable
        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve status for File %s user %d. Cause: %s", _fileName,
                    _userID, sqle.getMessage());
            return false;
        }
    }

    public void unlockFile(int _userID, String _fileName) {
        String update = "update Files set status = ? where ownerID = ? and fileName = ?";

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                    new Type[]{Type.INT, Type.INT, Type.STRING},
                    new Object[]{LoadBalancer.FileStatus.STABLE.ordinal(), _userID, _fileName});

            ps.executeUpdate();

        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve status for File %s user %d. Cause: %s", _fileName,
                    _userID, sqle.getMessage());
        }
    }

    public ArrayList<Pair<Integer, Integer>> retrieveFileChunks(int _userID, String _fileName) {
        String query = "select container, chunkIndex from FileChunks where ownerID = ? and fileName = ?";

        ArrayList<Pair<Integer, Integer>> containerIndexPairs = new ArrayList<>();

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int container = rs.getInt("container");
                int index = rs.getInt("chunkIndex");
                Pair<Integer, Integer> ci = new Pair<>(container, index);
            }

            return containerIndexPairs;

        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve files for user %d. Cause: %s", _userID, sqle.getMessage());
            return containerIndexPairs;
        }
    }




}
