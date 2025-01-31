package io.github.cewilkie.dockerloadbalancer.universal;

import java.io.FileNotFoundException;
import java.sql.*;

public class DatabaseConnector {
    static Logger logger;
    static {
        try {
            logger = new Logger(".logFile.txt");
        } catch (FileNotFoundException e) {
            System.out.printf("Failed to create Logger for .logFile.txt %s", e.getMessage());
        }
    }

    public enum Type {
        STRING, INT, BOOLEAN
    }

    public static PreparedStatement prepareStatement(Connection _connection, String _query, Type[] _types, Object[] _values) {
        if (_connection == null) {
            logger.log("Failed to prepare statement: %s. Cause: No Valid Connection", _query);
            return null;
        }

        try {
            PreparedStatement preparedStatement = _connection.prepareStatement(_query);

            int i = 1;
            for (Type type : _types) {
                switch (type) {
                    case INT:
                        preparedStatement.setInt(i, (Integer)_values[i-1]);
                        break;

                    case STRING:
                        preparedStatement.setString(i, (String)_values[i-1]);
                        break;

                    case BOOLEAN:
                        preparedStatement.setBoolean(i, (Boolean)_values[i-1]);
                        break;
                }
                i++;
            }
            return preparedStatement;
        } catch (SQLException sqle) {
            logger.log("Failed to prepare statement: %s. Cause: %s", _query, sqle.getMessage());
            return null;
        }
    }
}