package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import java.util.List;

public class DownloadTask extends Task {
    private List<DownloadTask> associatedDownloads;

    DownloadTask(Instruction _instruction, String _chunkName, int _chunkIndex, int _processingTime) {
        super(_instruction, _chunkName, _chunkIndex, _processingTime);
    }

    public void assignAssociatedTasks(List<DownloadTask> _tasks) {
        // ensure task doesnt duplicate self
        associatedDownloads = _tasks;
        for (DownloadTask task : associatedDownloads) {
            if (task.chunkIndex == chunkIndex) {
                associatedDownloads.remove(task);
                break;
            }
        }
    }

    public boolean allAssociatedDownloadsComplete() {
        if (associatedDownloads.isEmpty()) return true;
        
        for (DownloadTask task : associatedDownloads) {
            if (!task.TaskComplete()) return false;
        }

        return true;
    }

    public int getNumChunks() {
        return associatedDownloads.size() + 1;
    }
}
