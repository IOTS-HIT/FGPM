package algorithm;

import core.AdjacencyMatrix;
import core.GradualPattern;

import java.util.Arrays;

/**
 * 渐进模式支持度评估器（三重启发式上界剪枝版，适配 byte[] AdjacencyMatrix）
 *
 * 剪枝策略（基于传递闭包特性，论文 Theorem 1-3）：
 *   若 DAG 存在长度 ≥ minL 的路径，则必须满足：
 *   ① 最大出度  ≥ minL          （Theorem 1: Max Out-degree Bound）
 *   ② 活跃节点数 ≥ minL         （Theorem 2: Active Nodes Bound）
 *   ③ 总边数    ≥ minL*(minL+1)/2 （Theorem 3: Transitive Edges Bound）
 *
 * 若任一条件不满足，立即返回 support=0，跳过昂贵的 DFS。
 */
public class SupportEvaluator3 {

    /**
     * @param pattern 候选渐进模式（已设置 AdjacencyMatrix）
     * @param minL    频繁所需的最短路径长度，= ceil(minSupp * (n-1))
     */
    public static double evaluateSupportWithPruning(GradualPattern pattern, int minL) {
        AdjacencyMatrix matrix = pattern.getAdjacencyMatrix();
        int n = matrix.getSize();
        if (n <= 1) { pattern.setSupport(0.0); return 0.0; }

        byte[] flat = matrix.getFlat();

        // ===== 第一阶段：O(n²) 单次扫描，同时收集三重剪枝所需统计量 =====
        int maxOutDeg = 0, activeNodes = 0, totalEdges = 0;

        for (int i = 0; i < n; i++) {
            int outDeg = 0;
            int base = i * n;
            for (int j = 0; j < n; j++)
                outDeg += flat[base + j];   // flat 值为 0 或 1，直接累加即可
            totalEdges += outDeg;
            if (outDeg > 0)      activeNodes++;
            if (outDeg > maxOutDeg) maxOutDeg = outDeg;
        }

        // ===== 第二阶段：三重上界剪枝 =====
        long minEdgesRequired = ((long) minL * (minL + 1)) / 2;
        if (maxOutDeg < minL || activeNodes < minL || totalEdges < minEdgesRequired) {
            pattern.setSupport(0.0);
            return 0.0;   // 剪枝成功，省去 DFS 开销
        }

        // ===== 第三阶段：三重上界均通过，执行精确 DFS =====
        int[] memo = new int[n];
        Arrays.fill(memo, -1);
        int maxPath = 0;
        for (int i = 0; i < n; i++)
            maxPath = Math.max(maxPath, SupportEvaluator.dfs(i, n, flat, memo));

        double support = (double) maxPath / (n - 1);
        pattern.setSupport(support);
        return support;
    }
}