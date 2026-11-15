package fr.univ.iad.comm;

import fr.univ.iad.core.Position;
import java.io.Serializable;

/**
 * Call For Proposals (CFP) for a victim rescue mission.
 */
public class RescueTaskCfp implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String taskId;
    private final int victimId;
    private final Position victimPosition;
    private final double urgency;

    public RescueTaskCfp(String taskId, int victimId, Position victimPosition, double urgency) {
        this.taskId = taskId;
        this.victimId = victimId;
        this.victimPosition = victimPosition;
        this.urgency = urgency;
    }

    public String getTaskId() { return taskId; }
    public int getVictimId() { return victimId; }
    public Position getVictimPosition() { return victimPosition; }
    public double getUrgency() { return urgency; }

    @Override
    public String toString() {
        return "CFP[" + taskId + ":Victim#" + victimId + "@" + victimPosition + ",urgency=" + String.format("%.2f", urgency) + "]";
    }
}
