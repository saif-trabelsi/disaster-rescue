package fr.univ.iad.agents.bdi;

import fr.univ.iad.core.Cell;
import fr.univ.iad.core.CellType;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.Victim;
import fr.univ.iad.core.World.PerceptionData;

import java.io.Serializable;
import java.util.*;

/**
 * Belief base of a BDI Rescuer Agent.
 */
public class Beliefs implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String agentName;
    private Position currentPosition;
    private int carryingVictimId = -1;
    private int disabledTurns = 0;
    private int currentTurn = 0;

    // Environmental beliefs
    private final Map<Position, CellType> knownMap = new HashMap<>();
    private final Map<Integer, Position> knownVictims = new HashMap<>();
    private final Set<Integer> rescuedOrLostVictims = new HashSet<>();
    private final Set<Position> knownFireCells = new HashSet<>();
    private final List<Position> knownHospitals = new ArrayList<>();

    // Mission beliefs
    private String assignedTaskId = null;
    private Position assignedVictimPosition = null;
    private int assignedVictimId = -1;

    public Beliefs(String agentName) {
        this.agentName = agentName;
        // Known base hospital drop-off locations
        this.knownHospitals.add(new Position(0, 0));
        this.knownHospitals.add(new Position(19, 19));
        this.knownMap.put(new Position(0, 0), CellType.HOSPITAL);
        this.knownMap.put(new Position(19, 19), CellType.HOSPITAL);
    }

    /**
     * Revises beliefs from newly arrived perception data.
     */
    public void revise(PerceptionData perception) {
        // If we were carrying a victim and now we aren't, it was delivered!
        if (this.carryingVictimId > 0 && perception.carryingVictimId <= 0) {
            rescuedOrLostVictims.add(this.carryingVictimId);
            knownVictims.remove(this.carryingVictimId);
            clearAssignment();
        }

        this.currentPosition = perception.position;
        this.carryingVictimId = perception.carryingVictimId;
        this.disabledTurns = perception.disabledTurns;
        this.currentTurn = perception.turn;

        // Update known map cells
        for (Cell cell : perception.visibleCells) {
            knownMap.put(cell.getPosition(), cell.getType());
            if (cell.getType() == CellType.HOSPITAL && !knownHospitals.contains(cell.getPosition())) {
                knownHospitals.add(cell.getPosition());
            }
            if (cell.getType() == CellType.FIRE) {
                knownFireCells.add(cell.getPosition());
            } else if (cell.getType() == CellType.ASHES) {
                knownFireCells.remove(cell.getPosition());
            }
        }

        // Update visible fires
        for (Position f : perception.visibleFires) {
            knownFireCells.add(f);
            knownMap.put(f, CellType.FIRE);
        }

        // Update visible victims
        for (Victim v : perception.visibleVictims) {
            if (v.isRescued() || v.isLostToFire()) {
                rescuedOrLostVictims.add(v.getId());
                knownVictims.remove(v.getId());
            } else if (!v.isCarried() || v.getId() == carryingVictimId) {
                knownVictims.put(v.getId(), v.getPosition());
            }
        }

        // If assigned victim was rescued or lost, clear assignment
        if (assignedVictimId > 0 && rescuedOrLostVictims.contains(assignedVictimId)) {
            clearAssignment();
        }
    }

    public void updateFireFromAlert(Position firePos) {
        knownFireCells.add(firePos);
        knownMap.put(firePos, CellType.FIRE);
    }

    public void updateVictimFromAlert(int victimId, Position pos) {
        if (!rescuedOrLostVictims.contains(victimId)) {
            knownVictims.put(victimId, pos);
        }
    }

    public void assignTask(String taskId, int victimId, Position pos) {
        this.assignedTaskId = taskId;
        this.assignedVictimId = victimId;
        this.assignedVictimPosition = pos;
        knownVictims.put(victimId, pos);
    }

    public void clearAssignment() {
        this.assignedTaskId = null;
        this.assignedVictimId = -1;
        this.assignedVictimPosition = null;
    }

    public Position findNearestHospital() {
        if (knownHospitals.isEmpty()) {
            return new Position(0, 0); // Fallback default
        }
        Position best = knownHospitals.get(0);
        int bestDist = currentPosition.manhattanDistance(best);
        for (Position h : knownHospitals) {
            int d = currentPosition.manhattanDistance(h);
            if (d < bestDist) {
                bestDist = d;
                best = h;
            }
        }
        return best;
    }

    public Set<Position> getImpassablePositions() {
        Set<Position> impassable = new HashSet<>();
        for (Map.Entry<Position, CellType> entry : knownMap.entrySet()) {
            if (entry.getValue() == CellType.WALL || entry.getValue() == CellType.FIRE) {
                impassable.add(entry.getKey());
            }
        }
        impassable.addAll(knownFireCells);
        return impassable;
    }

    public Map<Position, Double> computeDangerCells() {
        Map<Position, Double> danger = new HashMap<>();
        for (Position fire : knownFireCells) {
            for (Position n : fire.getNeighbours4(20, 20)) {
                danger.put(n, 4.0); // Penalty for stepping directly adjacent to fire
            }
            for (Position n8 : fire.getNeighbours8(20, 20)) {
                danger.putIfAbsent(n8, 2.0);
            }
        }
        return danger;
    }

    public String getAgentName() { return agentName; }
    public Position getCurrentPosition() { return currentPosition; }
    public int getCarryingVictimId() { return carryingVictimId; }
    public boolean isCarryingVictim() { return carryingVictimId > 0; }
    public int getDisabledTurns() { return disabledTurns; }
    public boolean isDisabled() { return disabledTurns > 0; }
    public int getCurrentTurn() { return currentTurn; }
    public Map<Position, CellType> getKnownMap() { return knownMap; }
    public Map<Integer, Position> getKnownVictims() { return knownVictims; }
    public Set<Position> getKnownFireCells() { return knownFireCells; }
    public List<Position> getKnownHospitals() { return knownHospitals; }
    public String getAssignedTaskId() { return assignedTaskId; }
    public Position getAssignedVictimPosition() { return assignedVictimPosition; }
    public int getAssignedVictimId() { return assignedVictimId; }
}
