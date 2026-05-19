package algorithm;

import core.GradualPattern;
import core.IMatrix;

import java.util.Arrays;

/**
 * Unified support evaluator for gradual patterns.
 *
 * Computes support = longestPath / (n-1) via memoized DFS on the adjacency matrix.
 * Supports optional heuristic pre-DFS pruning (Optimization 3: upper-bound checks
 * on max out-degree, active nodes, and total edges before running full DFS).
 */
public class SupportEvaluator {

    /**
     * Standard support evaluation via memoized DFS (no pruning).
     */
    public static double evaluateSupport(GradualPattern pattern) {
        IMatrix matrix = pattern.getMatrix();
        if (matrix == null) {
            throw new IllegalStateException("Pattern matrix is null, cannot evaluate support.");
        }

        int n = matrix.getSize();
        if (n <= 1) {
            pattern.setSupport(0.0);
            return 0.0;
        }

        int[] memo = new int[n];
        Arrays.fill(memo, -1);

        int maxPath = 0;
        for (int i = 0; i < n; i++) {
            maxPath = Math.max(maxPath, dfs(i, matrix, memo));
        }

        double support = (double) maxPath / (n - 1);
        pattern.setSupport(support);
        return support;
    }

    /**
     * Support evaluation with heuristic pre-DFS pruning (Optimization 3).
     *
     * @param minL minimum path length (in edges) required for the pattern to be frequent
     */
    public static double evaluateSupportWithPruning(GradualPattern pattern, int minL) {
        IMatrix matrix = pattern.getMatrix();
        int n = matrix.getSize();
        if (n <= 1) {
            pattern.setSupport(0.0);
            return 0.0;
        }

        // ── Pre-DFS pruning via upper-bound heuristics ──
        if (!passesPruningBounds(matrix, n, minL)) {
            pattern.setSupport(0.0);
            return 0.0;
        }

        // ── Full DFS ──
        int[] memo = new int[n];
        Arrays.fill(memo, -1);

        int maxPath = 0;
        for (int i = 0; i < n; i++) {
            maxPath = Math.max(maxPath, dfs(i, matrix, memo));
        }

        double support = (double) maxPath / (n - 1);
        pattern.setSupport(support);
        return support;
    }

    /**
     * Heuristic upper-bound pruning checks.
     * Returns true if the matrix COULD contain a path of length >= minL.
     * Returns false if it's impossible → safe to prune.
     */
    private static boolean passesPruningBounds(IMatrix matrix, int n, int minL) {
        int maxOutDeg = 0;
        int activeNodes = 0;
        int totalEdges = 0;

        for (int i = 0; i < n; i++) {
            int deg = matrix.outDegree(i);
            if (deg > 0) {
                activeNodes++;
                totalEdges += deg;
                if (deg > maxOutDeg) {
                    maxOutDeg = deg;
                }
            }
        }

        // Prune 1: max out-degree < minL → no node can start a path of length minL
        if (maxOutDeg < minL) return false;

        // Prune 2: fewer active nodes than minL → can't have a path of minL nodes
        if (activeNodes < minL) return false;

        // Prune 3: total edges < minL*(minL+1)/2 (minimum edges in a DAG for a minL-path)
        if (totalEdges < (minL * (minL + 1)) / 2) return false;

        return true;
    }

    /**
     * Memoized DFS for longest path from node u.
     */
    private static int dfs(int u, IMatrix matrix, int[] memo) {
        if (memo[u] != -1) {
            return memo[u];
        }

        int maxLen = 0;
        for (int v = matrix.nextSetBit(u, 0); v >= 0; v = matrix.nextSetBit(u, v + 1)) {
            maxLen = Math.max(maxLen, 1 + dfs(v, matrix, memo));
        }

        memo[u] = maxLen;
        return maxLen;
    }
}
