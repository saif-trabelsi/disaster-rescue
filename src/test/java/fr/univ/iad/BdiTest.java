package fr.univ.iad;

import fr.univ.iad.agents.bdi.BdiEngine;
import fr.univ.iad.agents.bdi.Beliefs;
import fr.univ.iad.agents.bdi.Desire;
import fr.univ.iad.agents.bdi.Intention;
import fr.univ.iad.comm.ActionPayload;
import fr.univ.iad.comm.MessageTypes;
import fr.univ.iad.core.Cell;
import fr.univ.iad.core.CellType;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.Victim;
import fr.univ.iad.core.World.PerceptionData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class BdiTest {

    @Test
    public void testBeliefRevision() {
        Beliefs beliefs = new Beliefs("Rescuer-Test");

        Position pos = new Position(5, 5);
        List<Cell> cells = new ArrayList<>();
        cells.add(new Cell(new Position(5, 5), CellType.FREE));
        cells.add(new Cell(new Position(5, 6), CellType.WALL));
        cells.add(new Cell(new Position(0, 0), CellType.HOSPITAL));

        List<Position> fires = Collections.singletonList(new Position(6, 5));
        List<Victim> victims = Collections.singletonList(new Victim(101, new Position(5, 7)));

        PerceptionData perc = new PerceptionData("Rescuer-Test", pos, cells, victims, fires, 1, -1, 0, 0, 0, 0);
        beliefs.revise(perc);

        assertEquals(pos, beliefs.getCurrentPosition());
        assertEquals(CellType.WALL, beliefs.getKnownMap().get(new Position(5, 6)));
        assertTrue(beliefs.getKnownFireCells().contains(new Position(6, 5)));
        assertEquals(new Position(5, 7), beliefs.getKnownVictims().get(101));
        assertTrue(beliefs.getKnownHospitals().contains(new Position(0, 0)));
    }

    @Test
    public void testCautiousVsBoldReconsideration() {
        BdiEngine cautiousEngine = new BdiEngine("Rescuer-C", "CAUTIOUS", 20, 20);
        BdiEngine boldEngine = new BdiEngine("Rescuer-B", "BOLD", 20, 20);

        Position start = new Position(1, 1);
        Position goal = new Position(1, 6);

        // Assign task to both
        cautiousEngine.getBeliefs().assignTask("T1", 1, goal);
        boldEngine.getBeliefs().assignTask("T1", 1, goal);

        // Run initial step
        PerceptionData initialPerc = new PerceptionData("Rescuer-X", start,
                Collections.singletonList(new Cell(start, CellType.FREE)),
                Collections.emptyList(), Collections.emptyList(), 0, -1, 0, 0, 0, 0);

        cautiousEngine.step(initialPerc);
        boldEngine.step(initialPerc);

        assertNotNull(cautiousEngine.getCurrentIntention());
        assertNotNull(boldEngine.getCurrentIntention());

        // Now introduce fire near the planned path (e.g. at (2, 3))
        Position nearbyFire = new Position(2, 3);
        cautiousEngine.getBeliefs().updateFireFromAlert(nearbyFire);
        boldEngine.getBeliefs().updateFireFromAlert(nearbyFire);

        // Cautious policy should trigger reconsideration due to nearby fire
        assertTrue(cautiousEngine.shouldReconsiderIntention(), "Cautious engine must reconsider when fire is adjacent to path");

        // Bold policy should NOT reconsider because next step is not directly blocked
        assertFalse(boldEngine.shouldReconsiderIntention(), "Bold engine should stick to intention if next step is clear");
    }

    @Test
    public void testReturnToHospitalWhenCarrying() {
        BdiEngine engine = new BdiEngine("Rescuer-1", "CAUTIOUS", 20, 20);
        Position pos = new Position(5, 5);

        // Tell beliefs we are carrying victim #1
        PerceptionData perc = new PerceptionData("Rescuer-1", pos,
                Collections.singletonList(new Cell(new Position(0, 0), CellType.HOSPITAL)),
                Collections.emptyList(), Collections.emptyList(), 1, 1, 0, 0, 0, 0);

        ActionPayload action = engine.step(perc);
        assertNotNull(action);
        assertEquals(Desire.RETURN_TO_HOSPITAL, engine.getCurrentIntention().getDesire());
    }
}
