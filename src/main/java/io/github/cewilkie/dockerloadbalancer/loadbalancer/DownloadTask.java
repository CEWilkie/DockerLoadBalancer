package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import java.util.List;

public class DownloadTask extends Task {
    private List<DownloadTask> associatedDownloads;
    public String fileExtension;

    DownloadTask(LoadBalancer.UserFunctions _instructionCode, int _userID, String _originalFileName, String _chunkName,
                 long _processingTime) {
        super(_instructionCode, _userID, _originalFileName, _chunkName, _processingTime);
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
        for (DownloadTask task : associatedDownloads) {
            if (!task.TaskComplete()) return false;
        }

        return true;
    }

    public int getNumChunks() {
        return associatedDownloads.size() + 1;
    }
}
