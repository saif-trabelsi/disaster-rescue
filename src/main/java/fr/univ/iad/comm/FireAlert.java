package fr.univ.iad.comm;

import fr.univ.iad.core.Position;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Perception alert sent to CommandCenter when active fire cells are observed.
 * Aggregates newly perceived fire cells into a single message to deduplicate traffic.
 */
public class FireAlert implements Serializable {
    private static final long serialVersionUID = 1L;

    private final List<Position> firePositions;
    private final String reportingAgent;
    private final int turn;

    public FireAlert(Position position, String reportingAgent, int turn) {
        this.firePositions = new ArrayList<>();
        if (position != null) {
            this.firePositions.add(position);
        }
        this.reportingAgent = reportingAgent;
        this.turn = turn;
    }

    public FireAlert(List<Position> firePositions, String reportingAgent, int turn) {
        this.firePositions = firePositions != null ? new ArrayList<>(firePositions) : new ArrayList<>();
        this.reportingAgent = reportingAgent;
        this.turn = turn;
    }

    public List<Position> getFirePositions() {
        return Collections.unmodifiableList(firePositions);
    }

    public Position getPosition() {
        return firePositions.isEmpty() ? null : firePositions.get(0);
    }

    public String getReportingAgent() {
        return reportingAgent;
    }

    public int getTurn() {
        return turn;
    }

    @Override
    public String toString() {
        return "FireAlert(" + firePositions.size() + " cells: " + firePositions + ") from " + reportingAgent + "@turn" + turn;
    }
}
