package fr.univ.iad.comm;

import fr.univ.iad.core.Position;
import java.io.Serializable;

/**
 * Task award confirmation sent to the winning bidder.
 */
public class TaskAward implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String taskId;
    private final int victimId;
    private final Position victimPosition;

    public TaskAward(String taskId, int victimId, Position victimPosition) {
        this.taskId = taskId;
        this.victimId = victimId;
        this.victimPosition = victimPosition;
    }

    public String getTaskId() { return taskId; }
    public int getVictimId() { return victimId; }
    public Position getVictimPosition() { return victimPosition; }

    @Override
    public String toString() {
        return "Award[" + taskId + "->Victim#" + victimId + "@" + victimPosition + "]";
    }
}
