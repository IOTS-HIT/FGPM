package algorithm;

import core.GradualPattern2;
import core.TriStateMatrix;

import java.util.Arrays;

/**
 * 渐进模式支持度评估器（CTTM + 三重剪枝，修正版）
 *
 * 关键优化：buildSuccessorCSR() 的扫描 与 剪枝统计量的收集 合并为同一次顺序扫描。
 *
 * 单次 O(n*(n-1)/2) 顺序扫描同时完成：
 *   (1) 统计各节点出度 → 用于剪枝 Theorem 1 & 2
 *   (2) 统计总边数   → 用于剪枝 Theorem 3
 *   (3) 建立 CSR 邻接表 → 供 DFS 使用
 */
public class SupportEvaluatorFGPM {

    public static double evaluateSupportWithPruning(GradualPattern2 pattern, int minL) {
        TriStateMatrix matrix = pattern.getTriStateMatrix();
        int n = matrix.getSize();
        if (n <= 1) { pattern.setSupport(0.0); return 0.0; }

        byte[] upper = matrix.getUpper();

        // ===== 第一次顺序扫描：统计出度，收集剪枝统计量 =====
        // 遍历 n*(n-1)/2 个字节，完全顺序，cache 友好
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

        // ===== 三重上界剪枝（Theorem 1-3）=====
        int maxOutDeg = 0, activeNodes = 0;
        for (int d : degree) {
            if (d > 0) activeNodes++;
            if (d > maxOutDeg) maxOutDeg = d;
        }

        long minEdges = ((long) minL * (minL + 1)) / 2;
        if (maxOutDeg < minL || activeNodes < minL || totalEdges < minEdges) {
            pattern.setSupport(0.0);
            return 0.0;   // 剪枝成功，跳过 DFS
        }

        // ===== 第二次顺序扫描：建立 CSR 邻接表 =====
        // 前缀和
        int[] succIdx = new int[n + 1];
        for (int i = 0; i < n; i++) succIdx[i + 1] = succIdx[i] + degree[i];

        int[] succList = new int[totalEdges];
        int[] cursor = succIdx.clone();

        for (int i = 0; i < n; i++) {
            int rs = matrix.rowStart(i);
            for (int j = i + 1; j < n; j++) {
                byte s = upper[rs + j - i - 1];
                if      (s == 1) succList[cursor[i]++] = j;
                else if (s == 2) succList[cursor[j]++] = i;
            }
        }

        // ===== DFS（CSR 版，顺序访问，无缓存缺失）=====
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