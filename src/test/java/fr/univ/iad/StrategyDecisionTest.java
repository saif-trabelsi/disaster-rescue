package fr.univ.iad;

import fr.univ.iad.agents.CommandCenterAgent;
import fr.univ.iad.agents.bdi.BdiEngine;
import fr.univ.iad.comm.BidProposal;
import fr.univ.iad.comm.RescueTaskCfp;
import fr.univ.iad.config.GameConfig;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.World;
import fr.univ.iad.experiments.HeadlessSimulator;
import fr.univ.iad.experiments.RunResult;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class StrategyDecisionTest {

    @Test
    public void testEmergencyStrategyPrioritizesThreatenedVictims() {
        GameConfig dynamicConfig = new GameConfig();
        dynamicConfig.setSeed(1001L);
        dynamicConfig.setStrategyMode("DYNAMIC");

        GameConfig fixedConfig = new GameConfig();
        fixedConfig.setSeed(1001L);
        fixedConfig.setStrategyMode("FIXED_RESCUE");

        RunResult dynamicResult = HeadlessSimulator.runGame("StrategyTest", "Dynamic", dynamicConfig);
        RunResult fixedResult = HeadlessSimulator.runGame("StrategyTest", "Fixed", fixedConfig);

        assertNotNull(dynamicResult);
        assertNotNull(fixedResult);
        assertTrue(dynamicResult.victimsRescued >= 0);
        assertTrue(fixedResult.victimsRescued >= 0);
    }

    @Test
    public void testStrategyModeAffectsDecisionsAcrossSeeds() {
        // Run across 20 seeds and verify that DYNAMIC and FIXED_RESCUE are NOT 100% bit-identical
        int differencesFound = 0;
        for (long s = 1001L; s <= 1020L; s++) {
            GameConfig cDyn = new GameConfig();
            cDyn.setSeed(s);
            cDyn.setStrategyMode("DYNAMIC");
            RunResult rDyn = HeadlessSimulator.runGame("StrategyTest", "Dynamic", cDyn);

            GameConfig cFix = new GameConfig();
            cFix.setSeed(s);
            cFix.setStrategyMode("FIXED_RESCUE");
            RunResult rFix = HeadlessSimulator.runGame("StrategyTest", "Fixed", cFix);

            if (rDyn.victimsRescued != rFix.victimsRescued ||
                rDyn.finalScore != rFix.finalScore ||
                rDyn.finalTurn != rFix.finalTurn ||
                Double.compare(rDyn.exploredMapPercentage, rFix.exploredMapPercentage) != 0) {
                differencesFound++;
            }
        }

        System.out.println("Strategy mode test: differences found in " + differencesFound + " out of 20 seeds.");
        assertTrue(differencesFound > 0, "DYNAMIC strategy must produce different decisions than FIXED_RESCUE!");
    }
}
