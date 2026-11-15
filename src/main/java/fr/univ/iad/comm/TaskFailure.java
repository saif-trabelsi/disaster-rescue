package fr.univ.iad.comm;

import java.io.Serializable;

/**
 * Sent when a rescuer cannot complete an awarded task (e.g. trapped by fire).
 */
public class TaskFailure implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String taskId;
    private final int victimId;
    private final String rescuerName;
    private final String reason;

    public TaskFailure(String taskId, int victimId, String rescuerName, String reason) {
        this.taskId = taskId;
        this.victimId = victimId;
        this.rescuerName = rescuerName;
        this.reason = reason;
    }

    public String getTaskId() { return taskId; }
    public int getVictimId() { return victimId; }
    public String getRescuerName() { return rescuerName; }
    public String getReason() { return reason; }

    @Override
    public String toString() {
        return "TaskFailure[" + taskId + " by " + rescuerName + ": " + reason + "]";
    }
}
