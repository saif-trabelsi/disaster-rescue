package fr.univ.iad.agents.bdi;

import fr.univ.iad.comm.ActionPayload;
import fr.univ.iad.comm.BidProposal;
import fr.univ.iad.comm.MessageTypes;
import fr.univ.iad.comm.RescueTaskCfp;
import fr.univ.iad.core.AStar;
import fr.univ.iad.core.CellType;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.World.PerceptionData;

import java.io.Serializable;
import java.util.*;

/**
 * BDI Reasoning Engine for RescuerAgent.
 * Implements the standard BDI cycle with explicit, configurable reconsideration policy.
 */
public class BdiEngine implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum ReconsiderationPolicy {
        CAUTIOUS,
        BOLD
    }

    private final Beliefs beliefs;
    private final ReconsiderationPolicy policy;
    private Intention currentIntention = null;
    private final int gridWidth;
    private final int gridHeight;
    private final Random random = new Random();
    private Position frontierBias = null;

    public void setFrontierBias(Position bias) {
        this.frontierBias = bias;
    }

    public Position getFrontierBias() {
        return frontierBias;
    }

    public BdiEngine(String agentName, String policyName, int gridWidth, int gridHeight) {
        this.beliefs = new Beliefs(agentName);
        this.policy = "BOLD".equalsIgnoreCase(policyName) ? ReconsiderationPolicy.BOLD : ReconsiderationPolicy.CAUTIOUS;
        this.gridWidth = gridWidth;
        this.gridHeight = gridHeight;
    }

    /**
     * Executes one complete BDI cycle for the turn and returns the decided action.
     */
    public ActionPayload step(PerceptionData perception) {
        // Phase 1 & 2: Perceive & Revise Beliefs
        beliefs.revise(perception);

        if (beliefs.isDisabled()) {
            return new ActionPayload(beliefs.getAgentName(), MessageTypes.ACTION_IDLE, beliefs.getCurrentPosition(), perception.turn);
        }

        // Check if an immediate pickup or drop is required at current cell
        Position currentPos = beliefs.getCurrentPosition();

        // If carrying victim and at hospital -> DROP
        if (beliefs.isCarryingVictim()) {
            CellType currentCellType = beliefs.getKnownMap().get(currentPos);
            if (currentCellType == CellType.HOSPITAL) {
                int deliveredId = beliefs.getCarryingVictimId();
                beliefs.getKnownVictims().remove(deliveredId);
                beliefs.clearAssignment();
                currentIntention = null;
                return new ActionPayload(beliefs.getAgentName(), MessageTypes.ACTION_DROP, currentPos, perception.turn);
            }
        }

        // If at victim location and not carrying -> PICKUP
        if (!beliefs.isCarryingVictim()) {
            Integer targetVictimId = null;
            if (beliefs.getAssignedVictimPosition() != null && beliefs.getAssignedVictimPosition().equals(currentPos)) {
                targetVictimId = beliefs.getAssignedVictimId();
            } else {
                for (Map.Entry<Integer, Position> entry : beliefs.getKnownVictims().entrySet()) {
                    if (entry.getValue().equals(currentPos)) {
                        targetVictimId = entry.getKey();
                        break;
                    }
                }
            }

            if (targetVictimId != null) {
                return new ActionPayload(beliefs.getAgentName(), MessageTypes.ACTION_PICKUP, currentPos, perception.turn);
            }
        }

        // Phase 3: Intention Reconsideration
        boolean shouldReconsider = shouldReconsiderIntention();
        if (shouldReconsider || currentIntention == null || currentIntention.isCompleted(currentPos)) {
            // Phase 4: Generate Options (Desires)
            List<Desire> options = generateOptions();

            // Phase 5: Filter
            Desire chosenDesire = filter(options);

            // Phase 6: Commit to Intention
            currentIntention = commitIntention(chosenDesire);
        }

        // Phase 7: Execute ONE plan step
        return executePlanStep(perception.turn);
    }

    /**
     * Reconsideration policy evaluation (Cautious vs Bold).
     */
    public boolean shouldReconsiderIntention() {
        if (currentIntention == null) return true;

        Position currentPos = beliefs.getCurrentPosition();

        // In both policies: if next step is blocked by wall or fire -> must reconsider
        Position nextStep = currentIntention.getNextStep();
        if (nextStep != null) {
            Set<Position> impassable = beliefs.getImpassablePositions();
            if (impassable.contains(nextStep)) {
                return true; // Path blocked!
            }
        }

        // If carrying victim but intention is NOT to return to hospital -> must reconsider
        if (beliefs.isCarryingVictim() && currentIntention.getDesire() != Desire.RETURN_TO_HOSPITAL) {
            return true;
        }

        // If assigned task changed or assigned while exploring
        if (beliefs.getAssignedVictimPosition() != null && currentIntention.getDesire() == Desire.EXPLORE_IDLE) {
            return true;
        }

        if (policy == ReconsiderationPolicy.BOLD) {
            // BOLD: stick to plan unless path is strictly blocked or goal achieved
            return false;
        } else {
            // CAUTIOUS: check if fire is on path or within 1 tile of path
            List<Position> remainingPlan = currentIntention.getPlan();
            int startIndex = currentIntention.getStepIndex();
            for (int i = startIndex; i < remainingPlan.size(); i++) {
                Position p = remainingPlan.get(i);
                if (beliefs.getKnownFireCells().contains(p)) {
                    return true;
                }
                for (Position fire : beliefs.getKnownFireCells()) {
                    if (p.manhattanDistance(fire) <= 1) {
                        return true; // Fire creeping too close
                    }
                }
            }
            return false;
        }
    }

    private List<Desire> generateOptions() {
        List<Desire> options = new ArrayList<>();

        // Danger avoidance
        if (beliefs.getKnownFireCells().contains(beliefs.getCurrentPosition())) {
            options.add(Desire.AVOID_DANGER);
        }

        // Return to hospital if carrying victim
        if (beliefs.isCarryingVictim()) {
            options.add(Desire.RETURN_TO_HOSPITAL);
            return options; // Overrides all other tasks
        }

        // Rescue assigned victim (from Contract Net)
        if (beliefs.getAssignedVictimPosition() != null) {
            options.add(Desire.RESCUE_ASSIGNED_VICTIM);
        }

        // Autonomous rescue (if no assigned task but known victims exist)
        if (!beliefs.getKnownVictims().isEmpty()) {
            options.add(Desire.RESCUE_AUTONOMOUS_VICTIM);
        }

        // Exploration when idle
        options.add(Desire.EXPLORE_IDLE);

        return options;
    }

    private Desire filter(List<Desire> options) {
        // Priority order: AVOID_DANGER > RETURN_TO_HOSPITAL > RESCUE_ASSIGNED_VICTIM > RESCUE_AUTONOMOUS > EXPLORE
        if (options.contains(Desire.AVOID_DANGER)) return Desire.AVOID_DANGER;
        if (options.contains(Desire.RETURN_TO_HOSPITAL)) return Desire.RETURN_TO_HOSPITAL;
        if (options.contains(Desire.RESCUE_ASSIGNED_VICTIM)) return Desire.RESCUE_ASSIGNED_VICTIM;
        if (options.contains(Desire.RESCUE_AUTONOMOUS_VICTIM)) return Desire.RESCUE_AUTONOMOUS_VICTIM;
        return Desire.EXPLORE_IDLE;
    }

    private Intention commitIntention(Desire desire) {
        Position currentPos = beliefs.getCurrentPosition();
        Set<Position> impassable = beliefs.getImpassablePositions();
        Map<Position, Double> danger = beliefs.computeDangerCells();

        Position target = null;
        int victimId = -1;

        if (desire == Desire.RETURN_TO_HOSPITAL) {
            target = beliefs.findNearestHospital();
        } else if (desire == Desire.RESCUE_ASSIGNED_VICTIM) {
            target = beliefs.getAssignedVictimPosition();
            victimId = beliefs.getAssignedVictimId();
        } else if (desire == Desire.RESCUE_AUTONOMOUS_VICTIM) {
            // Find closest available known victim
            Position bestPos = null;
            int bestDist = Integer.MAX_VALUE;
            for (Map.Entry<Integer, Position> entry : beliefs.getKnownVictims().entrySet()) {
                int d = currentPos.manhattanDistance(entry.getValue());
                if (d < bestDist && !impassable.contains(entry.getValue())) {
                    bestDist = d;
                    bestPos = entry.getValue();
                    victimId = entry.getKey();
                }
            }
            target = bestPos;
        } else if (desire == Desire.AVOID_DANGER) {
            for (Position n : currentPos.getNeighbours4(gridWidth, gridHeight)) {
                if (!impassable.contains(n)) {
                    target = n;
                    break;
                }
            }
        }

        if (target == null || desire == Desire.EXPLORE_IDLE) {
            target = findExplorationTarget(currentPos, impassable);
            desire = Desire.EXPLORE_IDLE;
        }

        if (target != null) {
            List<Position> path = AStar.findPath(currentPos, target, gridWidth, gridHeight, impassable, danger);
            if (!path.isEmpty()) {
                if (path.get(0).equals(currentPos) && path.size() > 1) {
                    path = new ArrayList<>(path.subList(1, path.size()));
                }
                return new Intention(desire, target, victimId, path);
            }
        }

        return null;
    }

    /**
     * Frontier exploration: finds the nearest traversable cell that borders unknown territory.
     */
    private Position findExplorationTarget(Position current, Set<Position> impassable) {
        Queue<Position> queue = new ArrayDeque<>();
        Set<Position> visited = new HashSet<>();
        queue.add(current);
        visited.add(current);

        Position bestFrontier = null;

        while (!queue.isEmpty()) {
            Position curr = queue.poll();

            // Check if curr is adjacent to an unknown cell
            boolean bordersUnknown = false;
            for (Position n : curr.getNeighbours4(gridWidth, gridHeight)) {
                if (!beliefs.getKnownMap().containsKey(n)) {
                    bordersUnknown = true;
                    break;
                }
            }

            if (bordersUnknown && !curr.equals(current) && !impassable.contains(curr)) {
                if (frontierBias == null) {
                    return curr;
                }
                if (bestFrontier == null || curr.manhattanDistance(frontierBias) < bestFrontier.manhattanDistance(frontierBias)) {
                    bestFrontier = curr;
                }
                if (visited.size() > 40 && bestFrontier != null) {
                    return bestFrontier;
                }
            }

            for (Position next : curr.getNeighbours4(gridWidth, gridHeight)) {
                if (!visited.contains(next) && !impassable.contains(next)) {
                    visited.add(next);
                    queue.add(next);
                }
            }
        }

        if (bestFrontier != null) {
            return bestFrontier;
        }

        // Fallback: pick any safe neighbour
        for (Position n : current.getNeighbours4(gridWidth, gridHeight)) {
            if (!impassable.contains(n)) {
                return n;
            }
        }
        return current;
    }

    private ActionPayload executePlanStep(int turn) {
        if (currentIntention != null && currentIntention.hasNextStep()) {
            Position nextMove = currentIntention.getNextStep();
            currentIntention.advanceStep();
            return new ActionPayload(beliefs.getAgentName(), MessageTypes.ACTION_MOVE, nextMove, turn);
        }

        // If standing at victim, pickup
        Position currentPos = beliefs.getCurrentPosition();
        if (!beliefs.isCarryingVictim() && beliefs.getKnownVictims().containsValue(currentPos)) {
            return new ActionPayload(beliefs.getAgentName(), MessageTypes.ACTION_PICKUP, currentPos, turn);
        }

        // Fallback safe move or IDLE
        for (Position n : currentPos.getNeighbours4(gridWidth, gridHeight)) {
            if (!beliefs.getImpassablePositions().contains(n)) {
                return new ActionPayload(beliefs.getAgentName(), MessageTypes.ACTION_MOVE, n, turn);
            }
        }

        return new ActionPayload(beliefs.getAgentName(), MessageTypes.ACTION_IDLE, currentPos, turn);
    }

    /**
     * Computes a bid for a Contract Net CFP.
     * Cost = path distance + fire danger penalty along path.
     * Rescuers already assigned to an active task return infeasible bids so other rescuers can act.
     */
    public BidProposal computeBid(RescueTaskCfp cfp) {
        if (beliefs.isDisabled() || beliefs.isCarryingVictim() || beliefs.getAssignedTaskId() != null) {
            return new BidProposal(cfp.getTaskId(), beliefs.getAgentName(), Double.MAX_VALUE, 9999, false);
        }

        Position start = beliefs.getCurrentPosition();
        Position goal = cfp.getVictimPosition();
        Set<Position> impassable = beliefs.getImpassablePositions();
        Map<Position, Double> danger = beliefs.computeDangerCells();

        List<Position> path = AStar.findPath(start, goal, gridWidth, gridHeight, impassable, danger);
        if (path.isEmpty()) {
            return new BidProposal(cfp.getTaskId(), beliefs.getAgentName(), Double.MAX_VALUE, 9999, false);
        }

        double cost = path.size();
        for (Position p : path) {
            if (danger.containsKey(p)) {
                cost += danger.get(p) * 2.0;
            }
        }

        Position hospital = beliefs.findNearestHospital();
        List<Position> returnPath = AStar.findPath(goal, hospital, gridWidth, gridHeight, impassable, danger);
        int totalTurns = path.size() + (returnPath.isEmpty() ? goal.manhattanDistance(hospital) : returnPath.size());

        return new BidProposal(cfp.getTaskId(), beliefs.getAgentName(), cost, totalTurns, true);
    }

    public Beliefs getBeliefs() { return beliefs; }
    public Intention getCurrentIntention() { return currentIntention; }
    public ReconsiderationPolicy getPolicy() { return policy; }
}
