package fr.univ.iad.comm;

import fr.univ.iad.core.Position;
import java.io.Serializable;

/**
 * Perception alert sent to CommandCenter when a victim is discovered or changes status.
 */
public class VictimAlert implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int victimId;
    private final Position position;
    private final String reportingAgent;
    private final int turn;
    private final boolean threatened;

    public VictimAlert(int victimId, Position position, String reportingAgent, int turn) {
        this(victimId, position, reportingAgent, turn, false);
    }

    public VictimAlert(int victimId, Position position, String reportingAgent, int turn, boolean threatened) {
        this.victimId = victimId;
        this.position = position;
        this.reportingAgent = reportingAgent;
        this.turn = turn;
        this.threatened = threatened;
    }

    public int getVictimId() { return victimId; }
    public Position getPosition() { return position; }
    public String getReportingAgent() { return reportingAgent; }
    public int getTurn() { return turn; }
    public boolean isThreatened() { return threatened; }

    @Override
    public String toString() {
        return "Victim #" + victimId + " at " + position + (threatened ? " [THREATENED]" : "") + " (by " + reportingAgent + ")";
    }
}
