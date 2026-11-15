package fr.univ.iad.agents;

import fr.univ.iad.comm.*;
import fr.univ.iad.core.Cell;
import fr.univ.iad.core.CellType;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.Victim;
import fr.univ.iad.core.World.PerceptionData;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;

import java.io.IOException;
import java.util.*;

/**
 * Reactive Drone Agent based on a subsumption-style condition-action rule table.
 *
 * Subsumption Hierarchy:
 * Priority 1: Avoid Fire (suppress moves into fire; flee fire proximity)
 * Priority 2: Avoid Obstacles (suppress moves into WALL or outside grid bounds)
 * Priority 3: Explore (steer toward least congested / unexplored visible perimeter)
 * Priority 4: Random Wander (fallback among safe neighbours)
 *
 * Reactive communication:
 * Newly perceived fire cells are aggregated into a single FireAlert message.
 * Victim alerts are deduplicated and emitted on discovery or status change.
 */
public class DroneAgent extends Agent {
    private static final long serialVersionUID = 1L;

    private boolean communicationEnabled = true;
    private AID commandCenterAID = null;
    private final Random random = new Random();
    private final Map<Integer, Boolean> reportedVictims = new HashMap<>(); // victimId -> threatened
    private final Set<Position> reportedFires = new HashSet<>();
    private Position previousPosition = null;
    private int gridWidth = 20;
    private int gridHeight = 20;

    @Override
    protected void setup() {
        Object[] args = getArguments();
        if (args != null && args.length > 0 && args[0] instanceof Boolean) {
            this.communicationEnabled = (Boolean) args[0];
        }
        if (args != null && args.length > 1 && args[1] instanceof Integer) {
            this.gridWidth = (Integer) args[1];
        }
        if (args != null && args.length > 2 && args[2] instanceof Integer) {
            this.gridHeight = (Integer) args[2];
        }

        // Register in DF as "drone"
        DFHelper.registerService(this, MessageTypes.SERVICE_DRONE, getLocalName());

        // Message handling behaviour for turn sync and perception
        addBehaviour(new TurnSyncBehaviour());
    }

    @Override
    protected void takeDown() {
        DFHelper.deregister(this);
    }

    private class TurnSyncBehaviour extends CyclicBehaviour {
        @Override
        public void action() {
            // Wait for INFORM from EnvironmentAgent with perception
            MessageTemplate mt = MessageTemplate.and(
                    MessageTemplate.MatchPerformative(ACLMessage.INFORM),
                    MessageTemplate.MatchOntology(MessageTypes.ONTOLOGY_SYNC)
            );
            ACLMessage msg = receive(mt);
            if (msg != null) {
                try {
                    PerceptionData perception = (PerceptionData) msg.getContentObject();
                    if (perception != null) {
                        // Discover command center AID if needed
                        discoverCommandCenter();

                        // 1. Reactive reflex: report perception to Command Center (aggregated & deduplicated)
                        if (communicationEnabled) {
                            reportPerception(perception);
                        }

                        // 2. Reactive action selection via Subsumption Rule Table
                        Position nextPos = selectReactiveMove(perception);

                        // 3. Send REQUEST action back to Environment
                        ACLMessage reply = msg.createReply();
                        reply.setPerformative(ACLMessage.REQUEST);
                        reply.setOntology(MessageTypes.ONTOLOGY_SYNC);
                        ActionPayload actionPayload = new ActionPayload(getLocalName(), MessageTypes.ACTION_MOVE, nextPos, perception.turn);
                        reply.setContentObject(actionPayload);
                        send(reply);
                    }
                } catch (Exception e) {
                    System.err.println("[" + getLocalName() + "] Error processing perception: " + e.getMessage());
                }
            } else {
                block();
            }
        }
    }

    private void discoverCommandCenter() {
        if (commandCenterAID == null) {
            List<AID> commanders = DFHelper.searchService(this, MessageTypes.SERVICE_COMMAND);
            if (!commanders.isEmpty()) {
                commandCenterAID = commanders.get(0);
            }
        }
    }

    private void reportPerception(PerceptionData perception) {
        if (commandCenterAID == null) return;

        // 1. Report newly perceived victims (or if threatened status changed)
        for (Victim v : perception.visibleVictims) {
            boolean shouldReport = !reportedVictims.containsKey(v.getId()) ||
                    reportedVictims.get(v.getId()) != v.isThreatened();

            if (shouldReport) {
                reportedVictims.put(v.getId(), v.isThreatened());
                ACLMessage report = new ACLMessage(ACLMessage.INFORM);
                report.addReceiver(commandCenterAID);
                report.setOntology(MessageTypes.ONTOLOGY_REPORT);
                report.setConversationId("victim-report-" + v.getId() + "-" + perception.turn);
                try {
                    report.setContentObject(new VictimAlert(v.getId(), v.getPosition(), getLocalName(), perception.turn, v.isThreatened()));
                    send(report);

                    SimulationEventManager.getInstance().publish(new SimulationEvent(
                            SimulationEvent.EventType.MESSAGE_EXCHANGED, perception.turn,
                            getLocalName(), commandCenterAID.getLocalName(),
                            "INFORM VictimAlert #" + v.getId() + (v.isThreatened() ? " [THREATENED]" : "") + " at " + v.getPosition(), null
                    ));
                } catch (IOException e) {
                    // Ignore
                }
            }
        }

        // 2. Aggregate newly perceived fire cells into ONE message
        List<Position> newFires = new ArrayList<>();
        for (Position f : perception.visibleFires) {
            if (!reportedFires.contains(f)) {
                reportedFires.add(f);
                newFires.add(f);
            }
        }

        if (!newFires.isEmpty()) {
            ACLMessage report = new ACLMessage(ACLMessage.INFORM);
            report.addReceiver(commandCenterAID);
            report.setOntology(MessageTypes.ONTOLOGY_REPORT);
            report.setConversationId("fire-report-turn-" + perception.turn);
            try {
                report.setContentObject(new FireAlert(newFires, getLocalName(), perception.turn));
                send(report);

                SimulationEventManager.getInstance().publish(new SimulationEvent(
                        SimulationEvent.EventType.MESSAGE_EXCHANGED, perception.turn,
                        getLocalName(), commandCenterAID.getLocalName(),
                        "INFORM FireAlert (" + newFires.size() + " new fire cells): " + newFires, null
                ));
            } catch (IOException e) {
                // Ignore
            }
        }
    }

    /**
     * Subsumption Rule Table:
     * Condition 1: Neighbour is FIRE -> Inhibit move to that neighbour.
     * Condition 2: Neighbour is WALL or out of bounds -> Inhibit.
     * Condition 3: Safe neighbours exist -> Score each by distance to perceived fires (maximize) and distance to visible boundaries (steer into open space).
     * Condition 4: Fallback -> Stay in place if no safe move, or random safe move.
     */
    private Position selectReactiveMove(PerceptionData perception) {
        Position current = perception.position;

        // Build local perception map
        Map<Position, CellType> localMap = new HashMap<>();
        for (Cell c : perception.visibleCells) {
            localMap.put(c.getPosition(), c.getType());
        }

        // Candidate 4-neighbours
        List<Position> candidates = current.getNeighbours4(gridWidth, gridHeight);
        List<Position> safeMoves = new ArrayList<>();

        for (Position candidate : candidates) {
            CellType type = localMap.get(candidate);
            // Rule 1: Avoid Fire
            if (type == CellType.FIRE || perception.visibleFires.contains(candidate)) {
                continue;
            }
            // Rule 2: Avoid Wall
            if (type == CellType.WALL) {
                continue;
            }
            safeMoves.add(candidate);
        }

        if (safeMoves.isEmpty()) {
            return current; // Trapped, stay in place
        }

        // Rule 3: Pick the move that maximizes distance from fire and moves toward open space
        Position bestMove = null;
        double bestScore = -Double.MAX_VALUE;

        for (Position pos : safeMoves) {
            double score = random.nextDouble() * 2.0;

            // Avoid immediate reversal
            if (previousPosition != null && pos.equals(previousPosition)) {
                score -= 6.0;
            }

            // Distance from fires: higher is better
            for (Position fire : perception.visibleFires) {
                double dist = pos.euclideanDistance(fire);
                score += dist * 3.0;
            }

            // Prefer moving toward cells that have fewer perceived walls
            long walls = pos.getNeighbours4(gridWidth, gridHeight).stream()
                    .filter(n -> localMap.get(n) == CellType.WALL)
                    .count();
            score -= (walls * 1.5);

            if (score > bestScore) {
                bestScore = score;
                bestMove = pos;
            }
        }

        previousPosition = current;
        return bestMove != null ? bestMove : safeMoves.get(random.nextInt(safeMoves.size()));
    }
}
