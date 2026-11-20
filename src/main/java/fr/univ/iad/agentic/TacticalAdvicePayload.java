package fr.univ.iad.agentic;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Structured advice payload returned by TacticalAdvisorAgent via FIPA-ACL INFORM.
 * Encapsulates the agentic Chain-of-Thought, tools executed, strategy, and natural language briefing.
 */
public class TacticalAdvicePayload implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int turn;
    private final String provider;
    private final String modelName;
    private final String chainOfThought;
    private final List<String> toolsInvoked = new ArrayList<>();
    private final String recommendedStrategy; // EXPLORE, RESCUE, EMERGENCY
    private final String naturalLanguageBriefing;
    private final long latencyMs;

    public TacticalAdvicePayload(int turn, String provider, String modelName,
                                 String chainOfThought, List<String> toolsInvoked,
                                 String recommendedStrategy, String naturalLanguageBriefing,
                                 long latencyMs) {
        this.turn = turn;
        this.provider = provider;
        this.modelName = modelName;
        this.chainOfThought = chainOfThought;
        if (toolsInvoked != null) this.toolsInvoked.addAll(toolsInvoked);
        this.recommendedStrategy = recommendedStrategy;
        this.naturalLanguageBriefing = naturalLanguageBriefing;
        this.latencyMs = latencyMs;
    }

    public int getTurn() { return turn; }
    public String getProvider() { return provider; }
    public String getModelName() { return modelName; }
    public String getChainOfThought() { return chainOfThought; }
    public List<String> getToolsInvoked() { return toolsInvoked; }
    public String getRecommendedStrategy() { return recommendedStrategy; }
    public String getNaturalLanguageBriefing() { return naturalLanguageBriefing; }
    public long getLatencyMs() { return latencyMs; }

    @Override
    public String toString() {
        return "[TacticalAdvice T=" + turn + "][" + provider + " - " + recommendedStrategy + "] " + naturalLanguageBriefing;
    }
}
