package io.github.cewilkie.dockerloadbalancer.loadbalancer;

public class Task {
    // Processing Info
    double processingTime; // measure in ms ranging from 30-90 seconds
    long startTime = 0L;
    long lastProcessingTime = 0L;

    // Actual Task instruction
    Instruction instruction;
    final String chunkName;
    public int chunkIndex;
    int fileServerID;

    Task(Instruction _instruction, String _chunkName, int _chunkIndex, int _processingTime) {
        instruction = _instruction;
        chunkName = _chunkName;
        processingTime = _processingTime * 1000; // seconds -> milliseconds
    }

    boolean hasStarted() { return startTime != 0L; }
    void StartTask() {
        // Attempt to lock File
//        MySQLDB db = new MySQLDB();




        startTime = System.currentTimeMillis(); 
        lastProcessingTime = startTime;
    }

    boolean TaskComplete() {
        return processingTime <= 0;
    }
    String getFullFileName() { return instruction.fileName + instruction.extension; }
}