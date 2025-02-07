package io.github.cewilkie.dockerloadbalancer.loadbalancer;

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

    // For the tasks of other chunks in a file
    private List<Task> associatedTasks;
    LoadBalancer.FileStatus lockStatus = LoadBalancer.FileStatus.STABLE;

    Task(Instruction _instruction, String _chunkName, int _chunkIndex, int _processingTime) {
        creationTime = System.currentTimeMillis();

        instruction = _instruction;
        chunkName = _chunkName;
        chunkIndex = _chunkIndex;
        processingTime = _processingTime * 1000; // seconds -> milliseconds

        // Status
        if (instruction.function == LoadBalancer.UserFunctions.UPLOAD_FILE)
            lockStatus = LoadBalancer.FileStatus.UPLOADING;
        else if (instruction.function == LoadBalancer.UserFunctions.DOWNLOAD_FILE)
            lockStatus = LoadBalancer.FileStatus.DOWNLOADING;
        else if (instruction.function == LoadBalancer.UserFunctions.REMOVE_FILE)
            lockStatus = LoadBalancer.FileStatus.REMOVING;
    }

    boolean hasStarted() { return startTime != 0L; }
    public boolean StartTask() {

        // Attempt to lock File
        MySQLDB db = new MySQLDB(".logFile.txt");
        boolean success = db.attemptLockFile(instruction.userID, instruction.getFileName(), lockStatus);
        if (!success) return false;

        // Lock success, start task
        startTime = System.currentTimeMillis(); 
        lastProcessingTime = startTime;
        return true;
    }

    public void endTask() {
        // Are associated Tasks complete?
        if (!associatedTasksComplete()) return;

        // Unlock File as batch process complete
        MySQLDB db = new MySQLDB(".logFile.txt");
        db.unlockFile(instruction.userID, instruction.fileName + instruction.extension);
    }

    public boolean canStart() {
        return new MySQLDB(".logFile.txt").canLockFile(instruction.userID, instruction.getFileName(), lockStatus);
    }

    public void assignAssociatedTasks(List<Task> _tasks) {
        // ensure task doesnt duplicate self by checking target indexes of Tasks
        associatedTasks = _tasks;
        for (Task t : associatedTasks) {
            if (t.chunkIndex == chunkIndex) {
                associatedTasks.remove(t);
                break;
            }
        }
    }

    public boolean associatedTasksComplete() {
        if (associatedTasks.isEmpty()) return true;

        for (Task t : associatedTasks) {
            if (!t.TaskComplete()) return false;
        }

        return true;
    }

    public int getNumChunks() {
        return associatedTasks.size() + 1;
    }

    boolean TaskComplete() {
        return processingTime <= 0;
    }

    String getFullFileName() { return instruction.fileName + instruction.extension; }
    int secondsSinceCreation() { return (int)(System.currentTimeMillis() - creationTime); }
}