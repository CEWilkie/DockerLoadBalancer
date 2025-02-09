package io.github.cewilkie.dockerloadbalancer.universal;

import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Logger {
    private String logFileName;

    public Logger(String _logFileName) throws FileNotFoundException {
        // Ensure LogFile exists
        try {
            File f = new File(_logFileName);
            if (!f.isFile()) {
                if (!f.createNewFile()) throw new FileNotFoundException();
            }
        } catch (IOException e) {
            throw new FileNotFoundException();
        }

        logFileName = _logFileName;
    }

    public Logger() {
        logFileName = "";
    }

    public void log(String _message) {
        log(new String[]{_message});
    }

    public void log(String[] _messages) {
        if (logFileName.isEmpty()) {
            logFileless(_messages);
            return;
        }

        // Opens file in append mode
        try (FileWriter fw = new FileWriter(logFileName, true)) {
            // Get timestamp for messages
            LocalDateTime now = LocalDateTime.now();
            String timestamp = now.format(DateTimeFormatter.ofPattern("YYYY-MM-dd  HH::mm:ss"));

            fw.write("\n| Log At " + timestamp + "  |\n");

            for (var message : _messages) {
                fw.write(message + "\n");
            }

        } catch (IOException e) {
            System.out.printf("Logger Failed to Log? %s\n", e.getMessage());
        }
    }

    public void log(String _message, Object... args) {
        _message = String.format(_message, args);
        log (new String[]{_message});
    }

    private void logFileless(String[] _messages) {
        // Get timestamp for messages
        LocalDateTime now = LocalDateTime.now();
        String timestamp = now.format(DateTimeFormatter.ofPattern("YYYY-MM-dd  HH::mm:ss"));

        System.out.println("\n| Log At " + timestamp + "  |");

        for (var message : _messages) {
            System.out.println(message);
        }
    }

    public String getLogFileName() { return logFileName; }
}
