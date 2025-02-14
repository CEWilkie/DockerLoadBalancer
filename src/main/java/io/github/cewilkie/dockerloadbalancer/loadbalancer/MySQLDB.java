package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import io.github.cewilkie.dockerloadbalancer.universal.DatabaseConnector;
import io.github.cewilkie.dockerloadbalancer.universal.DatabaseConnector.Type;
import io.github.cewilkie.dockerloadbalancer.universal.Logger;
import javafx.util.Pair;

import java.io.FileNotFoundException;
import java.sql.*;
import java.util.ArrayList;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;


class LockingConnection implements AutoCloseable {
    public Connection connection;
    public static Lock lock = new ReentrantLock();

    LockingConnection(String _connectionURL, String _userName, String _password) throws SQLException {
        lock.lock();

        // DriverManager: The basic service for managing a set of JDBC drivers.
        DriverManager.setLoginTimeout(5);
        connection = DriverManager.getConnection(_connectionURL, _userName, _password);

        if (connection == null) {
            lock.unlock();
            throw new SQLException("Failed to make Database Connection");
        }
    }

    @Override
    public void close() throws SQLException {
        if (connection != null && !connection.isClosed()) connection.close();
        lock.unlock();
    }

    public PreparedStatement prepareStatement(String _sqlStatement) throws SQLException {
        return connection.prepareStatement(_sqlStatement);
    }
}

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

    private LockingConnection openConnection() {
        try {
            Class.forName("com.mysql.jdbc.Driver");
        } catch (ClassNotFoundException cnfe) {
            logger.log("Failed to register JDBC Driver");
        }

        try {
            return new LockingConnection("jdbc:mysql://databaseContainer1/"+databaseName+"?useSSL=false", userName, password);
        } catch (SQLException e) {
            logger.log("MySQL Connection Failed: " + e.getMessage());
            return null;
        }
    }
    
    public boolean addUser(int _id, String _name, boolean _admin) {
        String insert = "insert into Users values (?,?,?)";
        
        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(insert)) {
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
    
    public void updateUser(int _id, String _name, boolean _admin) {
        String update = "update Users set name = ? and admin = ? where id = ?";

        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                    new Type[]{Type.STRING, Type.BOOLEAN, Type.INT},
                    new Object[]{_name, _admin, _id});

            ps.executeUpdate();
        } catch (SQLException sqle) {
            logger.log("Failed to update User %d. Cause: %s", _id, sqle.getMessage());
        }
    }
    
    public void removeUser(int _id) {
        
    }
    
    public boolean userExists(int _id) {
        String query = "select name from Users where id = ?";
        
        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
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

    public ArrayList<Integer> getAllUserIDs() {
        String query = "select id from Users";
        ArrayList<Integer> results = new ArrayList<>();

        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query, new Type[]{}, new Object[]{});

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                results.add(rs.getInt("id"));
            }
        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve Users. Cause: %s",  sqle.getMessage());
        }

        return results;
    }

    public boolean uploadFile(int _userID, String _fileName) {
        String insert = "insert into Files (ownerID, fileName, locked, remote) values (?,?,0,0)";

        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(insert)) {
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

    public boolean confirmFileUpload(int _userID, String _fileName) {
        String update = "update Files set remote = 1 where ownerID = ? and fileName = ?";

        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ps.executeUpdate();
            return true;
        } catch (SQLException sqle) {
            logger.log("File %s Confirmation Failed. Cause: %s", _fileName, sqle.getMessage());
            return false;
        }
    }

    public boolean fileIsRemote(int _userID, String _fileName) {
        String query = "select remote from Files where ownerID = ? and fileName = ?";
        boolean result = false;

        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ResultSet rs = ps.executeQuery();
            if (rs.next()) result = rs.getBoolean("remote");

        } catch (SQLException sqle) {
            logger.log("File %s Confirmation Failed. Cause: %s", _fileName, sqle.getMessage());
        }

        return result;
    }
    
    public void fileRemoveRemote(int _userID, String _fileName) {
         String update = "update Files set remote = 0 where ownerID = ? and fileName = ?";

        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ps.executeUpdate();
     
        } catch (SQLException sqle) {
            logger.log("File %s Confirmation Failed. Cause: %s", _fileName, sqle.getMessage());

        }
    }

    public boolean ensureFileExists(int _userID, String _fileName) {
        String query = "select fileName from Files where ownerID = ? and fileName = ?";
        
        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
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
        String update = "insert into FileChunks values (?,?,?,?)";

        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                    new Type[]{Type.INT, Type.STRING, Type.INT, Type.INT},
                    new Object[]{_userID, _fileName, _serverID, _chunkIndex});

            ps.executeUpdate();
            logger.log("FileChunk %s Uploaded.", _fileName);
        } catch (SQLException sqle) {
            logger.log("File %s Upload Failed. Failed to Upload File Chunk. Cause: %s", _fileName, sqle.getMessage());
        }
    }

    public boolean attemptLockFile(int _userID, String _fileName, long _lock) {
        String query = "select locked from Files where ownerID = ? and fileName = ?";
        String update = "update Files set locked = ? where ownerID = ? and fileName = ?";

        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ResultSet rs = ps.executeQuery();
            if (!rs.next()) return false; // No such file

            if (_lock == rs.getLong("locked")) return true; // Already locked under same action
            else if (0L == rs.getLong("locked")) {
                // File is Lockable -> Lock file
                PreparedStatement psu = c.prepareStatement(update);
                DatabaseConnector.prepareStatement(psu, update,
                        new Type[]{Type.LONG, Type.INT, Type.STRING},
                        new Object[]{_lock, _userID, _fileName}
                        );

                psu.executeUpdate();
                psu.close();
                return true;
            }
            else return false; // Already locked by another process

        } catch (SQLException sqle) {
            logger.log("Failed to retrieve locked for File %s user %d. Cause: %s", _fileName,
                    _userID, sqle.getMessage());
            return false;
        }
    }

    public boolean canLockFile(int _userID, String _fileName, long _lock) {
        String query = "select locked from Files where ownerID = ? and fileName = ?";

        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ResultSet rs = ps.executeQuery();
            if (!rs.next()) return false;
            if (_lock == rs.getLong("locked")) return true; // Already locked under same action
            else return (0L == rs.getLong("locked")); // Not locked, and is lockable
        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve locked for File %s user %d. Cause: %s", _fileName,
                    _userID, sqle.getMessage());
            return false;
        }
    }

    public void unlockFile(int _userID, String _fileName) {
        String update = "update Files set locked = 0 where ownerID = ? and fileName = ?";

        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ps.executeUpdate();

        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve locked for File %s user %d. Cause: %s", _fileName,
                    _userID, sqle.getMessage());
        }
    }

    public ArrayList<Pair<Integer, Integer>> retrieveFileChunks(int _userID, String _fileName) {
        String query = "select container, chunkIndex from FileChunks where ownerID = ? and fileName = ?";

        ArrayList<Pair<Integer, Integer>> containerIndexPairs = new ArrayList<>();

        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int container = rs.getInt("container");
                int index = rs.getInt("chunkIndex");
                Pair<Integer, Integer> ci = new Pair<>(container, index);
                containerIndexPairs.add(ci);
            }

            return containerIndexPairs;

        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve files for user %d. Cause: %s", _userID, sqle.getMessage());
            return containerIndexPairs;
        }
    }


    public int remainingChunks(int _userID, String _fileName) {
        String query = "select remainingChunks from Files where ownerID = ? and fileName = ?";
        int result = -1;
        
        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            ResultSet rs = ps.executeQuery();
            if (rs.next()) result = rs.getInt("remainingChunks");

        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve files for user %d. Cause: %s", _userID, sqle.getMessage());
        }
        
        return result;
    }
    
    public void setRemainingChunks(int _userID, String _fileName, int _chunks) {
        String update = "update Files set remainingChunks = ? where ownerID = ? and fileName = ?";
        
        try (LockingConnection c = openConnection(); PreparedStatement ps = c.prepareStatement(update)) {
            DatabaseConnector.prepareStatement(ps, update,
                    new Type[]{Type.INT, Type.INT, Type.STRING},
                    new Object[]{_chunks, _userID, _fileName});

            ps.executeUpdate();

        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve files for user %d. Cause: %s", _userID, sqle.getMessage());
        }
        
    }
}
