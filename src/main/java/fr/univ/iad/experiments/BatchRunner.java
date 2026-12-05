package fr.univ.iad.experiments;

import fr.univ.iad.config.GameConfig;
import fr.univ.iad.core.Position;

import java.util.*;

/**
 * Automates 50 seeded benchmark experiments across all 6 experimental setups.
 * Computes descriptive statistics (mean, std dev, 95% CI) and inferential statistics
 * (paired t-test, p-values), exporting CSVs and JFreeChart figures.
 */
public class BatchRunner {

    private static final int SEED_COUNT = 50;
    private static final long START_SEED = 1001L;

    public static void main(String[] args) {
        runAllExperiments();
    }

    public static void runAllExperiments() {
        System.out.println("=================================================================");
        System.out.println("   RUNNING AUTOMATED BATCH EXPERIMENTS (50 SEEDS PER CONFIG)     ");
        System.out.println("=================================================================");

        List<RunResult> allResults = new ArrayList<>();
        Map<String, List<RunResult>> groupedResults = new LinkedHashMap<>();

        // Experiment 1: Multi-Agent Coordination (Contract Net) vs Ablation (No Communication) (20x20)
        System.out.println("\n>>> [1/7] Running Experiment 1: Multi-Agent Coordination vs No Comms (20x20)...");
        runConfig("Exp1_Coordination", "Exp1_With_Comms", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setReconsiderationPolicy("CAUTIOUS");
        });
        runConfig("Exp1_Coordination", "Exp1_No_Comms", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(false);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setReconsiderationPolicy("CAUTIOUS");
        });

        // Experiment 1b: Information Scarcity Benchmark (30x30, vision radius 1, 12 victims, 2 rescuers)
        System.out.println("\n>>> [2/7] Running Experiment 1b: Information Scarcity Benchmark (30x30, r=1, 12 victims)...");
        runConfig("Exp1b_Scarcity", "Exp1b_Scarcity_Comms", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setGridWidth(30);
            c.setGridHeight(30);
            c.setHospitalPositions(Arrays.asList(new Position(0, 0), new Position(29, 29)));
            c.setVisionRadius(1);
            c.setNumVictims(12);
            c.setNumRescuers(2);
            c.setNumDrones(2);
            c.setReconsiderationPolicy("CAUTIOUS");
        });
        runConfig("Exp1b_Scarcity", "Exp1b_Scarcity_NoComms", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(false);
            c.setGridWidth(30);
            c.setGridHeight(30);
            c.setHospitalPositions(Arrays.asList(new Position(0, 0), new Position(29, 29)));
            c.setVisionRadius(1);
            c.setNumVictims(12);
            c.setNumRescuers(2);
            c.setNumDrones(2);
            c.setReconsiderationPolicy("CAUTIOUS");
        });

        // Experiment 2: Rescuer Team Scaling (2 vs 3 vs 4 Rescuers)
        System.out.println("\n>>> [3/7] Running Experiment 2: Rescuer Team Scaling (2 vs 3 vs 4)...");
        runConfig("Exp2_Scaling", "Exp2_Rescuers_2", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(2);
            c.setNumDrones(2);
            c.setReconsiderationPolicy("CAUTIOUS");
        });
        runConfig("Exp2_Scaling", "Exp2_Rescuers_3", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setReconsiderationPolicy("CAUTIOUS");
        });
        runConfig("Exp2_Scaling", "Exp2_Rescuers_4", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(4);
            c.setNumDrones(2);
            c.setReconsiderationPolicy("CAUTIOUS");
        });

        // Experiment 3: Reactive Drone Fleet Impact (With vs Without Drones)
        System.out.println("\n>>> [4/7] Running Experiment 3: Reactive Drone Contribution...");
        runConfig("Exp3_Drones", "Exp3_With_Drones", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setReconsiderationPolicy("CAUTIOUS");
        });
        runConfig("Exp3_Drones", "Exp3_No_Drones", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(0);
            c.setReconsiderationPolicy("CAUTIOUS");
        });

        // Experiment 4: BDI Intention Reconsideration Policy (Cautious vs Bold)
        System.out.println("\n>>> [5/7] Running Experiment 4: BDI Reconsideration Policy (Cautious vs Bold)...");
        runConfig("Exp4_Policy", "Exp4_Cautious", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setReconsiderationPolicy("CAUTIOUS");
        });
        runConfig("Exp4_Policy", "Exp4_Bold", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setReconsiderationPolicy("BOLD");
        });

        // Experiment 5: Environmental Dynamics (Fire Spread Speed Sensitivity: 5 vs 8 vs 12)
        System.out.println("\n>>> [6/7] Running Experiment 5: Fire Spread Speed Sensitivity...");
        runConfig("Exp5_FireSpeed", "Exp5_Fire_Fast", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setFireSpreadInterval(5);
        });
        runConfig("Exp5_FireSpeed", "Exp5_Fire_Med", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setFireSpreadInterval(8);
        });
        runConfig("Exp5_FireSpeed", "Exp5_Fire_Slow", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setFireSpreadInterval(12);
        });

        // Experiment 6: Cognitive Strategy Selector (Dynamic vs Fixed Rescue Only)
        System.out.println("\n>>> [7/8] Running Experiment 6: Cognitive Strategy Selector (Dynamic vs Fixed)...");
        runConfig("Exp6_Strategy", "Exp6_Dynamic_Strategy", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setStrategyMode("DYNAMIC");
        });
        runConfig("Exp6_Strategy", "Exp6_Fixed_Rescue", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setStrategyMode("FIXED_RESCUE");
        });

        // Experiment 7: Agentic AI Supervisor + Vector RAG Impact (With Advisor vs Without Advisor)
        System.out.println("\n>>> [8/8] Running Experiment 7: Agentic AI Supervisor + RAG Impact...");
        runConfig("Exp7_AgenticAI", "Exp7_With_AI_RAG", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setStrategyMode("DYNAMIC");
            c.setAdvisorEnabled(true);
        });
        runConfig("Exp7_AgenticAI", "Exp7_No_AI_Advisor", allResults, groupedResults, c -> {
            c.setCommunicationEnabled(true);
            c.setNumRescuers(3);
            c.setNumDrones(2);
            c.setStrategyMode("DYNAMIC");
            c.setAdvisorEnabled(false);
        });

        // Export CSVs
        System.out.println("\n>>> Exporting CSV metrics...");
        CsvExporter.exportRawCsv(allResults, "experiments/results/raw_metrics.csv");
        CsvExporter.exportSummaryCsv(groupedResults, "experiments/results/summary_metrics.csv");

        // Statistical Inferential Tests (Paired T-Tests with Holm-Bonferroni Correction)
        System.out.println("\n>>> Computing Paired Statistical T-Tests (p-values, Holm correction & Cohen's d)...");
        List<StatsHelper.PairedComparisonResult> statTests = new ArrayList<>();

        statTests.add(runPairedTest("Exp1_Coordination", "Exp1_With_Comms", "Exp1_No_Comms", groupedResults, MetricType.VICTIMS_RESCUED));
        statTests.add(runPairedTest("Exp1b_Scarcity", "Exp1b_Scarcity_Comms", "Exp1b_Scarcity_NoComms", groupedResults, MetricType.VICTIMS_RESCUED));
        statTests.add(runPairedTest("Exp2_Scaling (4 vs 2)", "Exp2_Rescuers_4", "Exp2_Rescuers_2", groupedResults, MetricType.VICTIMS_RESCUED));
        statTests.add(runPairedTest("Exp2_Scaling (3 vs 2)", "Exp2_Rescuers_3", "Exp2_Rescuers_2", groupedResults, MetricType.VICTIMS_RESCUED));
        statTests.add(runPairedTest("Exp3_Drones (Coverage)", "Exp3_With_Drones", "Exp3_No_Drones", groupedResults, MetricType.EXPLORED_MAP));
        statTests.add(runPairedTest("Exp4_Policy (Safety)", "Exp4_Cautious", "Exp4_Bold", groupedResults, MetricType.RESCUERS_DISABLED));
        statTests.add(runPairedTest("Exp5_FireSpeed (Slow vs Fast)", "Exp5_Fire_Slow", "Exp5_Fire_Fast", groupedResults, MetricType.VICTIMS_RESCUED));
        statTests.add(runPairedTest("Exp6_Strategy (Dynamic vs Fixed)", "Exp6_Dynamic_Strategy", "Exp6_Fixed_Rescue", groupedResults, MetricType.VICTIMS_RESCUED));
        statTests.add(runPairedTest("Exp7_AgenticAI (AI+RAG vs No AI)", "Exp7_With_AI_RAG", "Exp7_No_AI_Advisor", groupedResults, MetricType.VICTIMS_RESCUED));

        // Apply pre-registered Holm-Bonferroni correction across all 8 confirmatory comparisons
        StatsHelper.applyHolmBonferroni(statTests, 0.05);

        CsvExporter.exportStatisticalTestsCsv(statTests, "experiments/results/statistical_tests.csv");

        for (StatsHelper.PairedComparisonResult st : statTests) {
            System.out.println("  " + st);
        }

        // Generate JFreeChart Figures
        System.out.println("\n>>> Generating JFreeChart Figures in docs/figures/...");
        ChartMaker.generateAllCharts(groupedResults, "docs/figures");

        System.out.println("\n=================================================================");
        System.out.println("   BATCH BENCHMARK RUN COMPLETED SUCCESSFULLY!                   ");
        System.out.println("=================================================================");
    }

    public enum MetricType {
        VICTIMS_RESCUED,
        EXPLORED_MAP,
        RESCUERS_DISABLED
    }

    private static StatsHelper.PairedComparisonResult runPairedTest(String testLabel, String confA, String confB, Map<String, List<RunResult>> groups, MetricType metric) {
        List<RunResult> listA = groups.get(confA);
        List<RunResult> listB = groups.get(confB);

        double[] a;
        double[] b;
        if (metric == MetricType.EXPLORED_MAP) {
            a = listA.stream().mapToDouble(r -> r.exploredMapPercentage).toArray();
            b = listB.stream().mapToDouble(r -> r.exploredMapPercentage).toArray();
        } else if (metric == MetricType.RESCUERS_DISABLED) {
            a = listA.stream().mapToDouble(r -> r.rescuersDisabledCount).toArray();
            b = listB.stream().mapToDouble(r -> r.rescuersDisabledCount).toArray();
        } else {
            a = listA.stream().mapToDouble(r -> r.victimsRescued).toArray();
            b = listB.stream().mapToDouble(r -> r.victimsRescued).toArray();
        }

        return StatsHelper.computePairedTTest(confA, confB, a, b);
    }

    private interface ConfigModifier {
        void modify(GameConfig config);
    }

    private static void runConfig(String expName, String configName,
                                  List<RunResult> allResults,
                                  Map<String, List<RunResult>> groupedResults,
                                  ConfigModifier modifier) {
        List<RunResult> runs = new ArrayList<>();
        for (int i = 0; i < SEED_COUNT; i++) {
            GameConfig cfg = new GameConfig();
            cfg.setSeed(START_SEED + i);
            modifier.modify(cfg);

            RunResult res = HeadlessSimulator.runGame(expName, configName, cfg);
            runs.add(res);
            allResults.add(res);
        }
        groupedResults.put(configName, runs);

        CsvExporter.AggregateStats stats = new CsvExporter.AggregateStats(configName, runs);
        System.out.printf("   [%s] Rescued=%.2f ± %.2f (95%% CI: ±%.2f) | Score=%.1f | Explored=%.1f%%%n",
                configName, stats.meanRescued, stats.stdRescued, stats.ci95Rescued, stats.meanScore, stats.meanExplored);
    }
}
