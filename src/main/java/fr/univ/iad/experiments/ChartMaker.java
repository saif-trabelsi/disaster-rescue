package fr.univ.iad.experiments;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.data.category.DefaultCategoryDataset;

import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Generates publication-quality PNG charts with descriptive statistical metrics
 * for all 6 empirical benchmark experiments using JFreeChart.
 */
public class ChartMaker {

    public static void generateAllCharts(Map<String, List<RunResult>> groupedResults, String outputDir) {
        new File(outputDir).mkdirs();

        generateExp1Chart(groupedResults, outputDir + "/exp1_communication_comparison.png");
        generateExp1bChart(groupedResults, outputDir + "/exp1b_information_scarcity.png");
        generateExp2Chart(groupedResults, outputDir + "/exp2_rescuers_scaling.png");
        generateExp3Chart(groupedResults, outputDir + "/exp3_drone_impact.png");
        generateExp4Chart(groupedResults, outputDir + "/exp4_reconsideration_policy.png");
        generateExp5Chart(groupedResults, outputDir + "/exp5_fire_sensitivity.png");
        generateExp6Chart(groupedResults, outputDir + "/exp6_cognitive_strategy.png");
        generateExp7Chart(groupedResults, outputDir + "/exp7_agentic_rag_impact.png");
    }

    private static void stylePlot(JFreeChart chart) {
        chart.setBackgroundPaint(Color.WHITE);
        CategoryPlot plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(new Color(245, 247, 250));
        plot.setDomainGridlinePaint(new Color(220, 225, 230));
        plot.setRangeGridlinePaint(new Color(200, 205, 215));

        BarRenderer renderer = (BarRenderer) plot.getRenderer();
        renderer.setBarPainter(new StandardBarPainter());
        renderer.setShadowVisible(false);
        renderer.setDrawBarOutline(true);
        renderer.setMaximumBarWidth(0.18);
    }

    public static void generateExp1Chart(Map<String, List<RunResult>> groups, String outputPath) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        List<RunResult> withComm = groups.get("Exp1_With_Comms");
        List<RunResult> noComm = groups.get("Exp1_No_Comms");

        if (withComm != null && noComm != null) {
            CsvExporter.AggregateStats sWith = new CsvExporter.AggregateStats("With Comms", withComm);
            CsvExporter.AggregateStats sNo = new CsvExporter.AggregateStats("No Comms", noComm);

            dataset.addValue(sWith.meanRescued, "Victims Rescued (Mean)", "With Coordination (FIPA C-Net)");
            dataset.addValue(sNo.meanRescued, "Victims Rescued (Mean)", "Without Comms (Ablation)");

            dataset.addValue(sWith.meanExplored, "Explored Map % (Mean)", "With Coordination (FIPA C-Net)");
            dataset.addValue(sNo.meanExplored, "Explored Map % (Mean)", "Without Comms (Ablation)");
        }

        JFreeChart chart = ChartFactory.createBarChart(
                "Experiment 1: Impact of Multi-Agent Coordination (Contract Net vs Ablation)",
                "Architecture Configuration", "Performance Value", dataset,
                PlotOrientation.VERTICAL, true, true, false
        );
        stylePlot(chart);
        saveChart(chart, outputPath, 800, 500);
    }

    public static void generateExp1bChart(Map<String, List<RunResult>> groups, String outputPath) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        List<RunResult> withComm = groups.get("Exp1b_Scarcity_Comms");
        List<RunResult> noComm = groups.get("Exp1b_Scarcity_NoComms");

        if (withComm != null && noComm != null) {
            CsvExporter.AggregateStats sWith = new CsvExporter.AggregateStats("With Comms", withComm);
            CsvExporter.AggregateStats sNo = new CsvExporter.AggregateStats("No Comms", noComm);

            dataset.addValue(sWith.meanRescued, "Victims Rescued (Mean)", "Coordination (30x30, r=1)");
            dataset.addValue(sNo.meanRescued, "Victims Rescued (Mean)", "No Comms (30x30, r=1)");

            dataset.addValue(sWith.meanExplored, "Explored Map % (Mean)", "Coordination (30x30, r=1)");
            dataset.addValue(sNo.meanExplored, "Explored Map % (Mean)", "No Comms (30x30, r=1)");
        }

        JFreeChart chart = ChartFactory.createBarChart(
                "Experiment 1b: Coordination under Severe Information Scarcity (30x30, r=1)",
                "Configuration", "Performance Value", dataset,
                PlotOrientation.VERTICAL, true, true, false
        );
        stylePlot(chart);
        saveChart(chart, outputPath, 800, 500);
    }

    public static void generateExp2Chart(Map<String, List<RunResult>> groups, String outputPath) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        String[] configs = {"Exp2_Rescuers_2", "Exp2_Rescuers_3", "Exp2_Rescuers_4"};
        String[] labels = {"2 Rescuers", "3 Rescuers", "4 Rescuers"};

        for (int i = 0; i < configs.length; i++) {
            List<RunResult> list = groups.get(configs[i]);
            if (list != null) {
                CsvExporter.AggregateStats stats = new CsvExporter.AggregateStats(labels[i], list);
                dataset.addValue(stats.meanRescued, "Victims Rescued", labels[i]);
                dataset.addValue(stats.meanRescueTime, "Avg Rescue Turn (Speed)", labels[i]);
            }
        }

        JFreeChart chart = ChartFactory.createBarChart(
                "Experiment 2: Rescuer Team Scaling (2 vs 3 vs 4 Rescuers)",
                "Team Size", "Metric Value", dataset,
                PlotOrientation.VERTICAL, true, true, false
        );
        stylePlot(chart);
        saveChart(chart, outputPath, 800, 500);
    }

    public static void generateExp3Chart(Map<String, List<RunResult>> groups, String outputPath) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        List<RunResult> withDrones = groups.get("Exp3_With_Drones");
        List<RunResult> noDrones = groups.get("Exp3_No_Drones");

        if (withDrones != null && noDrones != null) {
            CsvExporter.AggregateStats sWith = new CsvExporter.AggregateStats("With Drones", withDrones);
            CsvExporter.AggregateStats sNo = new CsvExporter.AggregateStats("No Drones", noDrones);

            dataset.addValue(sWith.meanExplored, "Map Explored %", "2 Drones + 3 Rescuers");
            dataset.addValue(sNo.meanExplored, "Map Explored %", "0 Drones + 3 Rescuers");

            dataset.addValue(sWith.meanRescued, "Victims Rescued", "2 Drones + 3 Rescuers");
            dataset.addValue(sNo.meanRescued, "Victims Rescued", "0 Drones + 3 Rescuers");
        }

        JFreeChart chart = ChartFactory.createBarChart(
                "Experiment 3: Reactive Drone Exploration Contribution",
                "Fleet Composition", "Performance Value", dataset,
                PlotOrientation.VERTICAL, true, true, false
        );
        stylePlot(chart);
        saveChart(chart, outputPath, 800, 500);
    }

    public static void generateExp4Chart(Map<String, List<RunResult>> groups, String outputPath) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        List<RunResult> cautious = groups.get("Exp4_Cautious");
        List<RunResult> bold = groups.get("Exp4_Bold");

        if (cautious != null && bold != null) {
            CsvExporter.AggregateStats sCautious = new CsvExporter.AggregateStats("Cautious", cautious);
            CsvExporter.AggregateStats sBold = new CsvExporter.AggregateStats("Bold", bold);

            dataset.addValue(sCautious.meanRescued, "Victims Rescued", "Cautious Policy");
            dataset.addValue(sBold.meanRescued, "Victims Rescued", "Bold Policy");

            dataset.addValue(sCautious.meanDisabled, "Rescuers Disabled by Fire", "Cautious Policy");
            dataset.addValue(sBold.meanDisabled, "Rescuers Disabled by Fire", "Bold Policy");
        }

        JFreeChart chart = ChartFactory.createBarChart(
                "Experiment 4: BDI Intention Reconsideration Policy (Cautious vs Bold)",
                "Policy", "Value", dataset,
                PlotOrientation.VERTICAL, true, true, false
        );
        stylePlot(chart);
        saveChart(chart, outputPath, 800, 500);
    }

    public static void generateExp5Chart(Map<String, List<RunResult>> groups, String outputPath) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        String[] configs = {"Exp5_Fire_Fast", "Exp5_Fire_Med", "Exp5_Fire_Slow"};
        String[] labels = {"Fast (Interval=5)", "Med (Interval=8)", "Slow (Interval=12)"};

        for (int i = 0; i < configs.length; i++) {
            List<RunResult> list = groups.get(configs[i]);
            if (list != null) {
                CsvExporter.AggregateStats s = new CsvExporter.AggregateStats(labels[i], list);
                dataset.addValue(s.meanRescued, "Victims Rescued", labels[i]);
                dataset.addValue(s.meanScore / 100.0, "Score (x100)", labels[i]);
            }
        }

        JFreeChart chart = ChartFactory.createBarChart(
                "Experiment 5: Environmental Dynamics (Fire Spread Speed Sensitivity)",
                "Fire Spread Rate", "Metric Value", dataset,
                PlotOrientation.VERTICAL, true, true, false
        );
        stylePlot(chart);
        saveChart(chart, outputPath, 800, 500);
    }

    public static void generateExp6Chart(Map<String, List<RunResult>> groups, String outputPath) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        List<RunResult> dynamic = groups.get("Exp6_Dynamic_Strategy");
        List<RunResult> fixed = groups.get("Exp6_Fixed_Rescue");

        if (dynamic != null && fixed != null) {
            CsvExporter.AggregateStats sDyn = new CsvExporter.AggregateStats("Dynamic", dynamic);
            CsvExporter.AggregateStats sFix = new CsvExporter.AggregateStats("Fixed", fixed);

            dataset.addValue(sDyn.meanRescued, "Victims Rescued", "Dynamic (Explore/Rescue/Emergency)");
            dataset.addValue(sFix.meanRescued, "Victims Rescued", "Fixed (Rescue Only)");

            dataset.addValue(sDyn.meanExplored, "Map Explored %", "Dynamic (Explore/Rescue/Emergency)");
            dataset.addValue(sFix.meanExplored, "Map Explored %", "Fixed (Rescue Only)");
        }

        JFreeChart chart = ChartFactory.createBarChart(
                "Experiment 6: Cognitive Strategy Selector (Dynamic vs Fixed)",
                "Command Center Strategy", "Value", dataset,
                PlotOrientation.VERTICAL, true, true, false
        );
        stylePlot(chart);
        saveChart(chart, outputPath, 800, 500);
    }

    public static void generateExp7Chart(Map<String, List<RunResult>> groups, String outputPath) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        List<RunResult> withAi = groups.get("Exp7_With_AI_RAG");
        List<RunResult> noAi = groups.get("Exp7_No_AI_Advisor");

        if (withAi != null && noAi != null) {
            CsvExporter.AggregateStats sWith = new CsvExporter.AggregateStats("With AI+RAG", withAi);
            CsvExporter.AggregateStats sNo = new CsvExporter.AggregateStats("Without AI", noAi);

            dataset.addValue(sWith.meanRescued, "Victims Rescued (Mean)", "With AI Supervisor + Vector RAG");
            dataset.addValue(sNo.meanRescued, "Victims Rescued (Mean)", "Without AI Supervisor");

            dataset.addValue(sWith.meanScore / 400.0, "Score (x400)", "With AI Supervisor + Vector RAG");
            dataset.addValue(sNo.meanScore / 400.0, "Score (x400)", "Without AI Supervisor");
        }

        JFreeChart chart = ChartFactory.createBarChart(
                "Experiment 7: Impact of Agentic AI Supervisor & Vector RAG",
                "Supervision Mode", "Performance Value", dataset,
                PlotOrientation.VERTICAL, true, true, false
        );
        stylePlot(chart);
        saveChart(chart, outputPath, 800, 500);
    }

    private static void saveChart(JFreeChart chart, String path, int width, int height) {
        try {
            File outFile = new File(path);
            outFile.getParentFile().mkdirs();
            ChartUtils.saveChartAsPNG(outFile, chart, width, height);
            System.out.println("[ChartMaker] Chart saved: " + path);
        } catch (IOException e) {
            System.err.println("[ChartMaker] Error saving chart (" + path + "): " + e.getMessage());
        }
    }
}
