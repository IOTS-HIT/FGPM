package algorithm;

import core.GradualPattern2;
import core.TriStateMatrix;

import java.util.Arrays;

/**
 * 渐进模式支持度评估器（适配 byte[] TriStateMatrix / CTTM）
 *
 * 关键：仅存储了上三角，因此 DFS 寻找出边时需从两个方向查询：
 *
 *   对节点 u 的出边 u→v：
 *     ① v > u：查询 upper[idx(u,v)] == 1 （前向边 i→j，u=i, v=j）
 *     ② v < u：查询 upper[idx(v,u)] == 2 （后向边 j→i，j=u, i=v，即 u→v）
 *
 * 时间：O(n²)（每节点合计扫描 ~n 个格子，与 SupportEvaluator 相当）
 * 访问量：每次仅访问 n*(n-1)/2 格，约为全矩阵的一半。
 */
public class SupportEvaluator2 {

    public static double evaluateSupport(GradualPattern2 pattern) {
        TriStateMatrix matrix = pattern.getTriStateMatrix();
        if (matrix == null)
            throw new IllegalStateException("邻接矩阵为空，无法计算支持度！");

        int n = matrix.getSize();
        if (n <= 1) { pattern.setSupport(0.0); return 0.0; }

        byte[] upper = matrix.getUpper();
        int[] memo = new int[n];
        Arrays.fill(memo, -1);

        int maxPath = 0;
        for (int i = 0; i < n; i++)
            maxPath = Math.max(maxPath, dfs(i, n, upper, memo));

        double support = (double) maxPath / (n - 1);
        pattern.setSupport(support);
        return support;
    }

    /**
     * 记忆化 DFS（上三角版本）
     *
     * 对节点 u 寻找所有出边 u→v：
     *
     *   情况①：v > u
     *     upper[rowStart(u) + (v-u-1)] == 1  →  前向边，u→v
     *
     *   情况②：v < u
     *     upper[rowStart(v) + (u-v-1)] == 2  →  后向边存储在 (v,u) 位置，
     *     state=2 表示 j→i 即 u→v（此时 j=u, i=v）
     */
    static int dfs(int u, int n, byte[] upper, int[] memo) {
        if (memo[u] != -1) return memo[u];
        int max = 0;

        // 情况①：v > u，查前向边（读取 upper 的第 u 行）
        int rs_u = u * n - ((u * (u + 1)) >> 1);   // rowStart(u)
        for (int v = u + 1; v < n; v++) {
            if (upper[rs_u + v - u - 1] == 1)
                max = Math.max(max, 1 + dfs(v, n, upper, memo));
        }

        // 情况②：v < u，查后向边（读取 upper 的第 v 行 → 列 u）
        for (int v = 0; v < u; v++) {
            int rs_v = v * n - ((v * (v + 1)) >> 1); // rowStart(v)
            if (upper[rs_v + u - v - 1] == 2)        // upper[idx(v,u)] == 2
                max = Math.max(max, 1 + dfs(v, n, upper, memo));
        }

        return memo[u] = max;
    }
}