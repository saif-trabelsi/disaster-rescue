package fr.univ.iad.comm;

import java.io.Serializable;

/**
 * Bid proposal submitted by a RescuerAgent in response to a RescueTaskCfp.
 */
public class BidProposal implements Serializable, Comparable<BidProposal> {
    private static final long serialVersionUID = 1L;

    private final String taskId;
    private final String rescuerName;
    private final double cost; // path length + danger risk penalty
    private final int estimatedTurns;
    private final boolean feasible;

    public BidProposal(String taskId, String rescuerName, double cost, int estimatedTurns, boolean feasible) {
        this.taskId = taskId;
        this.rescuerName = rescuerName;
        this.cost = cost;
        this.estimatedTurns = estimatedTurns;
        this.feasible = feasible;
    }

    public String getTaskId() { return taskId; }
    public String getRescuerName() { return rescuerName; }
    public double getCost() { return cost; }
    public int getEstimatedTurns() { return estimatedTurns; }
    public boolean isFeasible() { return feasible; }

    @Override
    public int compareTo(BidProposal o) {
        if (this.feasible != o.feasible) {
            return this.feasible ? -1 : 1;
        }
        return Double.compare(this.cost, o.cost);
    }

    @Override
    public String toString() {
        return "Bid[" + rescuerName + " for " + taskId + ": cost=" + String.format("%.1f", cost) + ", feasible=" + feasible + "]";
    }
}
