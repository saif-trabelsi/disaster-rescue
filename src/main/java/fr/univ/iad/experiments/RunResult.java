package fr.univ.iad.experiments;

import java.io.Serializable;

/**
 * Encapsulates the quantitative performance metrics of a single simulation run.
 */
public class RunResult implements Serializable {
    private static final long serialVersionUID = 1L;

    public final String experimentName;
    public final String configurationName;
    public final long seed;
    public final int victimsRescued;
    public final int totalVictims;
    public final int victimsLost;
    public final int finalScore;
    public final int finalTurn;
    public final double averageRescueTime;
    public final double exploredMapPercentage;
    public final int rescuersDisabledCount;
    public final int messagesSent;

    public RunResult(String experimentName, String configurationName, long seed,
                     int victimsRescued, int totalVictims, int victimsLost,
                     int finalScore, int finalTurn, double averageRescueTime,
                     double exploredMapPercentage, int rescuersDisabledCount, int messagesSent) {
        this.experimentName = experimentName;
        this.configurationName = configurationName;
        this.seed = seed;
        this.victimsRescued = victimsRescued;
        this.totalVictims = totalVictims;
        this.victimsLost = victimsLost;
        this.finalScore = finalScore;
        this.finalTurn = finalTurn;
        this.averageRescueTime = averageRescueTime;
        this.exploredMapPercentage = exploredMapPercentage;
        this.rescuersDisabledCount = rescuersDisabledCount;
        this.messagesSent = messagesSent;
    }
}
