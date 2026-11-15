package fr.univ.iad.agents;

import fr.univ.iad.comm.*;
import fr.univ.iad.config.GameConfig;
import fr.univ.iad.core.CellType;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.SimulationController;
import fr.univ.iad.core.SimulationSnapshot;
import fr.univ.iad.core.Victim;
import fr.univ.iad.core.World;
import fr.univ.iad.core.World.PerceptionData;
import fr.univ.iad.agents.CommandCenterAgent.Strategy;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.Behaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;

import java.io.IOException;
import java.util.*;

/**
 * Environment Referee Agent.
 *
 * Responsibilities:
 * 1. Owns the ground-truth World simulation state.
 * 2. Implements synchronous turn progression over asynchronous JADE messaging.
 * 3. Enforces deterministic action resolution in fixed alphabetical order.
 * 4. Controls fire propagation and game-ending conditions.
 * 5. Notifies GUI and listeners via SimulationEventManager.
 */
public class EnvironmentAgent extends Agent {
    private static final long serialVersionUID = 1L;

    private World world;
    private GameConfig config;
    private final List<String> agentNames = new ArrayList<>();
    private final Map<String, AID> registeredAIDs = new HashMap<>();
    private final Map<String, Position> previousAgentPositions = new HashMap<>();
    private final Set<Position> cumulativeExplored = new HashSet<>();
    private Strategy latestStrategy = Strategy.EXPLORE;
    private String latestStrategyReason = "Initial reconnaissance in progress";
    private final List<SimulationSnapshot.AuctionRecord> completedAuctions = new ArrayList<>();
    private final Map<Integer, String> victimAssignments = new HashMap<>();
    private final Map<String, Integer> rescuerTargetVictim = new HashMap<>();

    @Override
    protected void setup() {
        Object[] args = getArguments();
        if (args != null && args.length > 0 && args[0] instanceof GameConfig) {
            this.config = (GameConfig) args[0];
        } else {
            this.config = new GameConfig();
        }

        this.world = new World(config);
        this.cumulativeExplored.addAll(config.getHospitalPositions());

        SimulationEventManager.getInstance().addListener(event -> {
            if (event.getType() == SimulationEvent.EventType.STRATEGY_CHANGED) {
                if (event.getPayload() instanceof Strategy) {
                    latestStrategy = (Strategy) event.getPayload();
                    latestStrategyReason = event.getDescription();
                }
            } else if (event.getType() == SimulationEvent.EventType.MESSAGE_EXCHANGED) {
                if (event.getPayload() instanceof TaskAward) {
                    TaskAward award = (TaskAward) event.getPayload();
                    victimAssignments.put(award.getVictimId(), event.getDestination());
                    rescuerTargetVictim.put(event.getDestination(), award.getVictimId());
                    Map<String, Double> bids = new LinkedHashMap<>();
                    bids.put(event.getDestination(), 0.0);
                    completedAuctions.add(new SimulationSnapshot.AuctionRecord(
                            award.getTaskId(), award.getVictimId(), award.getVictimPosition(),
                            100.0, event.getDestination(), 0.0, bids, event.getTurn()
                    ));
                }
            }
        });

        // Register initial agent positions in world distributed across hospitals
        List<Position> hospitals = config.getHospitalPositions();
        Position defaultPos = hospitals.isEmpty() ? new Position(0, 0) : hospitals.get(0);

        // Configure Drones (distributed among available hospitals)
        for (int i = 1; i <= config.getNumDrones(); i++) {
            String name = "Drone-" + i;
            agentNames.add(name);
            Position spawn = hospitals.isEmpty() ? defaultPos : hospitals.get((i - 1) % hospitals.size());
            world.registerAgent(name, "DRONE", spawn);
        }

        // Configure Rescuers (distributed among available hospitals)
        for (int i = 1; i <= config.getNumRescuers(); i++) {
            String name = "Rescuer-" + i;
            agentNames.add(name);
            Position spawn = hospitals.isEmpty() ? defaultPos : hospitals.get((i - 1) % hospitals.size());
            world.registerAgent(name, "RESCUER", spawn);
        }

        // Configure Command Center
        String ccName = "CommandCenter";
        agentNames.add(ccName);
        world.registerAgent(ccName, "COMMAND", defaultPos);

        // Register in DF as "environment"
        DFHelper.registerService(this, MessageTypes.SERVICE_ENVIRONMENT, getLocalName());

        System.out.println("[EnvironmentAgent] World initialized (" + config.getGridWidth() + "x" + config.getGridHeight()
                + ", seed=" + config.getSeed() + ", victims=" + config.getNumVictims() + ").");

        // Start synchronous turn management behaviour
        addBehaviour(new SynchronousTurnBehaviour());
    }

    @Override
    protected void takeDown() {
        DFHelper.deregister(this);
    }

    public World getWorld() {
        return world;
    }

    public GameConfig getConfig() {
        return config;
    }

    /**
     * Synchronous Turn Progression Behaviour.
     * Enforces deterministic turn cycles over asynchronous JADE messages.
     */
    private class SynchronousTurnBehaviour extends Behaviour {
        private int step = 0;
        private final Map<String, ActionPayload> turnActions = new HashMap<>();
        private long waitDeadline = 0;

        @Override
        public void action() {
            switch (step) {
                case 0: // Check game over & pause controller
                    if (world.isGameOver() || SimulationController.getInstance().isStopRequested()) {
                        System.out.println("[EnvironmentAgent] Game Over at turn " + world.getCurrentTurn()
                                + ". Rescued: " + world.getVictimsRescued()
                                + "/" + world.getVictims().size()
                                + " | Score: " + world.getScore());

                        SimulationEventManager.getInstance().publish(new SimulationEvent(
                                SimulationEvent.EventType.GAME_OVER, world.getCurrentTurn(),
                                getLocalName(), "ALL",
                                "Simulation finished. Final score: " + world.getScore(),
                                world
                        ));
                        step = 99; // Finished
                        if (config.isHeadless()) {
                            new Thread(() -> {
                                try {
                                    Thread.sleep(400);
                                    System.exit(0);
                                } catch (Exception ignored) {}
                            }).start();
                        }
                        return;
                    }

                    // Respect GUI pause/single-step controls
                    try {
                        SimulationController.getInstance().waitIfPaused();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }

                    // Step delay for GUI visualization
                    if (!config.isHeadless()) {
                        int delay = SimulationController.getInstance().getStepDelayMs();
                        if (delay > 0) {
                            try {
                                Thread.sleep(delay);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }
                        }
                    }

                    // Broadcast perception to all agents
                    broadcastPerception();
                    turnActions.clear();
                    waitDeadline = System.currentTimeMillis() + 800; // 800ms safety timeout for replies
                    step = 1;
                    break;

                case 1: // Collect action REQUEST replies
                    MessageTemplate mt = MessageTemplate.and(
                            MessageTemplate.MatchPerformative(ACLMessage.REQUEST),
                            MessageTemplate.MatchOntology(MessageTypes.ONTOLOGY_SYNC)
                    );
                    ACLMessage replyMsg = receive(mt);
                    while (replyMsg != null) {
                        try {
                            ActionPayload action = (ActionPayload) replyMsg.getContentObject();
                            if (action != null) {
                                turnActions.put(action.getAgentName(), action);
                            }
                        } catch (Exception e) {
                            System.err.println("[EnvironmentAgent] Failed to parse action reply: " + e.getMessage());
                        }
                        replyMsg = receive(mt);
                    }

                    // Wait until all registered agents replied or timeout expires
                    if (turnActions.size() >= agentNames.size() || System.currentTimeMillis() >= waitDeadline) {
                        step = 2;
                    } else {
                        block(20);
                    }
                    break;

                case 2: // Resolve actions in fixed deterministic order
                    // Sort agent names alphabetically for 100% deterministic resolution order
                    List<String> sortedNames = new ArrayList<>(agentNames);
                    Collections.sort(sortedNames);

                    for (String agentName : sortedNames) {
                        ActionPayload action = turnActions.get(agentName);
                        if (action != null) {
                            world.executeAgentAction(agentName, action.getActionType(), action.getTargetPosition());
                        }
                    }

                    // Advance turn, spread fire, update victims
                    List<Position> newFires = world.advanceTurn();
                    if (!newFires.isEmpty()) {
                        SimulationEventManager.getInstance().publish(new SimulationEvent(
                                SimulationEvent.EventType.FIRE_SPREAD, world.getCurrentTurn(),
                                getLocalName(), "WORLD",
                                "Fire spread to " + newFires.size() + " cells", newFires
                        ));
                    }

                    // Build and record immutable turn snapshot for GUI & Replay
                    SimulationSnapshot snapshot = buildSnapshot(newFires);
                    SimulationController.getInstance().getReplayBuffer().record(snapshot);

                    // Check auto-pause on key events
                    if (SimulationController.getInstance().isAutoPauseOnKeyEvents()) {
                        for (Victim v : world.getVictims()) {
                            if (v.getTurnDiscovered() == world.getCurrentTurn() ||
                                    v.getTurnRescued() == world.getCurrentTurn() ||
                                    v.isLostToFire()) {
                                SimulationController.getInstance().pause();
                                break;
                            }
                        }
                    }

                    // Notify GUI and listeners that turn is complete
                    SimulationEventManager.getInstance().publish(new SimulationEvent(
                            SimulationEvent.EventType.TURN_COMPLETED, world.getCurrentTurn(),
                            getLocalName(), "WORLD",
                            "Turn " + world.getCurrentTurn() + " completed. Score=" + world.getScore(),
                            snapshot
                    ));

                    // Return to step 0 for next turn
                    step = 0;
                    break;
            }
        }

        private void broadcastPerception() {
            SimulationEventManager.getInstance().publish(new SimulationEvent(
                    SimulationEvent.EventType.TURN_STARTED, world.getCurrentTurn(),
                    getLocalName(), "ALL", "Turn " + world.getCurrentTurn() + " started", null
            ));

            for (String agentName : agentNames) {
                AID aid = registeredAIDs.computeIfAbsent(agentName, name -> new AID(name, AID.ISLOCALNAME));
                PerceptionData perception = world.computePerception(agentName);

                ACLMessage msg = new ACLMessage(ACLMessage.INFORM);
                msg.addReceiver(aid);
                msg.setOntology(MessageTypes.ONTOLOGY_SYNC);
                msg.setConversationId("turn-" + world.getCurrentTurn());
                try {
                    msg.setContentObject(perception);
                    send(msg);
                } catch (IOException e) {
                    System.err.println("[EnvironmentAgent] Error sending perception to " + agentName + ": " + e.getMessage());
                }
            }
        }

        @Override
        public boolean done() {
            return step == 99;
        }
    }

    private SimulationSnapshot buildSnapshot(List<Position> newFires) {
        int w = world.getWidth();
        int h = world.getHeight();
        CellType[][] gridCopy = new CellType[w][h];
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                gridCopy[x][y] = world.getGrid()[x][y].getType();
            }
        }

        List<SimulationSnapshot.VictimSnapshot> victimSnapshots = new ArrayList<>();
        for (Victim v : world.getVictims()) {
            victimSnapshots.add(new SimulationSnapshot.VictimSnapshot(
                    v.getId(), v.getPosition(), v.isDiscovered(), v.isCarried(),
                    v.getCarriedByRescuerId(), v.isRescued(), v.isLostToFire(),
                    v.isThreatened(), v.getTurnDiscovered(), v.getTurnRescued()
            ));
        }

        List<SimulationSnapshot.AgentSnapshot> agentSnapshots = new ArrayList<>();
        int rescuerIdx = 0;
        for (Map.Entry<String, String> entry : world.getAgentRoles().entrySet()) {
            String name = entry.getKey();
            String role = entry.getValue();
            Position pos = world.getAgentPositions().get(name);
            Position prev = previousAgentPositions.getOrDefault(name, pos);
            previousAgentPositions.put(name, pos);

            int disabled = world.getAgentDisabledTurns().getOrDefault(name, 0);
            int carriedId = world.getAgentCarryingVictimId().getOrDefault(name, -1);
            int colorIdx = "RESCUER".equals(role) ? (rescuerIdx++) : 0;

            String intention;
            if ("COMMAND".equals(role)) {
                intention = "Strategy: " + latestStrategy + " [" + latestStrategyReason + "]";
            } else if (carriedId > 0) {
                intention = "Delivering Victim #" + carriedId + " to Hospital";
            } else if (disabled > 0) {
                intention = "Disabled (" + disabled + " turns left)";
            } else if ("RESCUER".equals(role) && rescuerTargetVictim.containsKey(name)) {
                intention = "Moving to rescue Victim #" + rescuerTargetVictim.get(name);
            } else {
                intention = "Active scouting";
            }
            String rule = "DRONE".equals(role) ? "Subsumption Rule: Frontier Scout" : "BDI: Plan Execution";

            agentSnapshots.add(new SimulationSnapshot.AgentSnapshot(
                    name, role, pos, prev, disabled, carriedId, intention,
                    config.getReconsiderationPolicy(), rule, 0, colorIdx, Collections.emptyList()
            ));
        }

        Set<Position> warningHatch = new HashSet<>();
        if ((world.getCurrentTurn() + 1) % config.getFireSpreadInterval() == 0) {
            for (Position f : world.getFireModel().getActiveFires()) {
                for (Position n : f.getNeighbours4(w, h)) {
                    if (gridCopy[n.getX()][n.getY()] == CellType.FREE) {
                        warningHatch.add(n);
                    }
                }
            }
        }

        // Cumulative explored calculation
        for (Position ap : world.getAgentPositions().values()) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -2; dy <= 2; dy++) {
                    int nx = ap.getX() + dx;
                    int ny = ap.getY() + dy;
                    if (nx >= 0 && nx < w && ny >= 0 && ny < h) {
                        cumulativeExplored.add(new Position(nx, ny));
                    }
                }
            }
        }
        for (Victim v : world.getVictims()) {
            if (v.isDiscovered()) cumulativeExplored.add(v.getPosition());
        }
        for (Position f : world.getFireModel().getActiveFires()) cumulativeExplored.add(f);
        for (Position a : world.getFireModel().getAshes()) cumulativeExplored.add(a);
        for (Position hp : config.getHospitalPositions()) cumulativeExplored.add(hp);

        double exploredPct = world.getExplorationPercentage(cumulativeExplored);

        // Build KnownVictims list for Command Center card
        List<SimulationSnapshot.KnownVictimSnapshot> knownVictimsList = new ArrayList<>();
        for (Victim v : world.getVictims()) {
            if (v.isDiscovered() || v.isCarried() || v.isRescued() || v.isLostToFire()) {
                String assignedRescuer = victimAssignments.get(v.getId());
                int minFireDist = Integer.MAX_VALUE;
                for (Position f : world.getFireModel().getActiveFires()) {
                    int d = v.getPosition().manhattanDistance(f);
                    if (d < minFireDist) minFireDist = d;
                }
                double urgency = 0.0;
                if (!v.isRescued() && !v.isLostToFire()) {
                    double bonus = minFireDist < Integer.MAX_VALUE ? config.getUrgencyFireWeight() / (minFireDist + config.getUrgencyDistEpsilon()) : 0.0;
                    urgency = config.getUrgencyBase() + bonus;
                }
                String status = v.isRescued() ? "RESCUED" : (v.isLostToFire() ? "LOST" : (v.isCarried() ? "CARRIED" : (assignedRescuer != null ? "ASSIGNED" : "UNASSIGNED")));
                knownVictimsList.add(new SimulationSnapshot.KnownVictimSnapshot(
                        v.getId(), v.getPosition(), status, assignedRescuer, urgency, minFireDist < Integer.MAX_VALUE ? minFireDist : -1, v.isThreatened()
                ));
            }
        }

        return new SimulationSnapshot(
                world.getCurrentTurn(), config.getMaxTurns(), world.getScore(),
                world.getVictimsRescued(), world.getVictimsLost(), world.getVictims().size(),
                exploredPct, w, h, gridCopy, world.getFireModel().getActiveFires(),
                world.getFireModel().getAshes(), warningHatch, cumulativeExplored,
                victimSnapshots, agentSnapshots, latestStrategy, latestStrategyReason,
                knownVictimsList, completedAuctions, Collections.emptyList(),
                Collections.emptyList(), world.isGameOver()
        );
    }
}
