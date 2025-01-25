package io.github.cewilkie.dockerloadbalancer.loadbalancer;

public class Task {
    // FileServer
    long processingTime; // measure in ms ranging from 30-60 seconds
    long originalTime;
    long startTime = 0;
    FileServer server;

    // Actual Task instruction
    Instruction instruction;
    final String chunkName;
    public int chunkIndex;

    Task(Instruction _instruction, String _chunkName, long _processingTime) {
        instruction = _instruction;
        chunkName = _chunkName;
        processingTime = _processingTime * 1000; // seconds -> milliseconds
        originalTime = processingTime;
    }

    void AssignFileServer(FileServer _fileServer) {
        // once task is started it cannot change fileServer until completion, where it is unassigned
        if (startTime != 0) return;

        if (server != null) {
            // Remove 1 incoming request from current assigned server
            server.updateRequests(-1, -originalTime);
        }

        // Give new assigned server with +1 request
        server = _fileServer;
        if (server != null){
            server.updateRequests(+1, originalTime);
        }
    }

    void StartTask() {
        startTime = System.currentTimeMillis();
        server.markBusy(true);
    }

    void ProcessTask(float _proportion) {
        processingTime -= (long) ((System.currentTimeMillis() - startTime) * _proportion);

        if (TaskComplete()) {
            server.markBusy(false);
            AssignFileServer(null);
        }
    }

    boolean TaskComplete() {
        return processingTime <= 0;
    }
    String getFullFileName() { return instruction.fileName + instruction.extension; }
}