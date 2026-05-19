package algorithm;

import core.GradualPattern2;
import core.TriStateMatrix;

import java.util.Arrays;

/**
 * 渐进模式支持度评估器（CTTM + 三重剪枝，优化版）
 *
 * 优化策略：
 *   1. 使用 andWithDegree() 融合结果，出度已统计，无需额外扫描
 *   2. 三重剪枝直接使用已有 degree[] 和 totalEdges
 *   3. 剪枝通过后，用 buildCSRFromDegree() 只需一次填充扫描
 *
 * 总扫描次数：AND+出度统计 1 次 + CSR 填充 1 次 + DFS
 * 旧版：AND 1 次 + 出度统计 1 次 + CSR 填充 1 次 + DFS = 3 次
 */
public class SupportEvaluatorFGPM {

    /**
     * 从 andWithDegree() 融合结果进行剪枝 + 精确 DFS
     *
     * @param matrix AND 结果矩阵
     * @param degree 已统计好的出度数组
     * @param minL   频繁所需最短路径长度
     * @return 支持度（0.0 表示被剪枝）
     */
    public static double evaluateSupportWithPruning(TriStateMatrix matrix, int[] degree, int minL) {
        int n = matrix.getSize();
        if (n <= 1) return 0.0;

        // ===== 三重上界剪枝（使用已有 degree[]）=====
        int maxOutDeg = 0, activeNodes = 0, totalEdges = 0;
        for (int d : degree) {
            totalEdges += d;
            if (d > 0) activeNodes++;
            if (d > maxOutDeg) maxOutDeg = d;
        }

        long minEdges = ((long) minL * (minL + 1)) / 2;
        if (maxOutDeg < minL || activeNodes < minL || totalEdges < minEdges) {
            return 0.0;
        }

        // ===== 剪枝通过，构建 CSR 并 DFS =====
        int[][] csr = matrix.buildCSRFromDegree(degree);
        int[] succIdx  = csr[0];
        int[] succList = csr[1];

        int[] memo = new int[n];
        Arrays.fill(memo, -1);
        int maxPath = 0;
        for (int i = 0; i < n; i++)
            maxPath = Math.max(maxPath, SupportEvaluator2.dfs(i, succIdx, succList, memo));

        return (double) maxPath / (n - 1);
    }

    /**
     * 保留兼容接口：从 GradualPattern2 评估（含剪枝）
     * 用于 1-项集的评估（走独立扫描路径）
     */
    public static double evaluateSupportWithPruning(GradualPattern2 pattern, int minL) {
        TriStateMatrix matrix = pattern.getTriStateMatrix();
        int n = matrix.getSize();
        if (n <= 1) { pattern.setSupport(0.0); return 0.0; }

        byte[] upper = matrix.getUpper();

        int[] degree = new int[n];
        int totalEdges = 0;

        for (int i = 0; i < n; i++) {
            int rs = matrix.rowStart(i);
            for (int j = i + 1; j < n; j++) {
                byte s = upper[rs + j - i - 1];
                if      (s == 1) { degree[i]++; totalEdges++; }
                else if (s == 2) { degree[j]++; totalEdges++; }
            }
        }

        int maxOutDeg = 0, activeNodes = 0;
        for (int d : degree) {
            if (d > 0) activeNodes++;
            if (d > maxOutDeg) maxOutDeg = d;
        }

        long minEdges = ((long) minL * (minL + 1)) / 2;
        if (maxOutDeg < minL || activeNodes < minL || totalEdges < minEdges) {
            pattern.setSupport(0.0);
            return 0.0;
        }

        int[][] csr = matrix.buildCSRFromDegree(degree);
        int[] succIdx  = csr[0];
        int[] succList = csr[1];

        int[] memo = new int[n];
        Arrays.fill(memo, -1);
        int maxPath = 0;
        for (int i = 0; i < n; i++)
            maxPath = Math.max(maxPath, SupportEvaluator2.dfs(i, succIdx, succList, memo));

        double support = (double) maxPath / (n - 1);
        pattern.setSupport(support);
        return support;
    }
}
