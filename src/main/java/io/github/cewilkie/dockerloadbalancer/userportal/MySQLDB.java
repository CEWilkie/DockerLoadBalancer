package io.github.cewilkie.dockerloadbalancer.userportal;

import io.github.cewilkie.dockerloadbalancer.universal.Logger;

import java.io.FileNotFoundException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;


public class MySQLDB {
    static private String databaseName = "LoadBalancerDB";
    static private String userName = "admin";
    static private String password = "PU4JJ6Nn5Zss";

    private Connection connection = null;
    private PreparedStatement sql = null;
    private Logger logger;

    MySQLDB(String _logFileName) {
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
            connection = DriverManager.getConnection("jdbc:mysql://localhost:8080/phpmyadmin/"+databaseName, userName, password);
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



    public static void main(String[] args) {
        MySQLDB db = new MySQLDB("logFile.txt");

    }

}
