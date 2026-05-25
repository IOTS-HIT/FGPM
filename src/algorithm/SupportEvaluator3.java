package algorithm;

import core.GradualPattern3;

import java.util.Arrays;

/**
 * 渐进模式极速支持度评估器
 * 专为稀疏邻接表打造，彻底消除无用节点的遍历
 */
public class SupportEvaluator3 {

    public static double evaluateSupport(GradualPattern3 pattern, int n) {
        short[][] adjList = pattern.getAdjList();
        if (adjList == null) {
            pattern.setSupport(0.0);
            return 0.0;
        }

        int[] memo = new int[n];
        Arrays.fill(memo, -1);

        int maxPath = 0;
        // 在深度剪枝加持下，大量的无出度节点直接被跳过，DFS效率极高
        for (int i = 0; i < n; i++) {
            maxPath = Math.max(maxPath, dfs(i, adjList, memo));
        }

        double support = (double) maxPath / (n - 1);
        pattern.setSupport(support);
        return support;
    }

    private static int dfs(int u, short[][] adjList, int[] memo) {
        if (memo[u] != -1) return memo[u];
        // 如果该节点没有分配边数组，证明没有出度，路径长为0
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