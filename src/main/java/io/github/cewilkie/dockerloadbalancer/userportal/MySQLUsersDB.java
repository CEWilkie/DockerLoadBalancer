package io.github.cewilkie.dockerloadbalancer.userportal;

import io.github.cewilkie.dockerloadbalancer.loadbalancer.MySQLDB;

import java.sql.ResultSet;
import java.sql.SQLException;

public class MySQLUsersDB extends MySQLDB {

    public MySQLUsersDB(String _logFileName) {
        super(_logFileName);
    }

    public void addUser(String _userName, String _password, boolean _adminPerms) {
        // name password admin
        String insert = "insert into Users (name, password, admin) values (?,?,?)";

        try {
            sql = connection.prepareStatement(insert);
            sql.setString(1, _userName);
            sql.setString(2, _password);
            sql.setBoolean(3, _adminPerms);

            sql.executeUpdate();
            logger.log("Successfully registered new user.");
        } catch(SQLException sqle) {
            logger.log("Error registering new user: " + sqle.getMessage());
        }
    }

    /*
    Push local changes on sqlite database into MySQL database
     */

    public boolean updateValue(int _id, String _column, String _value, StringBuilder _issueTxt) {
        String update = "update Users set " + _column + " = ? where id = ?";

        try {
            sql = connection.prepareStatement(update);
            sql.setString(1, _value);
            sql.setInt(2, _id);
            sql.executeUpdate();

            String logStr = "Updated userID %d : set %s to %s.";
            logStr = String.format(logStr, _id, _column, _value);
            logger.log(logStr);
            return true;
        } catch (SQLException sqle) {
            String logStr = "Failed Update for userID %d : failed to set %s to %s. Error: %s";
            logStr = String.format(logStr, _id, _column, _value, sqle.getMessage());
            logger.log(logStr);

            if (_issueTxt != null) _issueTxt.append(sqle.getMessage());
            return false;
        }
    }

    public boolean updateUserName(int _id, String _userName, StringBuilder _issueTxt) {
        return updateValue(_id, "name", _userName, _issueTxt);
    }

    public boolean updateUserPassword(int _id, String _password, StringBuilder _issueTxt) {
        return updateValue(_id, "password", _password, _issueTxt);
    }





    public boolean attemptLogin(String _userName, String _password) {
        String query = "select id from Users where name = ? and password = ?";
        ResultSet users = null;

        try {
            sql = connection.prepareStatement(query);
            sql.setString(1, _userName);
            sql.setString(2, _password);

            users = sql.executeQuery();
            logger.log("Login Attempt made for user " + _userName);
        } catch(SQLException sqle) {
            logger.log("Error Attempting Login for user " + _userName + ": " + sqle.getMessage());
        }

        // Login credentials failed
        try {
            if (users == null) return false;
            else if (!users.first()) {
                logger.log("Login attempt for user " + _userName + " failed. ");
                return false;
            }
        } catch (SQLException sqle) {
            logger.log("Error Attempting Login for user " + _userName + ": " + sqle.getMessage());
            return false;
        }

        // Login credentials passed
        return true;
    }


//    public static void main(String[] args) {
//        MySQLUsersDB db = new MySQLUsersDB("logFile.txt");
//        DB dbSecond = new DB();
//        try{
//            StringBuilder issueTxt = new StringBuilder();
//            db.updateUserName(1, "testUser1", null);
//
//            db.addUser("testUser", dbSecond.generateSecurePassword("password1"), false);
//        } catch (Exception e) {
//
//        }
//    }

}
