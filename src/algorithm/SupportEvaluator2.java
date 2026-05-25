package algorithm;

import core.GradualPattern2;
import java.util.Arrays;

/**
 * 渐进模式支持度评估器（基于稀疏邻接表无矩阵版本）
 */
public class SupportEvaluator2 {

    public static double evaluateSupport(GradualPattern2 pattern, int n) {
        short[][] adjList = pattern.getAdjList();
        if (adjList == null) {
            pattern.setSupport(0.0);
            return 0.0;
        }

        int[] memo = new int[n];
        Arrays.fill(memo, -1);

        int maxPath = 0;
        for (int i = 0; i < n; i++) {
            maxPath = Math.max(maxPath, dfs(i, adjList, memo));
        }

        double support = (double) maxPath / (n - 1);
        pattern.setSupport(support);
        return support;
    }

    private static int dfs(int u, short[][] adjList, int[] memo) {
        if (memo[u] != -1) return memo[u];
        if (adjList[u] == null || adjList[u].length == 0) {
            memo[u] = 0;
            return 0;
        }

        int maxLen = 0;
        for (int v : adjList[u]) {
            maxLen = Math.max(maxLen, 1 + dfs(v, adjList, memo));
        }

        memo[u] = maxLen;
        return maxLen;
    }
}