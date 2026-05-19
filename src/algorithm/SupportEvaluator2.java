package algorithm;

import core.TriStateMatrix;
import core.GradualPattern2;

import java.util.Arrays;
import java.util.BitSet;

/**
 * 适配三元上三角矩阵的 DAG 最长路径计算
 */
public class SupportEvaluator2 {

    public static double evaluateSupport(GradualPattern2 pattern) {
        TriStateMatrix matrix = pattern.getTriStateMatrix();
        if (matrix == null) throw new IllegalStateException("邻接矩阵为空！");

        int n = matrix.getSize();
        if (n <= 1) {
            pattern.setSupport(0.0);
            return 0.0;
        }

        int[] memo = new int[n];
        Arrays.fill(memo, -1);

        int maxPathLength = 0;
        for (int i = 0; i < n; i++) {
            maxPathLength = Math.max(maxPathLength, dfs(i, matrix, memo));
        }

        double support = (double) maxPathLength / (n - 1);
        pattern.setSupport(support);
        return support;
    }

    private static int dfs(int u, TriStateMatrix matrix, int[] memo) {
        if (memo[u] != -1) return memo[u];

        int maxLengthFromU = 0;

        // 寻边逻辑 1：针对目标节点 v > u，查询 ltBits (状态 1)
        BitSet ltRow = matrix.getLtRow(u);
        for (int v = ltRow.nextSetBit(u + 1); v >= 0; v = ltRow.nextSetBit(v + 1)) {
            maxLengthFromU = Math.max(maxLengthFromU, 1 + dfs(v, matrix, memo));
        }

        // 寻边逻辑 2：针对目标节点 v < u，u在上三角属于被指向列，需查询 gtBits (状态 0)
        // 状态 0 意味着 val_v > val_u，等价于 val_u < val_v，即有一条单向边 u -> v
        for (int v = 0; v < u; v++) {
            if (matrix.getGtRow(v).get(u)) {
                maxLengthFromU = Math.max(maxLengthFromU, 1 + dfs(v, matrix, memo));
            }
        }

        memo[u] = maxLengthFromU;
        return maxLengthFromU;
    }
}