package fr.univ.iad.core;

import fr.univ.iad.config.GameConfig;

import java.io.Serializable;
import java.util.*;

/**
 * World holds the ground truth simulation state.
 * Fully deterministic when given a seed.
 */
public class World implements Serializable {
    private static final long serialVersionUID = 1L;

    private final GameConfig config;
    private final int width;
    private final int height;
    private final Cell[][] grid;
    private final List<Victim> victims = new ArrayList<>();
    private final FireModel fireModel;

    // Agent states (keyed by agent local name)
    private final Map<String, Position> agentPositions = new LinkedHashMap<>();
    private final Map<String, Integer> agentDisabledTurns = new LinkedHashMap<>();
    private final Map<String, Integer> agentCarryingVictimId = new LinkedHashMap<>();
    private final Map<String, String> agentRoles = new LinkedHashMap<>();

    private int currentTurn = 0;
    private int score = 0;
    private int victimsRescued = 0;
    private int victimsLost = 0;
    private boolean gameOver = false;

    public World(GameConfig config) {
        this.config = config.clone();
        this.width = config.getGridWidth();
        this.height = config.getGridHeight();
        this.grid = new Cell[width][height];
        this.fireModel = new FireModel(config.getSeed(), config.getFireSpreadProb());

        initializeGrid();
    }

    private void initializeStaticDemoGrid() {
        victims.clear();
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                grid[x][y] = new Cell(new Position(x, y), CellType.FREE);
            }
        }
        for (Position h : config.getHospitalPositions()) {
            if (isValid(h)) {
                grid[h.getX()][h.getY()].setType(CellType.HOSPITAL);
            }
        }
        int[][] walls = {{4, 4}, {4, 5}, {9, 10}, {10, 9}, {13, 14}};
        for (int[] w : walls) {
            if (isValid(new Position(w[0], w[1]))) {
                grid[w[0]][w[1]].setType(CellType.WALL);
            }
        }
        List<Position> fires = Arrays.asList(new Position(6, 3), new Position(16, 4));
        for (Position f : fires) {
            if (isValid(f)) {
                grid[f.getX()][f.getY()].setType(CellType.FIRE);
                fireModel.addFire(f, 0);
            }
        }

        victims.add(new Victim(1, new Position(5, 3)));
        victims.add(new Victim(2, new Position(14, 15)));
        victims.add(new Victim(3, new Position(10, 10)));
    }

    private void initializeGrid() {
        long seed = config.getSeed();
        if (seed == 9999L && width >= 20 && height >= 20) {
            initializeStaticDemoGrid();
            return;
        }
        boolean validLayout = false;
        int seedOffset = 0;

        while (!validLayout && seedOffset < 100) {
            victims.clear();
            Random rng = new Random(seed + seedOffset * 31337L);

            // Initialize all cells as FREE
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    grid[x][y] = new Cell(new Position(x, y), CellType.FREE);
                }
            }

            // Set hospital cells
            Set<Position> hospitalSet = new HashSet<>(config.getHospitalPositions());
            for (Position h : hospitalSet) {
                if (isValid(h)) {
                    grid[h.getX()][h.getY()].setType(CellType.HOSPITAL);
                }
            }

            // Generate walls/rubble (avoiding hospitals and their immediate neighbours)
            int totalCells = width * height;
            int wallCount = (int) (totalCells * config.getWallRatio());
            int placedWalls = 0;
            int attempts = 0;
            while (placedWalls < wallCount && attempts < totalCells * 10) {
                attempts++;
                int x = rng.nextInt(width);
                int y = rng.nextInt(height);
                Position p = new Position(x, y);

                if (grid[x][y].getType() == CellType.FREE && !isNearHospital(p, hospitalSet)) {
                    grid[x][y].setType(CellType.WALL);
                    placedWalls++;
                }
            }

            // Place initial fires on FREE cells away from hospitals (min dist 3)
            List<Position> initialFiresList = new ArrayList<>();
            int placedFires = 0;
            attempts = 0;
            while (placedFires < config.getInitialFires() && attempts < totalCells * 10) {
                attempts++;
                int x = rng.nextInt(width);
                int y = rng.nextInt(height);
                Position p = new Position(x, y);

                if (grid[x][y].getType() == CellType.FREE && !isNearHospital(p, hospitalSet)) {
                    grid[x][y].setType(CellType.FIRE);
                    fireModel.addFire(p, 0);
                    initialFiresList.add(p);
                    placedFires++;
                }
            }

            // Place victims on FREE cells away from hospitals and NEVER adjacent to initial fire
            int placedVictims = 0;
            attempts = 0;
            while (placedVictims < config.getNumVictims() && attempts < totalCells * 10) {
                attempts++;
                int x = rng.nextInt(width);
                int y = rng.nextInt(height);
                Position p = new Position(x, y);

                if (grid[x][y].getType() == CellType.FREE && !hasVictimAt(p) && !isNearHospital(p, hospitalSet)) {
                    boolean adjacentToFire = false;
                    for (Position fp : initialFiresList) {
                        if (p.manhattanDistance(fp) <= 1) {
                            adjacentToFire = true;
                            break;
                        }
                    }
                    if (!adjacentToFire) {
                        victims.add(new Victim(placedVictims + 1, p));
                        placedVictims++;
                    }
                }
            }

            // BFS Verification: Guarantee all victims are reachable from at least one hospital
            validLayout = (placedVictims == config.getNumVictims()) && verifyAllVictimsReachable(hospitalSet);
            if (!validLayout) {
                seedOffset++;
            }
        }

        // Initial threat evaluation
        updateThreatenedVictims();
    }

    private boolean verifyAllVictimsReachable(Set<Position> hospitalSet) {
        if (hospitalSet.isEmpty() || victims.isEmpty()) return true;

        Queue<Position> queue = new ArrayDeque<>(hospitalSet);
        Set<Position> visited = new HashSet<>(hospitalSet);

        while (!queue.isEmpty()) {
            Position curr = queue.poll();
            for (Position next : curr.getNeighbours4(width, height)) {
                if (!visited.contains(next)) {
                    Cell c = grid[next.getX()][next.getY()];
                    // Traversable cells ignoring initial fire for reachability graph
                    if (c.getType() != CellType.WALL) {
                        visited.add(next);
                        queue.add(next);
                    }
                }
            }
        }

        for (Victim v : victims) {
            if (!visited.contains(v.getPosition())) {
                return false; // Found unreachable victim
            }
        }
        return true;
    }

    private void updateThreatenedVictims() {
        for (Victim v : victims) {
            if (v.isRescued() || v.isLostToFire() || v.isCarried()) {
                v.setThreatened(false);
                continue;
            }
            boolean threat = false;
            for (Position n : v.getPosition().getNeighbours4(width, height)) {
                if (grid[n.getX()][n.getY()].getType() == CellType.FIRE) {
                    threat = true;
                    break;
                }
            }
            v.setThreatened(threat);
        }
    }

    private boolean isNearHospital(Position p, Set<Position> hospitals) {
        for (Position h : hospitals) {
            if (p.manhattanDistance(h) <= 2) {
                return true;
            }
        }
        return false;
    }

    public boolean isValid(Position p) {
        return p != null && p.getX() >= 0 && p.getX() < width && p.getY() >= 0 && p.getY() < height;
    }

    public boolean hasVictimAt(Position p) {
        for (Victim v : victims) {
            if (v.getPosition().equals(p) && !v.isCarried() && !v.isRescued() && !v.isLostToFire()) {
                return true;
            }
        }
        return false;
    }

    public Victim getVictimAt(Position p) {
        for (Victim v : victims) {
            if (v.getPosition().equals(p) && !v.isCarried() && !v.isRescued() && !v.isLostToFire()) {
                return v;
            }
        }
        return null;
    }

    public void registerAgent(String agentName, String role, Position startPos) {
        agentPositions.put(agentName, startPos);
        agentDisabledTurns.put(agentName, 0);
        agentCarryingVictimId.put(agentName, -1);
        agentRoles.put(agentName, role);
    }

    /**
     * Computes the perception of an agent within its vision radius.
     */
    public PerceptionData computePerception(String agentName) {
        Position pos = agentPositions.get(agentName);
        if (pos == null) return null;

        int radius = config.getVisionRadius();
        List<Cell> visibleCells = new ArrayList<>();
        List<Victim> visibleVictims = new ArrayList<>();
        List<Position> visibleFires = new ArrayList<>();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                int nx = pos.getX() + dx;
                int ny = pos.getY() + dy;
                if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                    Position p = new Position(nx, ny);
                    Cell c = grid[nx][ny];
                    visibleCells.add(new Cell(p, c.getType()));

                    if (c.getType() == CellType.FIRE) {
                        visibleFires.add(p);
                    }

                    Victim v = getVictimAt(p);
                    if (v != null) {
                        v.setDiscovered(true, currentTurn);
                        visibleVictims.add(v);
                    }
                }
            }
        }

        int carryingId = agentCarryingVictimId.getOrDefault(agentName, -1);
        int disabledRemaining = agentDisabledTurns.getOrDefault(agentName, 0);

        return new PerceptionData(agentName, pos, visibleCells, visibleVictims, visibleFires,
                currentTurn, carryingId, disabledRemaining, score, victimsRescued, victimsLost);
    }

    /**
     * Resolves an agent's intended action.
     * Actions: MOVE, PICKUP, DROP, IDLE.
     */
    public boolean executeAgentAction(String agentName, String actionType, Position targetPos) {
        int disabled = agentDisabledTurns.getOrDefault(agentName, 0);
        if (disabled > 0) {
            agentDisabledTurns.put(agentName, disabled - 1);
            return false; // agent is immobilized
        }

        Position currentPos = agentPositions.get(agentName);
        if (currentPos == null) return false;

        if ("MOVE".equalsIgnoreCase(actionType) && targetPos != null) {
            if (isValid(targetPos) && currentPos.manhattanDistance(targetPos) <= 1) {
                Cell destCell = grid[targetPos.getX()][targetPos.getY()];
                if (destCell.getType() != CellType.WALL) {
                    agentPositions.put(agentName, targetPos);
                    int carriedId = agentCarryingVictimId.getOrDefault(agentName, -1);
                    if (carriedId > 0) {
                        Victim v = getVictimById(carriedId);
                        if (v != null) {
                            v.setPosition(targetPos);
                        }
                    }

                    // Check if agent walked into FIRE
                    if (destCell.getType() == CellType.FIRE) {
                        handleAgentEnteredFire(agentName, targetPos);
                    }
                    return true;
                }
            }
        } else if ("PICKUP".equalsIgnoreCase(actionType)) {
            int carryingId = agentCarryingVictimId.getOrDefault(agentName, -1);
            if (carryingId <= 0) {
                Victim v = getVictimAt(currentPos);
                if (v != null && v.isAvailableForRescue()) {
                    v.setCarried(true, agentName);
                    agentCarryingVictimId.put(agentName, v.getId());
                    updateThreatenedVictims();
                    return true;
                }
            }
        } else if ("DROP".equalsIgnoreCase(actionType)) {
            int carryingId = agentCarryingVictimId.getOrDefault(agentName, -1);
            if (carryingId > 0) {
                Victim v = getVictimById(carryingId);
                if (v != null) {
                    v.setCarried(false, null);
                    v.setPosition(currentPos);
                    agentCarryingVictimId.put(agentName, -1);

                    // Check if dropped at hospital!
                    if (grid[currentPos.getX()][currentPos.getY()].getType() == CellType.HOSPITAL) {
                        v.setRescued(true, currentTurn);
                        victimsRescued++;
                        // Score calculation: 100 points per victim + speed bonus
                        int speedBonus = Math.max(0, (config.getMaxTurns() - currentTurn) * 2);
                        score += (100 + speedBonus);
                    }
                    updateThreatenedVictims();
                    return true;
                }
            }
        }

        return false;
    }

    private void handleAgentEnteredFire(String agentName, Position pos) {
        agentDisabledTurns.put(agentName, config.getDisabledDuration());
        int carriedId = agentCarryingVictimId.getOrDefault(agentName, -1);
        if (carriedId > 0) {
            Victim v = getVictimById(carriedId);
            if (v != null) {
                v.setCarried(false, null);
                v.setPosition(pos);
                // Dropped on fire! Victim is lost
                v.setLostToFire(true);
                victimsLost++;
            }
            agentCarryingVictimId.put(agentName, -1);
        }
    }

    /**
     * Steps the environment turn: spreads fire, updates victims and score.
     */
    public List<Position> advanceTurn() {
        currentTurn++;

        List<Position> newFires = Collections.emptyList();
        // Fire spread every N turns
        if (currentTurn % config.getFireSpreadInterval() == 0) {
            newFires = fireModel.spread(width, height, grid, currentTurn, config.getFireBurnDuration());

            // Check if spreading fire engulfed any unrescued, uncarried victims
            for (Position firePos : newFires) {
                Victim v = getVictimAt(firePos);
                if (v != null && !v.isCarried() && !v.isRescued() && !v.isLostToFire()) {
                    v.setLostToFire(true);
                    victimsLost++;
                }

                // Check if fire engulfed an agent
                for (Map.Entry<String, Position> entry : agentPositions.entrySet()) {
                    if (entry.getValue().equals(firePos)) {
                        handleAgentEnteredFire(entry.getKey(), firePos);
                    }
                }
            }
        }

        // Update threatened status of victims
        updateThreatenedVictims();

        // Check game over
        if (currentTurn >= config.getMaxTurns() || (victimsRescued + victimsLost >= victims.size())) {
            gameOver = true;
        }

        return newFires;
    }

    public Victim getVictimById(int id) {
        for (Victim v : victims) {
            if (v.getId() == id) return v;
        }
        return null;
    }

    public GameConfig getConfig() { return config; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public Cell[][] getGrid() { return grid; }
    public List<Victim> getVictims() { return Collections.unmodifiableList(victims); }
    public FireModel getFireModel() { return fireModel; }
    public Map<String, Position> getAgentPositions() { return Collections.unmodifiableMap(agentPositions); }
    public Map<String, Integer> getAgentDisabledTurns() { return Collections.unmodifiableMap(agentDisabledTurns); }
    public Map<String, Integer> getAgentCarryingVictimId() { return Collections.unmodifiableMap(agentCarryingVictimId); }
    public Map<String, String> getAgentRoles() { return Collections.unmodifiableMap(agentRoles); }
    public int getCurrentTurn() { return currentTurn; }
    public int getScore() { return score; }
    public int getVictimsRescued() { return victimsRescued; }
    public int getVictimsLost() { return victimsLost; }
    public boolean isGameOver() { return gameOver; }

    public double getExplorationPercentage(Set<Position> knownPositions) {
        if (knownPositions == null || knownPositions.isEmpty()) return 0.0;
        int total = width * height;
        return (knownPositions.size() * 100.0) / total;
    }

    /**
     * Perception data object sent to an agent.
     */
    public static class PerceptionData implements Serializable {
        private static final long serialVersionUID = 1L;

        public final String agentName;
        public final Position position;
        public final List<Cell> visibleCells;
        public final List<Victim> visibleVictims;
        public final List<Position> visibleFires;
        public final int turn;
        public final int carryingVictimId;
        public final int disabledTurns;
        public final int currentScore;
        public final int victimsRescued;
        public final int victimsLost;

        public PerceptionData(String agentName, Position position, List<Cell> visibleCells,
                              List<Victim> visibleVictims, List<Position> visibleFires,
                              int turn, int carryingVictimId, int disabledTurns,
                              int currentScore, int victimsRescued, int victimsLost) {
            this.agentName = agentName;
            this.position = position;
            this.visibleCells = visibleCells;
            this.visibleVictims = visibleVictims;
            this.visibleFires = visibleFires;
            this.turn = turn;
            this.carryingVictimId = carryingVictimId;
            this.disabledTurns = disabledTurns;
            this.currentScore = currentScore;
            this.victimsRescued = victimsRescued;
            this.victimsLost = victimsLost;
        }
    }
}
