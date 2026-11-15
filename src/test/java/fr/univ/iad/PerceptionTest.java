package fr.univ.iad;

import fr.univ.iad.config.GameConfig;
import fr.univ.iad.core.Cell;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.Victim;
import fr.univ.iad.core.World;
import fr.univ.iad.core.World.PerceptionData;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class PerceptionTest {

    @Test
    public void testPerceptionRadius() {
        GameConfig config = new GameConfig();
        config.setSeed(555L);
        config.setVisionRadius(2);

        World world = new World(config);
        Position agentPos = new Position(10, 10);
        world.registerAgent("TestAgent", "RESCUER", agentPos);

        PerceptionData perc = world.computePerception("TestAgent");
        assertNotNull(perc);
        assertEquals(agentPos, perc.position);

        // Within radius 2: 5x5 window = 25 cells max
        assertEquals(25, perc.visibleCells.size());

        for (Cell c : perc.visibleCells) {
            int dx = Math.abs(c.getPosition().getX() - agentPos.getX());
            int dy = Math.abs(c.getPosition().getY() - agentPos.getY());
            assertTrue(dx <= 2 && dy <= 2, "Cell must be within vision radius 2");
        }
    }

    @Test
    public void testVictimDiscoveryUnderPerception() {
        GameConfig config = new GameConfig();
        config.setSeed(777L);
        config.setVisionRadius(2);

        World world = new World(config);
        if (!world.getVictims().isEmpty()) {
            Victim target = world.getVictims().get(0);
            Position vPos = target.getPosition();

            // Place an agent right next to victim (dist 1)
            world.registerAgent("Observer", "DRONE", new Position(vPos.getX(), Math.max(0, vPos.getY() - 1)));
            PerceptionData perc = world.computePerception("Observer");

            assertTrue(perc.visibleVictims.stream().anyMatch(v -> v.getId() == target.getId()),
                    "Victim within vision radius must be perceived and discovered");
            assertTrue(target.isDiscovered(), "Victim flag isDiscovered must be set");
        }
    }
}
