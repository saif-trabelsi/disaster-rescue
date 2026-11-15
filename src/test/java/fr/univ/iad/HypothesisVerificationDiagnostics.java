package fr.univ.iad;

import fr.univ.iad.agents.bdi.BdiEngine;
import fr.univ.iad.agents.bdi.Desire;
import fr.univ.iad.comm.*;
import fr.univ.iad.config.GameConfig;
import fr.univ.iad.core.*;
import fr.univ.iad.experiments.HeadlessSimulator;
import fr.univ.iad.experiments.RunResult;
import org.junit.jupiter.api.Test;

import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class HypothesisVerificationDiagnostics {

    @Test
    public void testSeed42PerTurnDump() throws Exception {
        GameConfig config = new GameConfig();
        config.setSeed(42L);
        config.setMaxTurns(200);

        World world = new World(config);
        Random rng = new Random(config.getSeed() + 777);
        List<Position> hospitals = config.getHospitalPositions();
        Position basePos = hospitals.isEmpty() ? new Position(0, 0) : hospitals.get(0);

        List<String> droneNames = Arrays.asList("Drone-1", "Drone-2");
        for (int i = 1; i <= 2; i++) {
            String name = "Drone-" + i;
            world.registerAgent(name, "DRONE", hospitals.get((i - 1) % hospitals.size()));
        }

        Map<String, BdiEngine> rescuers = new LinkedHashMap<>();
        for (int i = 1; i <= 3; i++) {
            String name = "Rescuer-" + i;
            world.registerAgent(name, "RESCUER", hospitals.get((i - 1) % hospitals.size()));
            rescuers.put(name, new BdiEngine(name, config.getReconsiderationPolicy(), config.getGridWidth(), config.getGridHeight()));
        }
        world.registerAgent("CommandCenter", "COMMAND", basePos);

        Map<Integer, Position> discoveredVictims = new HashMap<>();
        Map<Integer, String> victimAssignments = new HashMap<>();
        Map<String, Position> prevDronePos = new HashMap<>();

        try (PrintWriter out = new PrintWriter(new FileWriter("experiments/results/seed42_diagnostic_dump.log"))) {
            out.println("=== SEED 42 DETAILED EXECUTION DUMP ===");
            while (!world.isGameOver() && world.getCurrentTurn() < 50) {
                int currentTurn = world.getCurrentTurn();
                Map<String, ActionPayload> turnActions = new HashMap<>();

                // Drones
                for (String drone : droneNames) {
                    World.PerceptionData perc = world.computePerception(drone);
                    for (Victim v : perc.visibleVictims) discoveredVictims.put(v.getId(), v.getPosition());
                    Position prev = prevDronePos.get(drone);
                    Position move = selectReactiveMove(perc, rng, prev, config.getGridWidth(), config.getGridHeight());
                    prevDronePos.put(drone, perc.position);
                    turnActions.put(drone, new ActionPayload(drone, MessageTypes.ACTION_MOVE, move, currentTurn));
                }

                // Rescuers
                for (Map.Entry<String, BdiEngine> entry : rescuers.entrySet()) {
                    String name = entry.getKey();
                    BdiEngine eng = entry.getValue();
                    World.PerceptionData perc = world.computePerception(name);
                    for (Victim v : perc.visibleVictims) discoveredVictims.put(v.getId(), v.getPosition());
                    ActionPayload act = eng.step(perc);
                    turnActions.put(name, act);
                }

                // Contract Net
                List<String> auctionsThisTurn = new ArrayList<>();
                for (int vId : new ArrayList<>(discoveredVictims.keySet())) {
                    Victim realV = world.getVictimById(vId);
                    if (realV != null && (realV.isRescued() || realV.isLostToFire())) continue;
                    if (!victimAssignments.containsKey(vId)) {
                        String taskId = "TASK-" + vId + "-" + currentTurn;
                        RescueTaskCfp cfp = new RescueTaskCfp(taskId, vId, discoveredVictims.get(vId), 100.0);
                        BidProposal best = null;
                        for (BdiEngine eng : rescuers.values()) {
                            BidProposal b = eng.computeBid(cfp);
                            if (b.isFeasible() && (best == null || b.compareTo(best) < 0)) best = b;
                        }
                        if (best != null) {
                            victimAssignments.put(vId, best.getRescuerName());
                            rescuers.get(best.getRescuerName()).getBeliefs().assignTask(taskId, vId, discoveredVictims.get(vId));
                            auctionsThisTurn.add(taskId + " -> " + best.getRescuerName() + " (bid=" + best.getCost() + ")");
                        }
                    }
                }

                if (currentTurn == 13 || currentTurn == 35 || currentTurn <= 5) {
                    out.println("\n--- TURN " + currentTurn + " ---");
                    out.println("Discovered victims count: " + discoveredVictims.size());
                    for (Map.Entry<Integer, Position> entry : discoveredVictims.entrySet()) {
                        Victim v = world.getVictimById(entry.getKey());
                        out.printf("  Victim #%d at %s: carried=%b, rescued=%b, lost=%b, assigned=%s\n",
                                entry.getKey(), entry.getValue(), v.isCarried(), v.isRescued(), v.isLostToFire(), victimAssignments.get(entry.getKey()));
                    }
                    out.println("Agents intentions:");
                    for (Map.Entry<String, BdiEngine> entry : rescuers.entrySet()) {
                        String rName = entry.getKey();
                        BdiEngine eng = entry.getValue();
                        Position pos = world.getAgentPositions().get(rName);
                        String intDesc = eng.getCurrentIntention() != null ? eng.getCurrentIntention().getDesire() + " to " + eng.getCurrentIntention().getTargetPosition() : "none";
                        out.printf("  %s at %s: intention=%s, assignedVictimId=%d\n", rName, pos, intDesc, eng.getBeliefs().getAssignedVictimId());
                    }
                    out.println("Auctions completed this turn: " + auctionsThisTurn);
                }

                // Resolve actions & advance
                List<String> sortedNames = new ArrayList<>(turnActions.keySet());
                Collections.sort(sortedNames);
                for (String ag : sortedNames) {
                    ActionPayload a = turnActions.get(ag);
                    world.executeAgentAction(ag, a.getActionType(), a.getTargetPosition());
                }
                world.advanceTurn();
            }
        }
        System.out.println("Seed 42 detailed dump written to experiments/results/seed42_diagnostic_dump.log");
    }

    @Test
    public void testExp1DetailedInstrumentation() {
        int sampleSize = 50;
        long startSeed = 1001L;

        // Metrics for With Comms
        double totalDiscoveryToAwardComms = 0;
        double totalDiscoveryToDepartureComms = 0;
        int countVictimsAwardedComms = 0;
        int totalIdleRescuerTurnsComms = 0;
        int totalDuplicatePursuitsComms = 0;
        int totalCfpRounds = 0;
        int totalRefuses = 0;
        int totalFailedTasks = 0;

        // Metrics for No Comms
        double totalDiscoveryToDepartureNoComms = 0;
        int countVictimsPursuedNoComms = 0;
        int totalIdleRescuerTurnsNoComms = 0;
        int totalDuplicatePursuitsNoComms = 0;

        for (int i = 0; i < sampleSize; i++) {
            long seed = startSeed + i;

            // 1. Run With Comms
            GameConfig cComms = new GameConfig();
            cComms.setSeed(seed);
            cComms.setCommunicationEnabled(true);
            InstrumentedResult resComms = runInstrumentedGame(cComms);

            totalDiscoveryToAwardComms += resComms.sumDiscoveryToAward;
            totalDiscoveryToDepartureComms += resComms.sumDiscoveryToDeparture;
            countVictimsAwardedComms += resComms.countAwarded;
            totalIdleRescuerTurnsComms += resComms.idleRescuerTurns;
            totalDuplicatePursuitsComms += resComms.duplicatePursuits;
            totalCfpRounds += resComms.cfpRounds;
            totalRefuses += resComms.refuseCount;
            totalFailedTasks += resComms.failedTasks;

            // 2. Run No Comms
            GameConfig cNoComms = new GameConfig();
            cNoComms.setSeed(seed);
            cNoComms.setCommunicationEnabled(false);
            InstrumentedResult resNoComms = runInstrumentedGame(cNoComms);

            totalDiscoveryToDepartureNoComms += resNoComms.sumDiscoveryToDeparture;
            countVictimsPursuedNoComms += resNoComms.countAwarded;
            totalIdleRescuerTurnsNoComms += resNoComms.idleRescuerTurns;
            totalDuplicatePursuitsNoComms += resNoComms.duplicatePursuits;
        }

        System.out.println("=== EXP 1 DETAILED INSTRUMENTATION RESULTS (50 SEEDS) ===");
        System.out.printf("WITH COMMS:\n");
        System.out.printf("  Avg Discovery-to-Award Latency: %.2f turns\n", (totalDiscoveryToAwardComms / Math.max(1, countVictimsAwardedComms)));
        System.out.printf("  Avg Discovery-to-Departure Latency: %.2f turns\n", (totalDiscoveryToDepartureComms / Math.max(1, countVictimsAwardedComms)));
        System.out.printf("  Avg Idle Rescuer Turns / game: %.2f\n", (double) totalIdleRescuerTurnsComms / sampleSize);
        System.out.printf("  Avg Duplicate Pursuits / game: %.2f\n", (double) totalDuplicatePursuitsComms / sampleSize);
        System.out.printf("  Avg CFP rounds / game: %.2f\n", (double) totalCfpRounds / sampleSize);
        System.out.printf("  Avg REFUSE replies / game: %.2f\n", (double) totalRefuses / sampleSize);
        System.out.printf("  Avg Failed/Abandoned Tasks / game: %.2f\n", (double) totalFailedTasks / sampleSize);

        System.out.printf("\nNO COMMS:\n");
        System.out.printf("  Avg Discovery-to-Departure Latency: %.2f turns\n", (totalDiscoveryToDepartureNoComms / Math.max(1, countVictimsPursuedNoComms)));
        System.out.printf("  Avg Idle Rescuer Turns / game: %.2f\n", (double) totalIdleRescuerTurnsNoComms / sampleSize);
        System.out.printf("  Avg Duplicate Pursuits / game: %.2f\n", (double) totalDuplicatePursuitsNoComms / sampleSize);
        System.out.println("=========================================================");
    }

    private static class InstrumentedResult {
        double sumDiscoveryToAward = 0;
        double sumDiscoveryToDeparture = 0;
        int countAwarded = 0;
        int idleRescuerTurns = 0;
        int duplicatePursuits = 0;
        int cfpRounds = 0;
        int refuseCount = 0;
        int failedTasks = 0;
    }

    private InstrumentedResult runInstrumentedGame(GameConfig config) {
        InstrumentedResult result = new InstrumentedResult();
        World world = new World(config);
        Random rng = new Random(config.getSeed() + 777);

        List<Position> hospitals = config.getHospitalPositions();
        Position basePos = hospitals.isEmpty() ? new Position(0, 0) : hospitals.get(0);

        List<String> droneNames = new ArrayList<>();
        for (int i = 1; i <= config.getNumDrones(); i++) {
            String name = "Drone-" + i;
            droneNames.add(name);
            Position spawn = hospitals.isEmpty() ? basePos : hospitals.get((i - 1) % hospitals.size());
            world.registerAgent(name, "DRONE", spawn);
        }

        Map<String, BdiEngine> rescuers = new LinkedHashMap<>();
        for (int i = 1; i <= config.getNumRescuers(); i++) {
            String name = "Rescuer-" + i;
            Position spawn = hospitals.isEmpty() ? basePos : hospitals.get((i - 1) % hospitals.size());
            world.registerAgent(name, "RESCUER", spawn);
            rescuers.put(name, new BdiEngine(name, config.getReconsiderationPolicy(), config.getGridWidth(), config.getGridHeight()));
        }

        Set<Position> globalExplored = new HashSet<>();
        Map<Integer, Position> discoveredVictims = new HashMap<>();
        Map<Integer, Integer> victimFirstDiscoveredTurn = new HashMap<>();
        Map<Integer, Integer> victimAwardedTurn = new HashMap<>();
        Map<Integer, Integer> victimDepartureTurn = new HashMap<>();
        Set<Position> knownFires = new HashSet<>();
        Map<Integer, String> victimAssignments = new HashMap<>();
        Map<Integer, Integer> victimRetryCount = new HashMap<>();
        Map<Integer, Integer> victimCooldown = new HashMap<>();
        Map<String, Position> previousDronePositions = new HashMap<>();

        while (!world.isGameOver() && world.getCurrentTurn() < config.getMaxTurns()) {
            int currentTurn = world.getCurrentTurn();
            Map<String, ActionPayload> turnActions = new HashMap<>();

            // 1. Drones
            for (String drone : droneNames) {
                World.PerceptionData perc = world.computePerception(drone);
                for (Cell c : perc.visibleCells) globalExplored.add(c.getPosition());
                for (Position f : perc.visibleFires) knownFires.add(f);

                if (config.isCommunicationEnabled()) {
                    for (Victim v : perc.visibleVictims) {
                        if (!discoveredVictims.containsKey(v.getId())) {
                            discoveredVictims.put(v.getId(), v.getPosition());
                            victimFirstDiscoveredTurn.put(v.getId(), currentTurn);
                        }
                    }
                }
                Position prevPos = previousDronePositions.get(drone);
                Position move = selectReactiveMove(perc, rng, prevPos, config.getGridWidth(), config.getGridHeight());
                previousDronePositions.put(drone, perc.position);
                turnActions.put(drone, new ActionPayload(drone, MessageTypes.ACTION_MOVE, move, currentTurn));
            }

            // 2. Rescuers
            for (Map.Entry<String, BdiEngine> entry : rescuers.entrySet()) {
                String name = entry.getKey();
                BdiEngine engine = entry.getValue();

                World.PerceptionData perc = world.computePerception(name);
                for (Cell c : perc.visibleCells) globalExplored.add(c.getPosition());
                for (Position f : perc.visibleFires) knownFires.add(f);

                if (config.isCommunicationEnabled()) {
                    for (Victim v : perc.visibleVictims) {
                        if (!discoveredVictims.containsKey(v.getId())) {
                            discoveredVictims.put(v.getId(), v.getPosition());
                            victimFirstDiscoveredTurn.put(v.getId(), currentTurn);
                        }
                    }
                } else {
                    // No comms: track autonomous discovery
                    for (Victim v : perc.visibleVictims) {
                        if (!victimFirstDiscoveredTurn.containsKey(v.getId())) {
                            victimFirstDiscoveredTurn.put(v.getId(), currentTurn);
                        }
                    }
                }

                ActionPayload action = engine.step(perc);
                turnActions.put(name, action);

                // Check rescuer intention
                if (engine.getCurrentIntention() != null) {
                    Desire d = engine.getCurrentIntention().getDesire();
                    if (d == Desire.EXPLORE_IDLE) {
                        result.idleRescuerTurns++;
                    } else if (d == Desire.RESCUE_ASSIGNED_VICTIM || d == Desire.RESCUE_AUTONOMOUS_VICTIM) {
                        int vId = engine.getCurrentIntention().getTargetVictimId();
                        if (vId > 0 && !victimDepartureTurn.containsKey(vId)) {
                            victimDepartureTurn.put(vId, currentTurn);
                            int discTurn = victimFirstDiscoveredTurn.getOrDefault(vId, currentTurn);
                            result.sumDiscoveryToDeparture += (currentTurn - discTurn);
                            result.countAwarded++;
                        }
                    }
                } else {
                    result.idleRescuerTurns++;
                }
            }

            // Check duplicate pursuits in no-comms
            Map<Integer, List<String>> victimPursuers = new HashMap<>();
            for (Map.Entry<String, BdiEngine> entry : rescuers.entrySet()) {
                if (entry.getValue().getCurrentIntention() != null) {
                    int vId = entry.getValue().getCurrentIntention().getTargetVictimId();
                    if (vId > 0) {
                        victimPursuers.computeIfAbsent(vId, k -> new ArrayList<>()).add(entry.getKey());
                    }
                }
            }
            for (List<String> pursuers : victimPursuers.values()) {
                if (pursuers.size() > 1) {
                    result.duplicatePursuits++;
                }
            }

            // 3. Cognitive Command Center
            if (config.isCommunicationEnabled() && !discoveredVictims.isEmpty()) {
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
                            BdiEngine eng = rescuers.get(assigned);
                            if (eng == null || eng.getBeliefs().isDisabled() ||
                                    (eng.getBeliefs().getAssignedVictimId() != vId && !eng.getBeliefs().isCarryingVictim())) {
                                victimAssignments.remove(vId);
                                victimRetryCount.put(vId, victimRetryCount.getOrDefault(vId, 0) + 1);
                                victimCooldown.put(vId, currentTurn + config.getCnetCooldownTurns());
                                result.failedTasks++;
                            }
                        }
                    }
                }

                for (int vId : unassignedVictims) {
                    Position vPos = discoveredVictims.get(vId);
                    String taskId = "TASK-" + vId + "-" + currentTurn;
                    result.cfpRounds++;

                    int minFireDist = Integer.MAX_VALUE;
                    for (Position f : knownFires) {
                        int d = vPos.manhattanDistance(f);
                        if (d < minFireDist) minFireDist = d;
                    }
                    double urgency = config.getUrgencyBase() + (minFireDist < Integer.MAX_VALUE ? config.getUrgencyFireWeight() / (minFireDist + config.getUrgencyDistEpsilon()) : 0.0);

                    RescueTaskCfp cfp = new RescueTaskCfp(taskId, vId, vPos, urgency);
                    BidProposal bestBid = null;
                    for (BdiEngine engine : rescuers.values()) {
                        BidProposal bid = engine.computeBid(cfp);
                        if (!bid.isFeasible()) {
                            result.refuseCount++;
                        }
                        if (bid.isFeasible() && (bestBid == null || bid.compareTo(bestBid) < 0)) {
                            bestBid = bid;
                        }
                    }

                    if (bestBid != null) {
                        victimAssignments.put(vId, bestBid.getRescuerName());
                        rescuers.get(bestBid.getRescuerName()).getBeliefs().assignTask(taskId, vId, vPos);
                        victimAwardedTurn.put(vId, currentTurn);
                        int discTurn = victimFirstDiscoveredTurn.getOrDefault(vId, currentTurn);
                        result.sumDiscoveryToAward += (currentTurn - discTurn);
                    }
                }
            }

            // 4. Resolve Actions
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
        }

        return result;
    }

    private static Position selectReactiveMove(World.PerceptionData perc, Random rng, Position prevPos, int gridWidth, int gridHeight) {
        Position curr = perc.position;
        Set<Position> burning = new HashSet<>(perc.visibleFires);
        Set<Position> walls = new HashSet<>();
        for (Cell c : perc.visibleCells) {
            if (c.getType() == CellType.WALL) walls.add(c.getPosition());
        }

        List<Position> safeMoves = new ArrayList<>();
        for (Position n : curr.getNeighbours4(gridWidth, gridHeight)) {
            if (!burning.contains(n) && !walls.contains(n)) {
                safeMoves.add(n);
            }
        }

        if (safeMoves.isEmpty()) return curr;

        Position bestMove = safeMoves.get(0);
        double bestScore = Double.NEGATIVE_INFINITY;

        for (Position candidate : safeMoves) {
            double score = 0.0;
            int unknownCount = 0;
            for (Position cn : candidate.getNeighbours4(gridWidth, gridHeight)) {
                boolean seen = false;
                for (Cell vc : perc.visibleCells) {
                    if (vc.getPosition().equals(cn)) { seen = true; break; }
                }
                if (!seen) unknownCount++;
            }
            score += unknownCount * 2.0;

            if (prevPos != null && candidate.equals(prevPos)) {
                score -= 6.0;
            }
            score += rng.nextDouble() * 0.5;

            if (score > bestScore) {
                bestScore = score;
                bestMove = candidate;
            }
        }

        return bestMove;
    }

    @Test
    public void testExp6ActionTraceComparison() {
        int sampleSize = 50;
        long startSeed = 1001L;
        int identicalCount = 0;

        for (int i = 0; i < sampleSize; i++) {
            long seed = startSeed + i;
            GameConfig cDyn = new GameConfig();
            cDyn.setSeed(seed);
            cDyn.setStrategyMode("DYNAMIC");
            RunResult resDyn = HeadlessSimulator.runGame("Exp6", "Dynamic", cDyn);

            GameConfig cFix = new GameConfig();
            cFix.setSeed(seed);
            cFix.setStrategyMode("FIXED_RESCUE");
            RunResult resFix = HeadlessSimulator.runGame("Exp6", "Fixed", cFix);

            if (resDyn.victimsRescued == resFix.victimsRescued &&
                resDyn.finalScore == resFix.finalScore &&
                resDyn.finalTurn == resFix.finalTurn &&
                Double.compare(resDyn.exploredMapPercentage, resFix.exploredMapPercentage) == 0) {
                identicalCount++;
            }
        }
        System.out.println("=== EXP 6 ACTION TRACE IDENTICAL RUNS ===");
        System.out.printf("Identical runs out of %d: %d (%.1f%%)\n", sampleSize, identicalCount, (identicalCount * 100.0 / sampleSize));
    }

    @Test
    public void testExp3DronesExplorationAndDiscovery() {
        int sampleSize = 50;
        long startSeed = 1001L;

        double sumExploredDrones = 0;
        double sumExploredNoDrones = 0;
        double sumRescuedDrones = 0;
        double sumRescuedNoDrones = 0;

        for (int i = 0; i < sampleSize; i++) {
            long seed = startSeed + i;
            GameConfig cD = new GameConfig();
            cD.setSeed(seed);
            cD.setNumDrones(2);
            RunResult rD = HeadlessSimulator.runGame("Exp3", "WithDrones", cD);
            sumExploredDrones += rD.exploredMapPercentage;
            sumRescuedDrones += rD.victimsRescued;

            GameConfig cND = new GameConfig();
            cND.setSeed(seed);
            cND.setNumDrones(0);
            RunResult rND = HeadlessSimulator.runGame("Exp3", "NoDrones", cND);
            sumExploredNoDrones += rND.exploredMapPercentage;
            sumRescuedNoDrones += rND.victimsRescued;
        }

        System.out.println("=== EXP 3 DRONES IMPACT (50 SEEDS) ===");
        System.out.printf("WITH DRONES: Explored = %.2f%%, Rescued = %.2f\n", sumExploredDrones / sampleSize, sumRescuedDrones / sampleSize);
        System.out.printf("NO DRONES:   Explored = %.2f%%, Rescued = %.2f\n", sumExploredNoDrones / sampleSize, sumRescuedNoDrones / sampleSize);
    }
}
