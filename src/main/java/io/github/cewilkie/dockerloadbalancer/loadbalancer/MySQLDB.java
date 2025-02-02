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
            Connection c = DriverManager.getConnection("jdbc:mysql://localhost/"+databaseName+"?useSSL=false", userName, password);
            if (c != null) {
                logger.log("Database Connection Successful");
            } else {
                logger.log("Failed to make Database connection");
            }
            return c;
        } catch (SQLException e) {
            logger.log("MySQL Connection Failed: " + e.getMessage());
            return null;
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

    public ResultSet retrieveFiles(int _userID) {
        String query = "select fileName, accessLevel from Files where ownerID = ?";

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT},
                    new Object[]{_userID});

            return ps.executeQuery();
        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve files for user %d. Cause: %s", _userID, sqle.getMessage());
            return null;
        }
    }


    public ResultSet retrieveFileChunks(int _userID, String _fileName) {
        String query = "select container, chunkIndex from FileChunks where ownerID = ? and fileName = ?";

        try (Connection c = openConnection(); PreparedStatement ps = c.prepareStatement(query)) {
            DatabaseConnector.prepareStatement(ps, query,
                    new Type[]{Type.INT, Type.STRING},
                    new Object[]{_userID, _fileName});

            return ps.executeQuery();
        } catch (SQLException | NullPointerException sqle) {
            logger.log("Failed to retrieve files for user %d. Cause: %s", _userID, sqle.getMessage());
            return null;
        }
    }

}
