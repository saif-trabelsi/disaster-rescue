package fr.univ.iad.experiments;

import fr.univ.iad.agentic.LlmAgenticEngine;
import fr.univ.iad.agentic.TacticalAdvicePayload;
import fr.univ.iad.agentic.TacticalAdviceRequest;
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

    private static final LlmAgenticEngine OFFLINE_ADVISOR = LlmAgenticEngine.createOffline();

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
        TacticalAdvicePayload latestAdvice = null;
        int lastAdviceTurn = -100;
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
                Position move = selectReactiveMove(perc, rng, prevPos, config.getGridWidth(), config.getGridHeight());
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

                // 3. Cognitive Strategy Evaluation (EXPLORE vs RESCUE vs EMERGENCY)
                String strategyMode = config.getStrategyMode() != null ? config.getStrategyMode() : "DYNAMIC";
                fr.univ.iad.agents.CommandCenterAgent.Strategy strategy = fr.univ.iad.agents.CommandCenterAgent.Strategy.EXPLORE;

                if ("FIXED_RESCUE".equalsIgnoreCase(strategyMode)) {
                    strategy = fr.univ.iad.agents.CommandCenterAgent.Strategy.RESCUE;
                } else {
                    boolean emergency = false;
                    for (Map.Entry<Integer, Position> vEntry : discoveredVictims.entrySet()) {
                        Victim realV = world.getVictimById(vEntry.getKey());
                        if (realV != null && !realV.isRescued() && !realV.isLostToFire()) {
                            for (Position f : knownFires) {
                                if (vEntry.getValue().manhattanDistance(f) <= 2) {
                                    emergency = true;
                                    break;
                                }
                            }
                        }
                        if (emergency) break;
                    }

                    // Active AI Coach + RAG Consultation when enabled
                    if (config.isAdvisorEnabled() && (currentTurn == 1 || currentTurn % 15 == 0 || (emergency && currentTurn - lastAdviceTurn >= 5))) {
                        List<TacticalAdviceRequest.VictimSummary> summaries = new ArrayList<>();
                        for (Map.Entry<Integer, Position> vEntry : discoveredVictims.entrySet()) {
                            Victim realV = world.getVictimById(vEntry.getKey());
                            if (realV == null) continue;
                            String status = realV.isRescued() ? "RESCUED" : (realV.isLostToFire() ? "LOST" :
                                    (victimAssignments.containsKey(vEntry.getKey()) ? "ASSIGNED" : "UNASSIGNED"));
                            int minF = Integer.MAX_VALUE;
                            for (Position f : knownFires) minF = Math.min(minF, vEntry.getValue().manhattanDistance(f));
                            double u = config.getUrgencyBase() + (minF < Integer.MAX_VALUE ? config.getUrgencyFireWeight() / (minF + config.getUrgencyDistEpsilon()) : 0.0);
                            summaries.add(new TacticalAdviceRequest.VictimSummary(
                                    vEntry.getKey(), vEntry.getValue(), status, u, minF <= 2, victimAssignments.get(vEntry.getKey())));
                        }
                        Map<String, String> rStates = new HashMap<>();
                        for (Map.Entry<String, BdiEngine> re : rescuers.entrySet()) {
                            rStates.put(re.getKey(), re.getValue().getBeliefs().isDisabled() ? "DISABLED" :
                                    (re.getValue().getBeliefs().getAssignedTaskId() != null ? "BUSY" : "IDLE"));
                        }
                        TacticalAdviceRequest adviceReq = new TacticalAdviceRequest(
                                currentTurn, config.getGridWidth(), config.getGridHeight(),
                                world.getVictimsRescued(), world.getVictimsLost(),
                                Math.max(0, world.getVictims().size() - world.getVictimsRescued() - world.getVictimsLost()),
                                strategy.name(), summaries, new ArrayList<>(knownFires), rStates);
                        latestAdvice = OFFLINE_ADVISOR.analyze(adviceReq);
                        lastAdviceTurn = currentTurn;
                        totalMessages += 2; // FIPA-ACL REQUEST + INFORM advice
                    }

                    if (emergency || (config.isAdvisorEnabled() && latestAdvice != null
                            && (currentTurn - latestAdvice.getTurn()) <= 15
                            && "EMERGENCY".equalsIgnoreCase(latestAdvice.getRecommendedStrategy()))) {
                        strategy = fr.univ.iad.agents.CommandCenterAgent.Strategy.EMERGENCY;
                    } else if (!unassignedVictims.isEmpty()) {
                        strategy = fr.univ.iad.agents.CommandCenterAgent.Strategy.RESCUE;
                    } else {
                        strategy = fr.univ.iad.agents.CommandCenterAgent.Strategy.EXPLORE;
                    }
                }

                // Strategy behaviors
                if (strategy == fr.univ.iad.agents.CommandCenterAgent.Strategy.EMERGENCY) {
                    final int aiPriorityId = (config.isAdvisorEnabled() && latestAdvice != null && (currentTurn - latestAdvice.getTurn()) <= 15)
                            ? latestAdvice.getPriorityVictimId() : -1;
                    // Prioritize AI Coach target & victims closest to fire at head of CFP queue
                    unassignedVictims.sort((v1, v2) -> {
                        if (v1 == aiPriorityId && v2 != aiPriorityId) return -1;
                        if (v2 == aiPriorityId && v1 != aiPriorityId) return 1;
                        Position p1 = discoveredVictims.get(v1);
                        Position p2 = discoveredVictims.get(v2);
                        int d1 = Integer.MAX_VALUE;
                        int d2 = Integer.MAX_VALUE;
                        for (Position f : knownFires) {
                            d1 = Math.min(d1, p1.manhattanDistance(f));
                            d2 = Math.min(d2, p2.manhattanDistance(f));
                        }
                        return Integer.compare(d1, d2);
                    });
                } else if (strategy == fr.univ.iad.agents.CommandCenterAgent.Strategy.EXPLORE) {
                    // Scatter idle rescuers across distinct quadrants
                    int rIdx = 0;
                    int w = config.getGridWidth();
                    int h = config.getGridHeight();
                    Position[] biases = new Position[]{
                            new Position(w / 4, h / 4),
                            new Position(3 * w / 4, 3 * h / 4),
                            new Position(w / 4, 3 * h / 4),
                            new Position(3 * w / 4, h / 4)
                    };
                    for (BdiEngine engine : rescuers.values()) {
                        if (engine.getBeliefs().getAssignedTaskId() == null && !engine.getBeliefs().isCarryingVictim()) {
                            engine.setFrontierBias(biases[rIdx % biases.length]);
                        }
                        rIdx++;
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

                    // Emergency Preemption: when AI Supervisor is enabled and a victim is threatened (minFireDist <= 2)
                    if (config.isAdvisorEnabled() && bestBid == null
                            && strategy == fr.univ.iad.agents.CommandCenterAgent.Strategy.EMERGENCY && minFireDist <= 2) {
                        for (Map.Entry<String, BdiEngine> rEntry : rescuers.entrySet()) {
                            BdiEngine rEng = rEntry.getValue();
                            if (!rEng.getBeliefs().isCarryingVictim() && !rEng.getBeliefs().isDisabled() && rEng.getBeliefs().getAssignedTaskId() != null) {
                                int currAssignedVId = rEng.getBeliefs().getAssignedVictimId();
                                Position currAssignedPos = rEng.getBeliefs().getAssignedVictimPosition();
                                int assignedFireDist = Integer.MAX_VALUE;
                                if (currAssignedPos != null) {
                                    for (Position f : knownFires) {
                                        assignedFireDist = Math.min(assignedFireDist, currAssignedPos.manhattanDistance(f));
                                    }
                                }
                                if (assignedFireDist > 2) {
                                    // Preempt rescuer for emergency victim
                                    victimAssignments.remove(currAssignedVId);
                                    rEng.getBeliefs().clearAssignment();
                                    int dist = rEng.getBeliefs().getCurrentPosition().manhattanDistance(vPos);
                                    bestBid = new BidProposal(taskId, rEntry.getKey(), dist, dist, true);
                                    break;
                                }
                            }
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

    private static Position selectReactiveMove(PerceptionData perception, Random rng, Position prevPos, int gridWidth, int gridHeight) {
        Position current = perception.position;
        Map<Position, CellType> localMap = new HashMap<>();
        for (Cell c : perception.visibleCells) {
            localMap.put(c.getPosition(), c.getType());
        }

        List<Position> candidates = current.getNeighbours4(gridWidth, gridHeight);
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
            long wallNeighbours = p.getNeighbours4(gridWidth, gridHeight).stream()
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
