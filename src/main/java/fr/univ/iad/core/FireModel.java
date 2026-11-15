package fr.univ.iad.core;

import java.io.Serializable;
import java.util.*;

/**
 * Deterministic fire spread model driven by a seeded pseudo-random generator.
 * Fires spread to adjacent FREE cells with a configurable probability and turn to
 * walkable, safe ASHES after a configurable burn duration (fireBurnDuration).
 * Ashes cannot reignite.
 */
public class FireModel implements Serializable {
    private static final long serialVersionUID = 1L;

    private final Set<Position> activeFires = new HashSet<>();
    private final Set<Position> ashes = new HashSet<>();
    private final Map<Position, Integer> fireStartTurn = new HashMap<>();
    private final Random random;
    private final double spreadProbability;

    public FireModel(long seed, double spreadProbability) {
        this.random = new Random(seed);
        this.spreadProbability = spreadProbability;
    }

    public void addFire(Position pos, int currentTurn) {
        if (!ashes.contains(pos)) {
            activeFires.add(pos);
            fireStartTurn.putIfAbsent(pos, currentTurn);
        }
    }

    public boolean isFire(Position pos) {
        return activeFires.contains(pos);
    }

    public boolean isAshes(Position pos) {
        return ashes.contains(pos);
    }

    public Set<Position> getActiveFires() {
        return Collections.unmodifiableSet(activeFires);
    }

    public Set<Position> getAshes() {
        return Collections.unmodifiableSet(ashes);
    }

    public int getFireAge(Position pos, int currentTurn) {
        Integer start = fireStartTurn.get(pos);
        if (start == null) return 0;
        return currentTurn - start;
    }

    public List<Position> spread(int width, int height, Cell[][] grid, int currentTurn) {
        return spread(width, height, grid, currentTurn, 12);
    }

    /**
     * Advances fire simulation by:
     * 1. Extinguishing fires older than fireBurnDuration into non-reigniting ASHES.
     * 2. For each active fire, testing spread to each FREE 4-neighbour with probability spreadProbability.
     *
     * @param width grid width
     * @param height grid height
     * @param grid matrix of cells
     * @param currentTurn current simulation turn
     * @param burnDuration turns a fire stays active before turning to ashes
     * @return list of newly ignited cell positions
     */
    public List<Position> spread(int width, int height, Cell[][] grid, int currentTurn, int burnDuration) {
        // Step 1: Check for burn out to ASHES
        List<Position> currentFiresList = new ArrayList<>(activeFires);
        Collections.sort(currentFiresList);

        for (Position firePos : currentFiresList) {
            int age = currentTurn - fireStartTurn.getOrDefault(firePos, currentTurn);
            if (age >= burnDuration) {
                activeFires.remove(firePos);
                ashes.add(firePos);
                grid[firePos.getX()][firePos.getY()].setType(CellType.ASHES);
            }
        }

        // Step 2: Spread from remaining active fires
        List<Position> newIgnitions = new ArrayList<>();
        List<Position> spreadingFires = new ArrayList<>(activeFires);
        Collections.sort(spreadingFires);

        for (Position firePos : spreadingFires) {
            List<Position> neighbours = firePos.getNeighbours4(width, height);
            Collections.sort(neighbours);

            for (Position neighbour : neighbours) {
                if (!activeFires.contains(neighbour) && !ashes.contains(neighbour)) {
                    Cell cell = grid[neighbour.getX()][neighbour.getY()];
                    if (cell.getType() == CellType.FREE) {
                        if (random.nextDouble() < spreadProbability) {
                            if (!newIgnitions.contains(neighbour)) {
                                newIgnitions.add(neighbour);
                            }
                        }
                    }
                }
            }
        }

        // Step 3: Apply new ignitions
        Collections.sort(newIgnitions);
        for (Position p : newIgnitions) {
            addFire(p, currentTurn);
            grid[p.getX()][p.getY()].setType(CellType.FIRE);
        }

        return newIgnitions;
    }
}
