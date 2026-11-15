package fr.univ.iad.experiments;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.*;

/**
 * Exports experiment metrics to CSV files:
 * 1. raw_metrics.csv (run-by-run per seed)
 * 2. summary_metrics.csv (mean, std dev, 95% CI margins)
 * 3. statistical_tests.csv (paired comparisons with t-stat, CI diff, p-values)
 */
public class CsvExporter {

    public static class AggregateStats {
        public final String configName;
        public final int sampleSize;

        public final double meanRescued;
        public final double stdRescued;
        public final double ci95Rescued;

        public final double meanScore;
        public final double stdScore;
        public final double ci95Score;

        public final double meanTurn;
        public final double stdTurn;

        public final double meanRescueTime;
        public final double stdRescueTime;

        public final double meanExplored;
        public final double stdExplored;

        public final double meanDisabled;
        public final double stdDisabled;

        public final double meanMessages;
        public final double stdMessages;

        public AggregateStats(String configName, List<RunResult> runs) {
            this.configName = configName;
            this.sampleSize = runs.size();

            double[] rescued = runs.stream().mapToDouble(r -> r.victimsRescued).toArray();
            double[] score = runs.stream().mapToDouble(r -> r.finalScore).toArray();
            double[] turn = runs.stream().mapToDouble(r -> r.finalTurn).toArray();
            double[] time = runs.stream().mapToDouble(r -> r.averageRescueTime).toArray();
            double[] exp = runs.stream().mapToDouble(r -> r.exploredMapPercentage).toArray();
            double[] dis = runs.stream().mapToDouble(r -> r.rescuersDisabledCount).toArray();
            double[] msg = runs.stream().mapToDouble(r -> r.messagesSent).toArray();

            this.meanRescued = StatsHelper.mean(rescued);
            this.stdRescued = StatsHelper.stdDev(rescued, meanRescued);
            this.ci95Rescued = StatsHelper.ci95Margin(stdRescued, sampleSize);

            this.meanScore = StatsHelper.mean(score);
            this.stdScore = StatsHelper.stdDev(score, meanScore);
            this.ci95Score = StatsHelper.ci95Margin(stdScore, sampleSize);

            this.meanTurn = StatsHelper.mean(turn);
            this.stdTurn = StatsHelper.stdDev(turn, meanTurn);

            this.meanRescueTime = StatsHelper.mean(time);
            this.stdRescueTime = StatsHelper.stdDev(time, meanRescueTime);

            this.meanExplored = StatsHelper.mean(exp);
            this.stdExplored = StatsHelper.stdDev(exp, meanExplored);

            this.meanDisabled = StatsHelper.mean(dis);
            this.stdDisabled = StatsHelper.stdDev(dis, meanDisabled);

            this.meanMessages = StatsHelper.mean(msg);
            this.stdMessages = StatsHelper.stdDev(msg, meanMessages);
        }
    }

    public static void exportRawCsv(List<RunResult> results, String outputPath) {
        File file = new File(outputPath);
        file.getParentFile().mkdirs();

        try (PrintWriter pw = new PrintWriter(new FileWriter(file))) {
            pw.println("Experiment,Configuration,Seed,VictimsRescued,TotalVictims,VictimsLost,FinalScore,FinalTurn,AverageRescueTime,ExploredMapPct,RescuersDisabled,MessagesSent");
            for (RunResult r : results) {
                pw.printf(Locale.US, "%s,%s,%d,%d,%d,%d,%d,%d,%.2f,%.2f,%d,%d%n",
                        r.experimentName, r.configurationName, r.seed,
                        r.victimsRescued, r.totalVictims, r.victimsLost,
                        r.finalScore, r.finalTurn, r.averageRescueTime,
                        r.exploredMapPercentage, r.rescuersDisabledCount, r.messagesSent);
            }
            System.out.println("[CsvExporter] Raw metrics exported to: " + outputPath);
        } catch (IOException e) {
            System.err.println("[CsvExporter] Error writing raw CSV: " + e.getMessage());
        }
    }

    public static void exportSummaryCsv(Map<String, List<RunResult>> groupedResults, String outputPath) {
        File file = new File(outputPath);
        file.getParentFile().mkdirs();

        try (PrintWriter pw = new PrintWriter(new FileWriter(file))) {
            pw.println("Configuration,SampleSize,MeanRescued,StdRescued,CI95Rescued,MeanScore,StdScore,CI95Score,MeanTurn,StdTurn,MeanRescueTime,StdRescueTime,MeanExploredPct,StdExploredPct,MeanDisabled,StdDisabled,MeanMessages,StdMessages");
            for (Map.Entry<String, List<RunResult>> entry : groupedResults.entrySet()) {
                AggregateStats s = new AggregateStats(entry.getKey(), entry.getValue());
                pw.printf(Locale.US, "%s,%d,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f%n",
                        s.configName, s.sampleSize,
                        s.meanRescued, s.stdRescued, s.ci95Rescued,
                        s.meanScore, s.stdScore, s.ci95Score,
                        s.meanTurn, s.stdTurn,
                        s.meanRescueTime, s.stdRescueTime,
                        s.meanExplored, s.stdExplored,
                        s.meanDisabled, s.stdDisabled,
                        s.meanMessages, s.stdMessages);
            }
            System.out.println("[CsvExporter] Summary metrics exported to: " + outputPath);
        } catch (IOException e) {
            System.err.println("[CsvExporter] Error writing summary CSV: " + e.getMessage());
        }
    }

    public static void exportStatisticalTestsCsv(List<StatsHelper.PairedComparisonResult> tests, String outputPath) {
        File file = new File(outputPath);
        file.getParentFile().mkdirs();

        try (PrintWriter pw = new PrintWriter(new FileWriter(file))) {
            pw.println("Comparison,MeanA,MeanB,MeanDifference,StdDifference,CI95DiffLower,CI95DiffUpper,TStatistic,RawPValue,HolmAdjustedPValue,CohensD,SignificantAfterHolm");
            for (StatsHelper.PairedComparisonResult t : tests) {
                pw.printf(Locale.US, "%s vs %s,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.4f,%.6f,%.6f,%.2f,%b%n",
                        t.configA, t.configB, t.meanA, t.meanB, t.meanDifference, t.stdDifference,
                        t.ci95Lower, t.ci95Upper, t.tStatistic, t.pValue, t.holmAdjustedPValue, t.cohensD, t.significantAfterHolm);
            }
            System.out.println("[CsvExporter] Statistical test p-values exported to: " + outputPath);
        } catch (IOException e) {
            System.err.println("[CsvExporter] Error writing statistical tests CSV: " + e.getMessage());
        }
    }
}
