package fr.univ.iad.experiments;

import fr.univ.iad.agents.bdi.BdiEngine;
import fr.univ.iad.comm.*;
import fr.univ.iad.config.GameConfig;
import fr.univ.iad.core.Cell;
import fr.univ.iad.core.CellType;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.Victim;
import fr.univ.iad.core.World;
import fr.univ.iad.core.World.PerceptionData;

import java.util.*;

/**
 * Headless simulation engine executing the exact agent architectures (Reactive, BDI, Cognitive)
 * and FIPA Contract Net protocol deterministically for high-throughput batch experimentation.
 */
public class HeadlessSimulator {

    public static RunResult runGame(String expName, String configName, GameConfig config) {
        World world = new World(config);
        Random rng = new Random(config.getSeed() + 777);

        List<Position> hospitals = config.getHospitalPositions();
        Position basePos = hospitals.isEmpty() ? new Position(0, 0) : hospitals.get(0);

        // Register Drones (distributed among available hospitals)
        List<String> droneNames = new ArrayList<>();
        for (int i = 1; i <= config.getNumDrones(); i++) {
            String name = "Drone-" + i;
            droneNames.add(name);
            Position spawn = hospitals.isEmpty() ? basePos : hospitals.get((i - 1) % hospitals.size());
            world.registerAgent(name, "DRONE", spawn);
        }

        // Register Rescuers (BDI Engines, distributed among available hospitals)
        Map<String, BdiEngine> rescuers = new LinkedHashMap<>();
        for (int i = 1; i <= config.getNumRescuers(); i++) {
            String name = "Rescuer-" + i;
            Position spawn = hospitals.isEmpty() ? basePos : hospitals.get((i - 1) % hospitals.size());
            world.registerAgent(name, "RESCUER", spawn);
            rescuers.put(name, new BdiEngine(name, config.getReconsiderationPolicy(), config.getGridWidth(), config.getGridHeight()));
        }

        // Cognitive Command Center Memory
        Set<Position> globalExplored = new HashSet<>();
        Map<Integer, Position> discoveredVictims = new HashMap<>();
        Set<Position> knownFires = new HashSet<>();
        Map<Integer, String> victimAssignments = new HashMap<>();
        Map<Integer, Integer> victimRetryCount = new HashMap<>();
        Map<Integer, Integer> victimCooldown = new HashMap<>();
        Map<String, Position> previousDronePositions = new HashMap<>();

        int totalMessages = 0;
        int rescuerDisabledEvents = 0;
        int totalTaskAwards = 0;
        Map<String, Integer> previousDisabled = new HashMap<>();
        for (String r : rescuers.keySet()) previousDisabled.put(r, 0);

        // Simulation Loop
        while (!world.isGameOver() && world.getCurrentTurn() < config.getMaxTurns()) {
            int currentTurn = world.getCurrentTurn();
            Map<String, ActionPayload> turnActions = new HashMap<>();

            // 1. Drones (Reactive Subsumption)
            for (String drone : droneNames) {
                PerceptionData perc = world.computePerception(drone);
                for (Cell c : perc.visibleCells) globalExplored.add(c.getPosition());
                for (Position f : perc.visibleFires) knownFires.add(f);

                if (config.isCommunicationEnabled()) {
                    for (Victim v : perc.visibleVictims) {
                        if (!discoveredVictims.containsKey(v.getId())) {
                            discoveredVictims.put(v.getId(), v.getPosition());
                            totalMessages++; // INFORM VictimAlert
                        }
                    }
                    if (!perc.visibleFires.isEmpty()) {
                        totalMessages++; // Aggregated FireAlert
                    }
                }

                Position prevPos = previousDronePositions.get(drone);
                Position move = selectReactiveMove(perc, rng, prevPos);
                previousDronePositions.put(drone, perc.position);
                turnActions.put(drone, new ActionPayload(drone, MessageTypes.ACTION_MOVE, move, currentTurn));
                totalMessages++; // Action REQUEST
            }

            // 2. Rescuers (BDI)
            for (Map.Entry<String, BdiEngine> entry : rescuers.entrySet()) {
                String name = entry.getKey();
                BdiEngine engine = entry.getValue();

                PerceptionData perc = world.computePerception(name);
                for (Cell c : perc.visibleCells) globalExplored.add(c.getPosition());
                for (Position f : perc.visibleFires) knownFires.add(f);

                if (config.isCommunicationEnabled()) {
                    for (Victim v : perc.visibleVictims) {
                        if (!discoveredVictims.containsKey(v.getId())) {
                            discoveredVictims.put(v.getId(), v.getPosition());
                            totalMessages++; // INFORM VictimAlert
                        }
                    }
                    if (!perc.visibleFires.isEmpty()) {
                        totalMessages++; // Aggregated FireAlert
                    }
                }

                ActionPayload action = engine.step(perc);
                turnActions.put(name, action);
                totalMessages++; // Action REQUEST
            }

            // 3. Cognitive Command Center & Contract Net Task Allocation
            if (config.isCommunicationEnabled() && !discoveredVictims.isEmpty()) {
                // Find all unassigned or failed victims
                List<Integer> unassignedVictims = new ArrayList<>();
                for (Map.Entry<Integer, Position> vEntry : new ArrayList<>(discoveredVictims.entrySet())) {
                    int vId = vEntry.getKey();
                    Victim realV = world.getVictimById(vId);
                    if (realV != null && (realV.isRescued() || realV.isLostToFire())) {
                        discoveredVictims.remove(vId);
                        victimAssignments.remove(vId);
                        continue;
                    }
                    if (realV != null && !realV.isRescued() && !realV.isLostToFire()) {
                        String assigned = victimAssignments.get(vId);
                        if (assigned == null) {
                            int cd = victimCooldown.getOrDefault(vId, 0);
                            int retries = victimRetryCount.getOrDefault(vId, 0);
                            if (currentTurn >= cd && retries <= config.getCnetMaxRetries()) {
                                unassignedVictims.add(vId);
                            }
                        } else {
                            // Check if assigned rescuer got disabled or dropped task
                            BdiEngine eng = rescuers.get(assigned);
                            if (eng == null || eng.getBeliefs().isDisabled() ||
                                    (eng.getBeliefs().getAssignedVictimId() != vId && !eng.getBeliefs().isCarryingVictim())) {
                                victimAssignments.remove(vId);
                                victimRetryCount.put(vId, victimRetryCount.getOrDefault(vId, 0) + 1);
                                victimCooldown.put(vId, currentTurn + config.getCnetCooldownTurns());
                            }
                        }
                    }
                }

                // Allocate tasks for available idle rescuers
                for (int vId : unassignedVictims) {
                    Position vPos = discoveredVictims.get(vId);
                    String taskId = "TASK-" + vId + "-" + currentTurn;

                    // Urgency estimation
                    int minFireDist = Integer.MAX_VALUE;
                    for (Position f : knownFires) {
                        int d = vPos.manhattanDistance(f);
                        if (d < minFireDist) minFireDist = d;
                    }
                    double urgency = config.getUrgencyBase() + (minFireDist < Integer.MAX_VALUE ? config.getUrgencyFireWeight() / (minFireDist + config.getUrgencyDistEpsilon()) : 0.0);

                    RescueTaskCfp cfp = new RescueTaskCfp(taskId, vId, vPos, urgency);
                    totalMessages += rescuers.size(); // Broadcast CFP

                    BidProposal bestBid = null;
                    for (BdiEngine engine : rescuers.values()) {
                        BidProposal bid = engine.computeBid(cfp);
                        totalMessages++; // PROPOSE / REFUSE reply
                        if (bid.isFeasible() && (bestBid == null || bid.compareTo(bestBid) < 0)) {
                            bestBid = bid;
                        }
                    }

                    if (bestBid != null) {
                        victimAssignments.put(vId, bestBid.getRescuerName());
                        rescuers.get(bestBid.getRescuerName()).getBeliefs().assignTask(taskId, vId, vPos);
                        totalTaskAwards++;
                        totalMessages += rescuers.size(); // ACCEPT + REJECTs
                    }
                }
            }

            // 4. Resolve Actions in fixed deterministic order
            List<String> sortedNames = new ArrayList<>(turnActions.keySet());
            Collections.sort(sortedNames);
            for (String agent : sortedNames) {
                ActionPayload a = turnActions.get(agent);
                if (a != null) {
                    world.executeAgentAction(agent, a.getActionType(), a.getTargetPosition());
                }
            }

            // 5. Fire spread & Advance turn
            world.advanceTurn();

            // Track disabled rescuer events
            for (String r : rescuers.keySet()) {
                int dis = world.getAgentDisabledTurns().getOrDefault(r, 0);
                if (dis > 0 && previousDisabled.get(r) == 0) {
                    rescuerDisabledEvents++;
                }
                previousDisabled.put(r, dis);
            }
        }

        // Compute Metrics
        int rescued = world.getVictimsRescued();
        int total = world.getVictims().size();
        int lost = world.getVictimsLost();
        int finalScore = world.getScore();
        int finalTurn = world.getCurrentTurn();

        double avgRescueTime = 0.0;
        int rescueCount = 0;
        for (Victim v : world.getVictims()) {
            if (v.isRescued() && v.getTurnRescued() > 0) {
                avgRescueTime += v.getTurnRescued();
                rescueCount++;
            }
        }
        if (rescueCount > 0) {
            avgRescueTime /= rescueCount;
        } else {
            avgRescueTime = config.getMaxTurns();
        }

        double exploredPct = world.getExplorationPercentage(globalExplored);

        return new RunResult(expName, configName, config.getSeed(),
                rescued, total, lost, finalScore, finalTurn,
                avgRescueTime, exploredPct, rescuerDisabledEvents, totalMessages);
    }

    private static Position selectReactiveMove(PerceptionData perception, Random rng, Position prevPos) {
        Position current = perception.position;
        Map<Position, CellType> localMap = new HashMap<>();
        for (Cell c : perception.visibleCells) {
            localMap.put(c.getPosition(), c.getType());
        }

        List<Position> candidates = current.getNeighbours4(20, 20);
        List<Position> safeMoves = new ArrayList<>();

        for (Position cand : candidates) {
            CellType type = localMap.get(cand);
            if (type != CellType.FIRE && type != CellType.WALL && !perception.visibleFires.contains(cand)) {
                safeMoves.add(cand);
            }
        }

        if (safeMoves.isEmpty()) return current;

        Position best = null;
        double bestScore = -Double.MAX_VALUE;
        for (Position p : safeMoves) {
            double score = rng.nextDouble() * 2.0;

            // Avoid immediate 180-degree reversal (prevents oscillation trap)
            if (prevPos != null && p.equals(prevPos)) {
                score -= 6.0;
            }

            // Repulsion from fires
            for (Position f : perception.visibleFires) {
                score += p.euclideanDistance(f) * 3.0;
            }

            // Steer towards unexplored direction (fewer visible obstacles)
            long wallNeighbours = p.getNeighbours4(20, 20).stream()
                    .filter(n -> localMap.get(n) == CellType.WALL)
                    .count();
            score -= (wallNeighbours * 1.5);

            if (score > bestScore) {
                bestScore = score;
                best = p;
            }
        }
        return best != null ? best : safeMoves.get(0);
    }
}
