package fr.univ.iad.agentic;

import fr.univ.iad.core.Position;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Request payload sent by CommandCenterAgent (or UI) to TacticalAdvisorAgent via FIPA-ACL REQUEST.
 */
public class TacticalAdviceRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    public static class VictimSummary implements Serializable {
        private static final long serialVersionUID = 1L;
        public final int id;
        public final Position position;
        public final String status;
        public final double urgency;
        public final boolean threatened;
        public final String assignedRescuer;

        public VictimSummary(int id, Position position, String status, double urgency, boolean threatened, String assignedRescuer) {
            this.id = id;
            this.position = position;
            this.status = status;
            this.urgency = urgency;
            this.threatened = threatened;
            this.assignedRescuer = assignedRescuer;
        }
    }

    private final int turn;
    private final int gridWidth;
    private final int gridHeight;
    private final int rescuedCount;
    private final int lostCount;
    private final int remainingVictims;
    private final String currentStrategy;
    private final List<VictimSummary> victims = new ArrayList<>();
    private final List<Position> firePositions = new ArrayList<>();
    private final Map<String, String> rescuerStates = new HashMap<>();

    public TacticalAdviceRequest(int turn, int gridWidth, int gridHeight,
                                 int rescuedCount, int lostCount, int remainingVictims,
                                 String currentStrategy,
                                 List<VictimSummary> victims,
                                 List<Position> firePositions,
                                 Map<String, String> rescuerStates) {
        this.turn = turn;
        this.gridWidth = gridWidth;
        this.gridHeight = gridHeight;
        this.rescuedCount = rescuedCount;
        this.lostCount = lostCount;
        this.remainingVictims = remainingVictims;
        this.currentStrategy = currentStrategy;
        if (victims != null) this.victims.addAll(victims);
        if (firePositions != null) this.firePositions.addAll(firePositions);
        if (rescuerStates != null) this.rescuerStates.putAll(rescuerStates);
    }

    public int getTurn() { return turn; }
    public int getGridWidth() { return gridWidth; }
    public int getGridHeight() { return gridHeight; }
    public int getRescuedCount() { return rescuedCount; }
    public int getLostCount() { return lostCount; }
    public int getRemainingVictims() { return remainingVictims; }
    public String getCurrentStrategy() { return currentStrategy; }
    public List<VictimSummary> getVictims() { return victims; }
    public List<Position> getFirePositions() { return firePositions; }
    public Map<String, String> getRescuerStates() { return rescuerStates; }

    /**
     * Factory method creating a TacticalAdviceRequest directly from an immutable SimulationSnapshot.
     */
    public static TacticalAdviceRequest fromSnapshot(fr.univ.iad.core.SimulationSnapshot snapshot) {
        if (snapshot == null) return null;

        List<VictimSummary> list = new ArrayList<>();
        if (snapshot.knownVictims != null && !snapshot.knownVictims.isEmpty()) {
            for (fr.univ.iad.core.SimulationSnapshot.KnownVictimSnapshot kv : snapshot.knownVictims) {
                list.add(new VictimSummary(kv.id, kv.position, kv.status, kv.urgency, kv.threatened, kv.assignedRescuer));
            }
        } else if (snapshot.victims != null) {
            for (fr.univ.iad.core.SimulationSnapshot.VictimSnapshot vs : snapshot.victims) {
                if (vs.discovered) {
                    String status = vs.rescued ? "RESCUED" : (vs.lost ? "LOST" : (vs.carried ? "CARRIED" : "UNASSIGNED"));
                    list.add(new VictimSummary(vs.id, vs.position, status, 50.0, vs.threatened, vs.carriedBy));
                }
            }
        }

        Map<String, String> rescuerMap = new HashMap<>();
        if (snapshot.agents != null) {
            for (fr.univ.iad.core.SimulationSnapshot.AgentSnapshot ag : snapshot.agents) {
                if (ag.name.startsWith("Rescuer")) {
                    String state = ag.disabledTurns > 0 ? "DISABLED" : (ag.carryingVictimId > 0 || !"EXPLORING".equalsIgnoreCase(ag.currentIntention) ? "BUSY" : "IDLE");
                    rescuerMap.put(ag.name, state);
                }
            }
        }

        int remaining = Math.max(0, snapshot.totalVictims - snapshot.victimsRescued - snapshot.victimsLost);
        String strat = snapshot.strategy != null ? snapshot.strategy.name() : "EXPLORE";

        return new TacticalAdviceRequest(
                snapshot.turn, snapshot.width, snapshot.height,
                snapshot.victimsRescued, snapshot.victimsLost, remaining,
                strat, list,
                new ArrayList<>(snapshot.activeFires),
                rescuerMap
        );
    }
}
