package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import java.util.LinkedList;
import java.util.Queue;

public class FileServer {
    private final int containerID;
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

    public Task processTask(double _proportion) {
        // will return the completed task or null for ongoing task
        Task completedTask = null;

        synchronized (processingQueue) {
            if (processingQueue.isEmpty()) return null;

            // Ensure task is started
            Task currTask = getCurrentTask();
            if (!currTask.hasStarted()) {
                currTask.StartTask();
            }

            // Process task time by proportion, cast to int to avoid long*double issues
            long reduction = (System.currentTimeMillis() - currTask.lastProcessingTime);
            int intReduction = (int)reduction;
            
            currTask.processingTime -= (intReduction * _proportion);
            currTask.lastProcessingTime = System.currentTimeMillis();
            if (currTask.TaskComplete()) {
                completedTask = processingQueue.poll();
            }
            
            // Do any tasks remain in queue?
            busy = !processingQueue.isEmpty();
        }

        return completedTask;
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
    public double getIncomingTaskTime() {
        double totalTime = 0;
        for (Task t : processingQueue) {
            totalTime += t.processingTime;
        }

        return totalTime;
    }
}
