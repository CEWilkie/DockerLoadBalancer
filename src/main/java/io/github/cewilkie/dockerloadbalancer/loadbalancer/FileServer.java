package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import java.util.Comparator;
import java.util.LinkedList;
import java.util.PriorityQueue;
import java.util.Queue;

public class FileServer {
    private final int containerID;
    private boolean busy = false;

    // Task Priority Ordering
    private boolean giveShortestPriority = false;

    // Tasks
    private final Queue<Task> processingQueue = new LinkedList<>();
    private Task currentTask = null;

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
            Task currTask = updateCurrentTask();
            if (!currTask.hasStarted()) {
                boolean started = currTask.StartTask();

                // Failed to start, File is occupied by another process
                if (!started) return null;
            }

            // Process task time by proportion, cast to int to avoid long*double issues
            long reduction = (System.currentTimeMillis() - currTask.lastProcessingTime);
            int intReduction = (int)reduction;
            
            currTask.processingTime -= (intReduction * _proportion);
            currTask.lastProcessingTime = System.currentTimeMillis();
            if (currTask.TaskComplete()) {
                currentTask = null;
                completedTask = processingQueue.poll();
                completedTask.endTask();
            }
            
            // Do any tasks remain in queue?
            busy = !processingQueue.isEmpty();
        }

        return completedTask;
    }

    public void setUseShortest(boolean _useShortestPrio) {
        giveShortestPriority = _useShortestPrio;
    }

    private Task updateCurrentTask() {
        if (currentTask != null && currentTask.canStart()) return currentTask;

        PriorityQueue<Task> sortedQueue = new PriorityQueue<>(new Comparator<Task>() {
            @Override
            public int compare(Task o1, Task o2) {
                if (o1.canStart() && !o2.canStart()) return -1;
                if (!o1.canStart() && o2.canStart()) return 1;
                // if both can/cannot start they are equiv

                if (o1.secondsSinceCreation() > 5*60) return o2.secondsSinceCreation() - o1.secondsSinceCreation();
                if (o2.secondsSinceCreation() > 5*60) return o1.secondsSinceCreation() - o2.secondsSinceCreation();
                // priority in time only considered after 5 mins

                // Has ShortestTaskFirst been enabled?
                if (giveShortestPriority) {
                    return o1.secondsSinceCreation() - o2.secondsSinceCreation();
                }

                return 0; // Default: tasks are equivalent priority
            }
        });

        synchronized (processingQueue) {
            sortedQueue.addAll(processingQueue);
        }

        currentTask = sortedQueue.peek();
        return currentTask;
    }

    public Task getCurrentTask() { return currentTask; }
    public int getContainerID() { return containerID; }

    // Health Checking
    public int getIncomingRequests() {
        synchronized (processingQueue) {
            return processingQueue.size();
        }
    }

    public double getIncomingTaskTime() {
        double totalTime = 0;
        synchronized (processingQueue) {
            for (Task t : processingQueue) {
                totalTime += t.processingTime;
            }

            return totalTime;
        }
    }
}
