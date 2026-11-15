package fr.univ.iad.core;

import fr.univ.iad.config.GameConfig;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class CoreTest {

    @Test
    public void testPositionDistanceAndNeighbours() {
        Position p1 = new Position(2, 3);
        Position p2 = new Position(5, 7);
        assertEquals(7, p1.manhattanDistance(p2));
        assertEquals(5.0, p1.euclideanDistance(p2), 0.001);

        List<Position> neighbours = p1.getNeighbours4(10, 10);
        assertEquals(4, neighbours.size());

        Position corner = new Position(0, 0);
        assertEquals(2, corner.getNeighbours4(10, 10).size());
    }

    @Test
    public void testAStarPathfinding() {
        int width = 10;
        int height = 10;
        Position start = new Position(1, 1);
        Position goal = new Position(1, 5);

        // Put a wall at (1, 3)
        Set<Position> walls = new HashSet<>();
        walls.add(new Position(1, 3));

        List<Position> path = AStar.findPath(start, goal, width, height, walls);
        assertFalse(path.isEmpty());
        assertEquals(start, path.get(0));
        assertEquals(goal, path.get(path.size() - 1));
        assertFalse(path.contains(new Position(1, 3)), "Path must avoid wall");
    }

    @Test
    public void testFireSpreadDeterminism() {
        GameConfig config = new GameConfig();
        config.setSeed(12345L);
        config.setFireSpreadInterval(1);
        config.setFireSpreadProb(1.0); // always spread

        World world1 = new World(config);
        World world2 = new World(config);

        assertEquals(world1.getFireModel().getActiveFires().size(),
                world2.getFireModel().getActiveFires().size());

        List<Position> spread1 = world1.advanceTurn();
        List<Position> spread2 = world2.advanceTurn();

        assertEquals(spread1, spread2, "Fire spread with identical seed must be deterministic");
    }

    @Test
    public void testWorldSeededGeneration() {
        GameConfig config = new GameConfig();
        config.setSeed(999L);

        World w1 = new World(config);
        World w2 = new World(config);

        assertEquals(w1.getVictims().size(), w2.getVictims().size());
        for (int i = 0; i < w1.getVictims().size(); i++) {
            assertEquals(w1.getVictims().get(i).getPosition(), w2.getVictims().get(i).getPosition());
        }
    }
}
