package algorithm;

import core.AdjacencyMatrix;
import core.GradualPattern;

import java.util.Arrays;
import java.util.BitSet;

/**
 * 优化点 3：基于"传递闭包特性的启发式上界剪枝"的支持度计算器
 */
public class SupportEvaluator3 {

    /**
     * @param pattern 候选渐进模式
     * @param minL    当前阈值下，判定为频繁所需要的"最小路径长度" (边数)
     */
    /* public static double evaluateSupportWithPruning(GradualPattern pattern, int minL) {
        AdjacencyMatrix matrix = pattern.getAdjacencyMatrix();
        int n = matrix.getSize();
        if (n <= 1) {
            pattern.setSupport(0.0);
            return 0.0;
        }

        // ==========================================
        // 【核心优化】：在 DFS 之前进行极速上界探测
        // ==========================================
        int maxOutDegree = 0;    // 最大出度
        int activeNodeCount = 0; // 出度 > 0 的节点数
        int totalEdges = 0;      // 总边数

        for (int i = 0; i < n; i++) {
            BitSet row = matrix.getRow(i);
            if (!row.isEmpty()) {
                activeNodeCount++;
                int outDeg = row.cardinality(); // 硬件级指令，极速求 1 的个数
                totalEdges += outDeg;
                if (outDeg > maxOutDegree) {
                    maxOutDegree = outDeg;
                }
            }
        }

        // --- 剪枝策略 1：最大出度界限 ---
        // 传递闭包图中，若要存在长度为 minL 的路径，必须存在出度至少为 minL 的起点
        if (maxOutDegree < minL) {
            pattern.setSupport(0.0);
            return 0.0; // 成功剪枝！省下了巨大的 DFS 开销！
        }

        // --- 剪枝策略 2：活跃节点数界限 ---
        // 长度为 minL 的路径，至少需要 minL 个能作为起点的节点
        if (activeNodeCount < minL) {
            pattern.setSupport(0.0);
            return 0.0;
        }

        // --- 剪枝策略 3：传递图总边数界限 ---
        // 传递闭包中，长度为 minL 的路径必定隐含了至少 minL*(minL+1)/2 条边
        int minRequiredEdges = (minL * (minL + 1)) / 2;
        if (totalEdges < minRequiredEdges) {
            pattern.setSupport(0.0);
            return 0.0;
        }

        // ==========================================
        // 上界探测通过，说明这个图很有可能满足阈值，执行精确的 DFS
        // ==========================================
        int[] memo = new int[n];
        Arrays.fill(memo, -1);

        int maxPathLength = 0;
        for (int i = 0; i < n; i++) {
            maxPathLength = Math.max(maxPathLength, dfs(i, matrix, memo));
            // 运行时早停优化：如果在 DFS 过程中已经发现了一条满足最小长度的路径，
            // 且你只关心是否频繁，还可以进一步加入早停机制 (这里保留原计算完整支持度的逻辑)
        }

        double support = (double) maxPathLength / (n - 1);
        pattern.setSupport(support);
        return support;
    }*/

    /* private static int dfs(int u, AdjacencyMatrix matrix, int[] memo) {
        if (memo[u] != -1) return memo[u];

        int maxLengthFromU = 0;
        BitSet row = matrix.getRow(u);

        for (int v = row.nextSetBit(0); v >= 0; v = row.nextSetBit(v + 1)) {
            maxLengthFromU = Math.max(maxLengthFromU, 1 + dfs(v, matrix, memo));
        }

        memo[u] = maxLengthFromU;
        return maxLengthFromU;
    }*/
}
