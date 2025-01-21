package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import java.sql.Time;
import java.util.Random;

public class Task {
    long processingTime; // measure in ms ranging from 30-60 seconds
    long startTime = 0;
    FileServer server;
    public int userID;
    public String originalFileName;

    final LoadBalancer.UserFunctions instruction;
    final String fileName;

    Task(LoadBalancer.UserFunctions _instructionCode, int _userID, String _originalFileName, String _fileName,
         long _processingTime) {
        instruction = _instructionCode;
        userID = _userID;
        originalFileName = _originalFileName;
        fileName = _fileName;
        processingTime = _processingTime * 1000; // seconds -> milliseconds
    }

    void AssignFileServer(FileServer _fileServer) {
        // once task is started it cannot change fileServer until completion, where it is unassigned
        if (startTime != 0) return;

        if (server != null) {
            // Remove 1 incoming request from current assigned server
            server.updateRequests(-1, -processingTime);
        }

        // Give new assigned server with +1 request
        server = _fileServer;
        if (server != null){
            server.updateRequests(+1, processingTime);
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
}