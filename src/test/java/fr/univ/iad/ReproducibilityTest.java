package fr.univ.iad;

import fr.univ.iad.config.GameConfig;
import fr.univ.iad.experiments.HeadlessSimulator;
import fr.univ.iad.experiments.RunResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class ReproducibilityTest {

    @Test
    public void testSimulationExactReproducibility() {
        GameConfig config1 = new GameConfig();
        config1.setSeed(88888L);
        config1.setHeadless(true);
        config1.setCommunicationEnabled(true);
        config1.setNumRescuers(3);
        config1.setNumDrones(2);

        GameConfig config2 = config1.clone();

        RunResult run1 = HeadlessSimulator.runGame("Test", "Config1", config1);
        RunResult run2 = HeadlessSimulator.runGame("Test", "Config2", config2);

        assertEquals(run1.victimsRescued, run2.victimsRescued, "Victims rescued must be identical");
        assertEquals(run1.victimsLost, run2.victimsLost, "Victims lost must be identical");
        assertEquals(run1.finalScore, run2.finalScore, "Final score must be identical");
        assertEquals(run1.finalTurn, run2.finalTurn, "Final turn must be identical");
        assertEquals(run1.averageRescueTime, run2.averageRescueTime, 0.001, "Average rescue time must be identical");
        assertEquals(run1.exploredMapPercentage, run2.exploredMapPercentage, 0.001, "Explored % must be identical");
        assertEquals(run1.rescuersDisabledCount, run2.rescuersDisabledCount, "Disabled rescuers must be identical");
        assertEquals(run1.messagesSent, run2.messagesSent, "Total messages sent must be identical");
    }
}
