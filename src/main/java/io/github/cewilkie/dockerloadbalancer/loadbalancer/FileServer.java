package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import java.net.Socket;
import java.net.ServerSocket;

public class FileServer {
    private int incomingRequests = 0;
    private long incomingTaskTime = 0;
    private boolean busy = false;

    public FileServer(int socket) {
        // Connects to fileContainer
    }

    // scp's files from loadbalancer into the fileContainers
    public void uploadFile() {

    }

    // scp's files from the fileContainer into the loadbalancer
    public void downloadFile() {

    }

    public void markBusy(boolean _busy) {
        busy = _busy;
    }

    public boolean isBusy() {
        return busy;
    }

    // +1 to add, -1 to remove
    public void updateRequests(int _val, long _taskMS) {
        incomingRequests += _val;
        incomingTaskTime += _taskMS;

        if (incomingRequests < 0) // for whatever possible reason
            incomingRequests = 0;
    }

    public int getIncomingRequests() {
        return incomingRequests;
    }

    public long getIncomingTaskTime() {
        return incomingTaskTime;
    }

}
