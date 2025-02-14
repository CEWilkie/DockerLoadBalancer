package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import java.util.ArrayList;
import java.util.List;

public class Task {
    // Processing Info
    double processingTime; // measure in ms ranging from 30-90 seconds
    long creationTime;
    long startTime = 0L;
    long lastProcessingTime = 0L;

    // Actual Task instruction
    Instruction instruction;
    final String chunkName;
    public int chunkIndex;
    int fileServerID;

    // Locking File
    int nChunks = -1;
    long lockID;

    Task(Instruction _instruction, String _chunkName, int _chunkIndex, int _processingTime, long _lockID) {
        creationTime = System.currentTimeMillis();

        instruction = _instruction;
        chunkName = _chunkName;
        chunkIndex = _chunkIndex;
        processingTime = _processingTime * 1000; // seconds -> milliseconds

        lockID = _lockID;
    }

    boolean hasStarted() { return startTime != 0L; }
    public boolean StartTask() {

        // Attempt to lock File
        MySQLDB db = new MySQLDB(".logFile.txt");
        boolean success = db.attemptLockFile(instruction.userID, instruction.getFileName(), lockID);
        if (!success) return false;

        // Lock success, is remainingChunks set ?
        int chunks = db.remainingChunks(instruction.userID, instruction.getFileName());
        if (chunks < 0) {
          db.setRemainingChunks(instruction.userID, instruction.getFileName(), nChunks);
        }
        
        // Lock success, start task
        startTime = System.currentTimeMillis(); 
        lastProcessingTime = startTime;
        return true;
    }

    public void endTask() {
        // Are associated Tasks complete?
        MySQLDB db = new MySQLDB(".logFile.txt");
        int remainingChunks = db.remainingChunks(instruction.userID, instruction.getFileName());
        remainingChunks -= 1;
        if (remainingChunks <= 0) remainingChunks = -1;
        db.setRemainingChunks(instruction.userID, instruction.getFileName(), remainingChunks);
       
        if (remainingChunks > 0) return;

        // Unlock File as batch process complete
        db.unlockFile(instruction.userID, instruction.fileName + instruction.extension);
    }

    public boolean canStart() {
        return new MySQLDB(".logFile.txt").canLockFile(instruction.userID,
                instruction.getFileName(), lockID);
    }

    boolean TaskComplete() {
        return processingTime <= 0;
    }

    String getFullFileName() { return instruction.fileName + instruction.extension; }
    int secondsSinceCreation() { return (int)(System.currentTimeMillis() - creationTime); }
}