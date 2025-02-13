package io.github.cewilkie.dockerloadbalancer.userportal;

import jdk.jshell.execution.Util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;

public class FileContainerInfo {
    private final int id;
    private final int tasks;
    private final int taskTime;
    private double relativeTaskLoad = 00.0;
    static private final int taskTimeThreshHold = 1000;

    FileContainerInfo(int _id, int _tasks, int _taskTime) {
        id = _id;
        tasks = _tasks;
        taskTime = _taskTime;
    }

    public void calculateRelativeLoad(ArrayList<FileContainerInfo> _fileContainers) {
        int totalTaskTime = taskTime;

        for (FileContainerInfo fc : _fileContainers) {
            // Ensure no containerID == this id
            if (fc.id != id) totalTaskTime += fc.taskTime;
        }

        // Calculate and format % relative task load to 2dp
        System.out.printf("%d %d\n", taskTime, totalTaskTime);
        if (totalTaskTime != 0) {
            BigDecimal bd = BigDecimal.valueOf(((double) taskTime / totalTaskTime) * 100);
            relativeTaskLoad = bd.setScale(2, RoundingMode.HALF_UP).doubleValue();
        }
        else {
            relativeTaskLoad = 00.0;
        }
        
    }

    public int getContainerID() { return id; }
    public int getTotalTasks() { return tasks; }
    public int getTotalTaskTime() { return taskTime; }
    public double getTaskLoad() { return relativeTaskLoad; }
    public String getHealthStatus() {
        String status = "Container is running: ";
        if (taskTime < taskTimeThreshHold * 0.5)
            status += "Healthy";
        else if (taskTime < taskTimeThreshHold * 0.75)
            status += "OK";
        else if (taskTime < taskTimeThreshHold)
            status += "Slow";
        else if (taskTime < taskTimeThreshHold * 1.25)
            status += "Poor";
        else
            status += "Very Poor";

        return String.format("%s. ( Task Time Threshold %d For Poor)", status, taskTimeThreshHold);
    }
}
