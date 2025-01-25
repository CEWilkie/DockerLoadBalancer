/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package io.github.cewilkie.dockerloadbalancer.userportal;

import io.github.cewilkie.dockerloadbalancer.universal.DatabaseConnector;
import io.github.cewilkie.dockerloadbalancer.universal.Logger;

import java.io.FileNotFoundException;
import java.sql.PreparedStatement;

/**
 *
 * @author ntu-user
 */

public class User {
    private int userID = -1;
    private String username = "UNSET_NAME";
    private boolean isAdmin = false;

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
    }

    User(int _userID) {
        userID = _userID;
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
            int userID = db.validateUser(_user, _pass);
            if (userID != -1) {
                return new User(userID, _user, db.getUserAdminPriv(userID));
            }
            else return null;
        } catch (Exception e) {
            logger.log("Validation Error when user %s attempted login. %s", _user, e.getMessage());
            return null;
        }
    }
}
