package io.github.cewilkie.dockerloadbalancer.loadbalancer;

public class Task {
    // Processing Info
    long processingTime; // measure in ms ranging from 30-60 seconds
    long startTime = 0;

    // Actual Task instruction
    Instruction instruction;
    final String chunkName;
    public int chunkIndex;
    int fileServerID;

    Task(Instruction _instruction, String _chunkName, long _processingTime) {
        instruction = _instruction;
        chunkName = _chunkName;
        processingTime = _processingTime * 1000; // seconds -> milliseconds
    }

    boolean hasStarted() { return startTime == 0; }
    void StartTask() { startTime = System.currentTimeMillis(); }

    boolean TaskComplete() {
        return processingTime <= 0;
    }
    String getFullFileName() { return instruction.fileName + instruction.extension; }
}