package fr.univ.iad.comm;

import fr.univ.iad.core.Position;
import java.io.Serializable;

/**
 * Action request submitted by an agent to the Environment referee.
 */
public class ActionPayload implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String agentName;
    private final String actionType; // MOVE, PICKUP, DROP, IDLE
    private final Position targetPosition;
    private final int turn;

    public ActionPayload(String agentName, String actionType, Position targetPosition, int turn) {
        this.agentName = agentName;
        this.actionType = actionType;
        this.targetPosition = targetPosition;
        this.turn = turn;
    }

    public String getAgentName() { return agentName; }
    public String getActionType() { return actionType; }
    public Position getTargetPosition() { return targetPosition; }
    public int getTurn() { return turn; }

    @Override
    public String toString() {
        return agentName + ":" + actionType + (targetPosition != null ? "->" + targetPosition : "") + "@turn" + turn;
    }
}
