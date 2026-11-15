package fr.univ.iad.core;

import fr.univ.iad.agents.CommandCenterAgent.Strategy;
import fr.univ.iad.comm.SimulationEvent;

import java.awt.Color;
import java.io.Serializable;
import java.util.*;

/**
 * Immutable snapshot of the entire simulation state at a specific turn.
 * Decouples JADE execution threads from Swing rendering and enables timeline replay.
 */
public class SimulationSnapshot implements Serializable {
    private static final long serialVersionUID = 1L;

    public static class VictimSnapshot implements Serializable {
        public final int id;
        public final Position position;
        public final boolean discovered;
        public final boolean carried;
        public final String carriedBy;
        public final boolean rescued;
        public final boolean lost;
        public final boolean threatened;
        public final int turnDiscovered;
        public final int turnRescued;

        public VictimSnapshot(int id, Position position, boolean discovered, boolean carried,
                              String carriedBy, boolean rescued, boolean lost, boolean threatened,
                              int turnDiscovered, int turnRescued) {
            this.id = id;
            this.position = position;
            this.discovered = discovered;
            this.carried = carried;
            this.carriedBy = carriedBy;
            this.rescued = rescued;
            this.lost = lost;
            this.threatened = threatened;
            this.turnDiscovered = turnDiscovered;
            this.turnRescued = turnRescued;
        }
    }

    public static class AgentSnapshot implements Serializable {
        public final String name;
        public final String role;
        public final Position position;
        public final Position prevPosition;
        public final int disabledTurns;
        public final int carryingVictimId;
        public final String currentIntention;
        public final String policy;
        public final String activeRule;
        public final int planLength;
        public final int colorIndex;
        public final List<Position> plannedPath;

        public AgentSnapshot(String name, String role, Position position, Position prevPosition,
                             int disabledTurns, int carryingVictimId, String currentIntention,
                             String policy, String activeRule, int planLength, int colorIndex,
                             List<Position> plannedPath) {
            this.name = name;
            this.role = role;
            this.position = position;
            this.prevPosition = prevPosition;
            this.disabledTurns = disabledTurns;
            this.carryingVictimId = carryingVictimId;
            this.currentIntention = currentIntention;
            this.policy = policy;
            this.activeRule = activeRule;
            this.planLength = planLength;
            this.colorIndex = colorIndex;
            this.plannedPath = plannedPath != null ? Collections.unmodifiableList(new ArrayList<>(plannedPath)) : Collections.emptyList();
        }
    }

    public static class KnownVictimSnapshot implements Serializable {
        public final int id;
        public final Position position;
        public final String status;
        public final String assignedRescuer;
        public final double urgency;
        public final int distanceToFire;
        public final boolean threatened;

        public KnownVictimSnapshot(int id, Position position, String status, String assignedRescuer,
                                   double urgency, int distanceToFire, boolean threatened) {
            this.id = id;
            this.position = position;
            this.status = status;
            this.assignedRescuer = assignedRescuer;
            this.urgency = urgency;
            this.distanceToFire = distanceToFire;
            this.threatened = threatened;
        }
    }

    public static class AuctionRecord implements Serializable {
        public final String taskId;
        public final int victimId;
        public final Position position;
        public final double urgency;
        public final String winner;
        public final double winningBid;
        public final Map<String, Double> bids;
        public final int turn;

        public AuctionRecord(String taskId, int victimId, Position position, double urgency,
                             String winner, double winningBid, Map<String, Double> bids, int turn) {
            this.taskId = taskId;
            this.victimId = victimId;
            this.position = position;
            this.urgency = urgency;
            this.winner = winner;
            this.winningBid = winningBid;
            this.bids = bids != null ? Collections.unmodifiableMap(new LinkedHashMap<>(bids)) : Collections.emptyMap();
            this.turn = turn;
        }
    }

    public static class VisualPulse implements Serializable {
        public final Position from;
        public final Position to;
        public final String label;
        public final Color color;
        public final long timestamp;

        public VisualPulse(Position from, Position to, String label, Color color) {
            this.from = from;
            this.to = to;
            this.label = label;
            this.color = color;
            this.timestamp = System.currentTimeMillis();
        }
    }

    // Core snapshot fields
    public final int turn;
    public final int maxTurns;
    public final int score;
    public final int victimsRescued;
    public final int victimsLost;
    public final int totalVictims;
    public final double mapExploredPercentage;
    public final int width;
    public final int height;
    public final CellType[][] gridCopy;
    public final Set<Position> activeFires;
    public final Set<Position> ashes;
    public final Set<Position> warningHatchCells;
    public final Set<Position> commandExploredCells;
    public final List<VictimSnapshot> victims;
    public final List<AgentSnapshot> agents;
    public final Strategy strategy;
    public final String strategyReason;
    public final List<KnownVictimSnapshot> knownVictims;
    public final List<AuctionRecord> recentAuctions;
    public final List<SimulationEvent> turnEvents;
    public final List<VisualPulse> visualPulses;
    public final boolean gameOver;

    public SimulationSnapshot(int turn, int maxTurns, int score, int victimsRescued, int victimsLost, int totalVictims,
                              double mapExploredPercentage, int width, int height,
                              CellType[][] gridCopy, Set<Position> activeFires, Set<Position> ashes,
                              Set<Position> warningHatchCells, Set<Position> commandExploredCells,
                              List<VictimSnapshot> victims, List<AgentSnapshot> agents,
                              Strategy strategy, String strategyReason,
                              List<KnownVictimSnapshot> knownVictims, List<AuctionRecord> recentAuctions,
                              List<SimulationEvent> turnEvents, List<VisualPulse> visualPulses,
                              boolean gameOver) {
        this.turn = turn;
        this.maxTurns = maxTurns;
        this.score = score;
        this.victimsRescued = victimsRescued;
        this.victimsLost = victimsLost;
        this.totalVictims = totalVictims;
        this.mapExploredPercentage = mapExploredPercentage;
        this.width = width;
        this.height = height;
        this.gridCopy = gridCopy;
        this.activeFires = Collections.unmodifiableSet(new HashSet<>(activeFires));
        this.ashes = Collections.unmodifiableSet(new HashSet<>(ashes));
        this.warningHatchCells = Collections.unmodifiableSet(new HashSet<>(warningHatchCells));
        this.commandExploredCells = Collections.unmodifiableSet(new HashSet<>(commandExploredCells));
        this.victims = Collections.unmodifiableList(new ArrayList<>(victims));
        this.agents = Collections.unmodifiableList(new ArrayList<>(agents));
        this.strategy = strategy;
        this.strategyReason = strategyReason;
        this.knownVictims = Collections.unmodifiableList(new ArrayList<>(knownVictims));
        this.recentAuctions = Collections.unmodifiableList(new ArrayList<>(recentAuctions));
        this.turnEvents = Collections.unmodifiableList(new ArrayList<>(turnEvents));
        this.visualPulses = Collections.unmodifiableList(new ArrayList<>(visualPulses));
        this.gameOver = gameOver;
    }
}
