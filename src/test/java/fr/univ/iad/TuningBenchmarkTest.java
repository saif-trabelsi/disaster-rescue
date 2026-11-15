package fr.univ.iad;

import fr.univ.iad.config.GameConfig;
import fr.univ.iad.core.Victim;
import fr.univ.iad.core.World;
import fr.univ.iad.experiments.HeadlessSimulator;
import fr.univ.iad.experiments.RunResult;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class TuningBenchmarkTest {

    @Test
    public void testDefaultSettingsTuningAcross30Seeds() {
        GameConfig config = new GameConfig();
        // Defaults: fireSpreadInterval=8, fireSpreadProb=0.3, initialFires=2, fireBurnDuration=12
        int totalRescued = 0;
        int totalLost = 0;
        int seedCount = 30;
        List<Integer> rescuedPerSeed = new ArrayList<>();

        System.out.println("=== TUNING BENCHMARK: 30 SEEDS DEFAULT CONFIG ===");
        int totalDiscovered = 0;
        for (int i = 0; i < seedCount; i++) {
            config.setSeed(1001L + i);
            RunResult res = HeadlessSimulator.runGame("Tuning", "Default", config);
            totalRescued += res.victimsRescued;
            totalLost += res.victimsLost;
            rescuedPerSeed.add(res.victimsRescued);
        }

        double avgRescued = (double) totalRescued / seedCount;
        double avgLost = (double) totalLost / seedCount;
        System.out.printf("Tuning Results across %d seeds:%n", seedCount);
        System.out.println("Rescued counts per seed: " + rescuedPerSeed);
        System.out.printf("Average victims rescued: %.2f / 9.0 (Target: 3.0 to 6.0)%n", avgRescued);
        System.out.printf("Average victims lost to fire: %.2f / 9.0%n", avgLost);
        RunResult sample = HeadlessSimulator.runGame("Tuning", "Default", config);
        System.out.printf("Sample run: finalTurn=%d, explored=%.1f%%, rescued=%d, lost=%d%n",
                sample.finalTurn, sample.exploredMapPercentage, sample.victimsRescued, sample.victimsLost);
        World sampleWorld = new World(config);
        for (Victim v : sampleWorld.getVictims()) {
            System.out.printf("Victim #%d at %s: discovered=%b, rescued=%b, lost=%b%n",
                    v.getId(), v.getPosition(), v.isDiscovered(), v.isRescued(), v.isLostToFire());
        }
        System.out.println("=================================================");

        assertTrue(avgRescued >= 3.0 && avgRescued <= 6.0,
                "Average victims rescued must be between 3.0 and 6.0, but was " + avgRescued);
    }
}
