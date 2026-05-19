package algorithm;

import core.AdjacencyMatrix;
import core.GradualPattern;

import java.util.Arrays;

/**
 * 渐进模式支持度评估器（适配 byte[] AdjacencyMatrix）
 *
 * 算法：记忆化 DFS 在 DAG 中寻找最长路径
 * 时间：O(n²)（遍历 n 个节点，每节点检查 n 条潜在出边）
 */
public class SupportEvaluator {

    public static double evaluateSupport(GradualPattern pattern) {
        AdjacencyMatrix matrix = pattern.getAdjacencyMatrix();
        if (matrix == null)
            throw new IllegalStateException("邻接矩阵为空，无法计算支持度！");

        int n = matrix.getSize();
        if (n <= 1) { pattern.setSupport(0.0); return 0.0; }

        byte[] flat = matrix.getFlat();
        int[] memo = new int[n];
        Arrays.fill(memo, -1);

        int maxPath = 0;
        for (int i = 0; i < n; i++)
            maxPath = Math.max(maxPath, dfs(i, n, flat, memo));

        double support = (double) maxPath / (n - 1);
        pattern.setSupport(support);
        return support;
    }

    /**
     * 记忆化 DFS
     * 对节点 u，线性扫描 flat[u*n .. u*n+n-1]，跳过 0，找出所有出边
     */
    static int dfs(int u, int n, byte[] flat, int[] memo) {
        if (memo[u] != -1) return memo[u];
        int max = 0;
        int base = u * n;
        for (int v = 0; v < n; v++) {
            if (flat[base + v] == 1)
                max = Math.max(max, 1 + dfs(v, n, flat, memo));
        }
        return memo[u] = max;
    }
}