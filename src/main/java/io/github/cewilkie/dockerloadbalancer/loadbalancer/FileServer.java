package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import java.net.Socket;
import java.net.ServerSocket;
import java.util.LinkedList;
import java.util.Queue;

public class FileServer {
    private int containerID;
    private boolean busy = false;
    private final Queue<Task> processingQueue = new LinkedList<>();
    
    public FileServer(int _containerID) {
        containerID = _containerID;
    }

    // Is the fileServer currently processing any tasks
    public boolean isBusy() { return busy; }

    public void assignTask(Task _task) {
        synchronized (processingQueue) {
            _task.fileServerID = containerID;
            processingQueue.add(_task);
            busy = true;
        }
    }

    public Task processTask(float _proportion) {
        // will return the completed task or null for ongoing task

        synchronized (processingQueue) {
            if (processingQueue.isEmpty()) return null;

            // Ensure task is started
            Task currTask = getCurrentTask();
            if (!currTask.hasStarted()) {
                currTask.StartTask();
            }

            // Process task time by proportion
            currTask.processingTime -= (long) ((System.currentTimeMillis() - currTask.startTime) * _proportion);
            if (currTask.TaskComplete()) {
                return processingQueue.poll();
            }

            // Do any tasks remain in queue?
            busy = !processingQueue.isEmpty();
        }

        return null;
    }

    public Task getCurrentTask() {
        synchronized (processingQueue) {
            return processingQueue.peek();
        }
    }
    public int getContainerID() { return containerID; }

    // Health Checking
    public int getIncomingRequests() {
        synchronized (processingQueue) {
            return processingQueue.size();
        }
    }
    public long getIncomingTaskTime() {
        long totalTime = 0;
        for (Task t : processingQueue) {
            totalTime += t.processingTime;
        }

        return totalTime;
    }

}
