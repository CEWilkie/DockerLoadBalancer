package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import io.github.cewilkie.dockerloadbalancer.universal.DatabaseConnector;
import io.github.cewilkie.dockerloadbalancer.universal.DatabaseConnector.Type;
import io.github.cewilkie.dockerloadbalancer.universal.Logger;

import java.io.FileNotFoundException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;


public class MySQLDB {
    // connection info
    static protected String databaseName = "LoadBalancerDB";
    static protected String userName = "admin";
    static protected String password = "PU4JJ6Nn5Zss";

    protected Connection connection = null;
    protected PreparedStatement sql = null;
    protected Logger logger;

    public MySQLDB(String _logFileName) {
        try {
            logger = new Logger(_logFileName);
        } catch (FileNotFoundException fnfe) {
            // Somehow failed to create using filename. Use console output for log instead.
            logger = new Logger();
        }

        // Now Connect to DB
        Connect();
    }

    private void Connect() {
        try {
            Class.forName("com.mysql.jdbc.Driver");
        } catch (ClassNotFoundException cnfe) {
            logger.log("Failed to register JDBC Driver");
        }

        try {
            // DriverManager: The basic service for managing a set of JDBC drivers.
            // connection = DriverManager.getConnection("jdbc:mysql://databaseContainer1/"+dataBaseName+"?useSSL=false", userName, password);
            DriverManager.setLoginTimeout(5);
            connection = DriverManager.getConnection("jdbc:mysql://localhost:4847/"+databaseName+"?useSSL=false", userName, password);
            if (connection != null) {
                logger.log("Database Connection Successful");
            } else {
                logger.log("Failed to make Database connection");
            }
        } catch (SQLException e) {
            logger.log("MySQL Connection Failed: " + e.getMessage());
            e.printStackTrace();
        }
    }



    public boolean UploadFileChunk(int _userID, String _fileName, int _serverID, int _chunkIndex) {
        // Ensure that a record of the File exists
        String query = "select fileName from Files where ownerID = ? and fileName = ?";
        PreparedStatement ps = DatabaseConnector.prepareStatement(connection, query,
                new Type[]{Type.INT, Type.STRING}, new Object[]{_userID, _fileName});
        ResultSet file;

        try {
            file = ps.executeQuery();
        } catch (SQLException | NullPointerException sqle) {
            logger.log("File %s Upload Failed. Failed to retrieve File Record. Cause: %s", _fileName, sqle.getMessage());
            return false;
        }

        // if no fileName found, upload file info
        try {
            if (!file.next()) {
                String update = "insert into Files (ownerID, fileName, accessLevel) values (?, ?, -1)";
                ps = DatabaseConnector.prepareStatement(connection, update,
                        new Type[]{Type.INT, Type.STRING}, new Object[]{_userID, _fileName});
                ps.executeUpdate();
            }
        } catch (SQLException | NullPointerException sqle) {
            logger.log("File %s Upload Failed. Failed to Upload File Record. Cause: %s", _fileName, sqle.getMessage());
            return false;
        }

        // Upload FileChunk record
        String update = "insert into FileChunks values (?,?,?,?)";
        ps = DatabaseConnector.prepareStatement(connection, update,
                new Type[]{Type.INT, Type.STRING, Type.INT, Type.INT},
                new Object[]{_userID, _fileName, _serverID, _chunkIndex});
        try {
            ps.executeUpdate();
        } catch (SQLException | NullPointerException sqle) {
            logger.log("File %s Upload Failed. Failed to Upload File Chunk. Cause: %s", _fileName, sqle.getMessage());
            return false;
        }

        logger.log("File %s Uploaded.", _fileName);
        return true;
    }

    public ResultSet retrieveFiles(int _userID) {
        String query = "select fileName, accessLevel from Files where ownerID = ?";
        PreparedStatement ps = DatabaseConnector.prepareStatement(connection, query, new Type[]{Type.INT},
                new Object[]{_userID});
        ResultSet files;
        try {
            files = ps.executeQuery();
            return files;
        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve files for user %d. Cause: %s", _userID, sqle.getMessage());
            return null;
        }
    }


    public ResultSet retrieveFileChunks(int _userID, String _fileName) {
        // Determine where chunks of file are stored
        String query = "select container, chunkIndex from FileChunks where ownerID = ? and fileName = ?";
        PreparedStatement ps = DatabaseConnector.prepareStatement(connection, query, new Type[]{Type.INT, Type.STRING},
                new Object[]{_userID, _fileName});

        ResultSet fileChunks;
        try {
            fileChunks = ps.executeQuery();
            return fileChunks;
        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve files for user %d. Cause: %s", _userID, sqle.getMessage());
            return null;
        }
    }

}
