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
        STRING, INT, BOOLEAN, LONG
    }

    public static void prepareStatement(PreparedStatement _ps, String _query, Type[] _types, Object[] _values) {
        if (_ps == null) {
            logger.log("Failed to prepare statement: %s. Cause: No Valid Statement", _query);
            return;
        }

        try {
            int i = 1;
            for (Type type : _types) {
                switch (type) {
                    case INT:
                        _ps.setInt(i, (Integer)_values[i-1]);
                        break;

                    case STRING:
                        _ps.setString(i, (String)_values[i-1]);
                        break;

                    case BOOLEAN:
                        _ps.setBoolean(i, (Boolean)_values[i-1]);
                        break;

                    case LONG:
                        _ps.setLong(i, (Long)_values[i-1]);
                        break;
                }
                i++;
            }
        } catch (SQLException sqle) {
            logger.log("Failed to prepare statement: %s. Cause: %s", _query, sqle.getMessage());
        }
    }
}