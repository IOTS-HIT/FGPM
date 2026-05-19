package algorithm;

import core.GradualPattern2;
import core.TriStateMatrix;

import java.util.Arrays;

/**
 * 渐进模式支持度评估器（CTTM + 三重启发式剪枝组合版）
 *
 * 专为完整版 FGPMiner 设计，结合：
 *   (2) CTTM：仅扫描上三角 n*(n-1)/2 个元素（AND 和剪枝扫描均只需一半计算量）
 *   (3) 三重剪枝：基于传递闭包特性，在 DFS 前快速排除无望候选
 *
 * 剪枝扫描：O(n*(n-1)/2)（比 AdjacencyMatrix 版少一半）
 * DFS：O(n²)（与 SupportEvaluator2 相同）
 */
public class SupportEvaluatorFGPM {

    /**
     * @param pattern 候选渐进模式（已设置 TriStateMatrix）
     * @param minL    频繁所需最短路径长度，= ceil(minSupp * (n-1))
     */
    public static double evaluateSupportWithPruning(GradualPattern2 pattern, int minL) {
        TriStateMatrix matrix = pattern.getTriStateMatrix();
        int n = matrix.getSize();
        if (n <= 1) { pattern.setSupport(0.0); return 0.0; }

        byte[] upper = matrix.getUpper();

        // ===== 第一阶段：仅扫描上三角，收集三重剪枝统计量 =====
        // 遍历 n*(n-1)/2 个元素，同时推导每个节点的出度
        int[] outDeg = new int[n];
        int totalEdges = 0;

        for (int i = 0; i < n; i++) {
            int rs = matrix.rowStart(i);            // 行起始偏移
            for (int j = i + 1; j < n; j++) {
                byte state = upper[rs + j - i - 1];
                if (state == 1) {
                    outDeg[i]++;    // 前向边 i→j，i 的出度+1
                    totalEdges++;
                } else if (state == 2) {
                    outDeg[j]++;    // 后向边 j→i，j 的出度+1
                    totalEdges++;
                }
            }
        }

        int maxOutDeg = 0, activeNodes = 0;
        for (int d : outDeg) {
            if (d > 0)       activeNodes++;
            if (d > maxOutDeg) maxOutDeg = d;
        }

        // ===== 第二阶段：三重上界剪枝 =====
        long minEdgesRequired = ((long) minL * (minL + 1)) / 2;
        if (maxOutDeg < minL || activeNodes < minL || totalEdges < minEdgesRequired) {
            pattern.setSupport(0.0);
            return 0.0;
        }

        // ===== 第三阶段：上界通过，执行精确 DFS（上三角版） =====
        int[] memo = new int[n];
        Arrays.fill(memo, -1);
        int maxPath = 0;
        for (int i = 0; i < n; i++)
            maxPath = Math.max(maxPath, SupportEvaluator2.dfs(i, n, upper, memo));

        double support = (double) maxPath / (n - 1);
        pattern.setSupport(support);
        return support;
    }
}