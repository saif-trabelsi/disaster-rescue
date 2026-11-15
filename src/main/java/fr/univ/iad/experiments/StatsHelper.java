package fr.univ.iad.experiments;

import java.util.Arrays;

/**
 * Robust statistical utilities for empirical multi-agent experiments:
 * Computes sample mean, sample standard deviation, 95% confidence intervals,
 * paired differences, and two-tailed paired t-test p-values.
 */
public class StatsHelper {

    // Critical t-value for two-tailed 95% CI at df = 49 (N = 50)
    public static final double T_CRIT_95_DF49 = 2.009575;

    public static double mean(double[] data) {
        if (data == null || data.length == 0) return 0.0;
        double sum = 0.0;
        for (double v : data) sum += v;
        return sum / data.length;
    }

    public static double stdDev(double[] data, double mean) {
        if (data == null || data.length <= 1) return 0.0;
        double sumSq = 0.0;
        for (double v : data) {
            sumSq += Math.pow(v - mean, 2);
        }
        return Math.sqrt(sumSq / (data.length - 1));
    }

    public static double ci95Margin(double stdDev, int n) {
        if (n <= 1) return 0.0;
        return T_CRIT_95_DF49 * (stdDev / Math.sqrt(n));
    }

    public static class PairedComparisonResult {
        public final String configA;
        public final String configB;
        public final double meanA;
        public final double meanB;
        public final double meanDifference; // mean(A - B)
        public final double stdDifference;
        public final double ci95Lower;
        public final double ci95Upper;
        public final double tStatistic;
        public final double pValue;
        public final double cohensD;
        public final boolean statisticallySignificant; // unadjusted p < 0.05
        public double holmAdjustedPValue;
        public boolean significantAfterHolm;

        public PairedComparisonResult(String configA, String configB,
                                      double meanA, double meanB,
                                      double meanDifference, double stdDifference,
                                      double ci95Lower, double ci95Upper,
                                      double tStatistic, double pValue) {
            this.configA = configA;
            this.configB = configB;
            this.meanA = meanA;
            this.meanB = meanB;
            this.meanDifference = meanDifference;
            this.stdDifference = stdDifference;
            this.ci95Lower = ci95Lower;
            this.ci95Upper = ci95Upper;
            this.tStatistic = tStatistic;
            this.pValue = pValue;
            this.cohensD = (stdDifference > 1e-9) ? (meanDifference / stdDifference) : 0.0;
            this.statisticallySignificant = pValue < 0.05;
            this.holmAdjustedPValue = pValue;
            this.significantAfterHolm = pValue < 0.05;
        }

        @Override
        public String toString() {
            return String.format("%s vs %s: Δ=%.2f [95%% CI: %.2f, %.2f], t=%.3f, p_raw=%.4f, p_holm=%.4f, d=%.2f (%s)",
                    configA, configB, meanDifference, ci95Lower, ci95Upper, tStatistic, pValue, holmAdjustedPValue, cohensD,
                    significantAfterHolm ? "p_holm < 0.05 *" : "n.s.");
        }
    }

    /**
     * Applies Holm-Bonferroni step-down correction to control Family-Wise Error Rate (FWER).
     */
    public static void applyHolmBonferroni(java.util.List<PairedComparisonResult> results, double alpha) {
        if (results == null || results.isEmpty()) return;

        // Sort results by raw p-value ascending
        java.util.List<PairedComparisonResult> sorted = new java.util.ArrayList<>(results);
        sorted.sort(java.util.Comparator.comparingDouble(r -> r.pValue));

        int k = sorted.size();
        double runningMax = 0.0;

        for (int i = 0; i < k; i++) {
            PairedComparisonResult r = sorted.get(i);
            int m = k - i;
            double adjustedP = Math.min(1.0, r.pValue * m);
            // Enforce monotonicity
            adjustedP = Math.max(adjustedP, runningMax);
            runningMax = adjustedP;

            r.holmAdjustedPValue = adjustedP;
            r.significantAfterHolm = adjustedP < alpha;
        }
    }

    public static PairedComparisonResult computePairedTTest(String configA, String configB, double[] a, double[] b) {
        int n = Math.min(a.length, b.length);
        double[] diffs = new double[n];
        for (int i = 0; i < n; i++) {
            diffs[i] = a[i] - b[i];
        }

        double meanA = mean(a);
        double meanB = mean(b);
        double meanDiff = mean(diffs);
        double stdDiff = stdDev(diffs, meanDiff);
        double se = stdDiff / Math.sqrt(n);

        double t = (se > 1e-9) ? (meanDiff / se) : 0.0;
        double margin = T_CRIT_95_DF49 * se;
        double ciLower = meanDiff - margin;
        double ciUpper = meanDiff + margin;

        double p = computeStudentTPValue(Math.abs(t), n - 1);

        return new PairedComparisonResult(configA, configB, meanA, meanB, meanDiff, stdDiff, ciLower, ciUpper, t, p);
    }

    /**
     * Approximate two-tailed Student's t distribution p-value using Hill's approximation.
     */
    public static double computeStudentTPValue(double t, int df) {
        if (df <= 0) return 1.0;
        if (t == 0.0) return 1.0;
        double x = df / (df + t * t);
        double ib = incompleteBeta(df / 2.0, 0.5, x);
        return Math.max(0.0, Math.min(1.0, ib));
    }

    /**
     * Regularized incomplete beta function I_x(a, b) via continued fraction.
     */
    private static double incompleteBeta(double a, double b, double x) {
        if (x < 0.0 || x > 1.0) return 0.0;
        if (x == 0.0) return 0.0;
        if (x == 1.0) return 1.0;

        // Symmetry relation
        if (x > (a + 1.0) / (a + b + 2.0)) {
            return 1.0 - incompleteBeta(b, a, 1.0 - x);
        }

        double factor = Math.exp(logGamma(a + b) - logGamma(a) - logGamma(b) +
                a * Math.log(x) + b * Math.log(1.0 - x)) / a;

        // Continued fraction evaluation (Lentz's method)
        double c = 1.0;
        double d = 1.0 - (a + b) * x / (a + 1.0);
        if (Math.abs(d) < 1e-30) d = 1e-30;
        d = 1.0 / d;
        double h = d;

        for (int m = 1; m <= 100; m++) {
            int m2 = 2 * m;
            // Even step
            double num = m * (b - m) * x / ((a + m2 - 1.0) * (a + m2));
            d = 1.0 + num * d;
            if (Math.abs(d) < 1e-30) d = 1e-30;
            c = 1.0 + num / c;
            if (Math.abs(c) < 1e-30) c = 1e-30;
            d = 1.0 / d;
            h *= (d * c);

            // Odd step
            num = -(a + m) * (a + b + m) * x / ((a + m2) * (a + m2 + 1.0));
            d = 1.0 + num * d;
            if (Math.abs(d) < 1e-30) d = 1e-30;
            c = 1.0 + num / c;
            if (Math.abs(c) < 1e-30) c = 1e-30;
            d = 1.0 / d;
            double del = d * c;
            h *= del;

            if (Math.abs(del - 1.0) < 1e-10) break;
        }

        return factor * h;
    }

    /**
     * Lanczos log-gamma approximation.
     */
    private static double logGamma(double x) {
        double[] p = {
                676.5203681218851, -1259.1392167224028,
                771.32342877765313, -176.61502916214059,
                12.507343278686905, -0.13857109526572012,
                9.9843695780195716e-6, 1.5056327351493116e-7
        };
        double g = 7;
        if (x < 0.5) return Math.log(Math.PI / Math.sin(Math.PI * x)) - logGamma(1.0 - x);
        x -= 1.0;
        double a = 0.99999999999980993;
        double t = x + g + 0.5;
        for (int i = 0; i < p.length; i++) {
            a += p[i] / (x + i + 1.0);
        }
        return 0.5 * Math.log(2.0 * Math.PI) + (x + 0.5) * Math.log(t) - t + Math.log(a);
    }
}
