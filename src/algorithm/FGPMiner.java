package algorithm;

import core.*;
import util.TimeLogger;
import util.MemoryLogger;

import java.util.*;

/**
 * FGPMiner 终极版
 *
 * 有机融合了以下三大优化策略：
 * 1. FGPM_lcse (变体1): 利用 HashSet 在 O(n) 时间内算出 1-项集精确支持度，免除初始化 DFS。
 * 2. FGPM_sparse (变体2): 折半搜索空间 + 抛弃矩阵使用稀疏邻接表，利用父节点边 O(1) 惰性过滤。
 * 3. FGPM_prun (变体3进化): 在生成子节点稀疏边的同时，实现零开销 (Zero-Overhead) 的精确图特征统计，
 * 在调用 DFS 前进行精确的 3 重上界剪枝。
 */
public class FGPMiner {

    public List<GradualPattern3> mine(Dataset dataset, double minSupp) {
        int n = dataset.getNumRows();
        int m = dataset.getNumCols();
        int minL = (int) Math.ceil(minSupp * (n - 1));

        Map<Integer, int[][]> incAdjLists = new HashMap<>();
        Map<Integer, int[][]> decAdjLists = new HashMap<>();
        List<GradualPattern3> frequentPos1 = new ArrayList<>();
        List<GradualPattern3> result = new ArrayList<>();

        // ===== Step 1: 融合 FGPMiner_1(LCSE) 与 折半搜索特性 =====
        for (int i = 0; i < m; i++) {
            String attrName = dataset.getAttributeName(i);

            // [LCSE优化] O(n) 极速计算精确支持度，不需要任何图结构
            Set<Double> uniqueVals = new HashSet<>();
            for (int r = 0; r < n; r++) uniqueVals.add(dataset.getValue(r, i));
            double supp = (double) (uniqueVals.size() - 1) / (n - 1);

            if (supp >= minSupp) {
                // [折半特性] 该列频繁，只建立正向模式放入搜索主列表
                GradualItem incItem = new GradualItem(i, attrName, Variation.INCREASING);
                GradualPattern3 incPattern = new GradualPattern3(incItem);
                incPattern.setSupport(supp);

                int[][] incAdj = new int[n][];
                int[][] decAdj = new int[n][];

                // [惰性结构] 既然频繁，构建正负向稀疏图供后续组合使用
                for (int u = 0; u < n; u++) {
                    int[] tInc = new int[n], tDec = new int[n];
                    int cInc = 0, cDec = 0;
                    double valU = dataset.getValue(u, i);

                    for (int v = 0; v < n; v++) {
                        if (u == v) continue;
                        double valV = dataset.getValue(v, i);
                        if (valU < valV) tInc[cInc++] = v;
                        else if (valU > valV) tDec[cDec++] = v;
                    }
                    if (cInc > 0) incAdj[u] = Arrays.copyOf(tInc, cInc);
                    if (cDec > 0) decAdj[u] = Arrays.copyOf(tDec, cDec);
                }

                incPattern.setAdjList(incAdj);
                frequentPos1.add(incPattern);
                result.add(incPattern);
                incAdjLists.put(i, incAdj);
                decAdjLists.put(i, decAdj);
            }
        }

        // ===== Step 2: DFS 深度搜索 =====
        for (GradualPattern3 fp1 : frequentPos1) {
            int startAttr = fp1.getItems().get(0).getAttributeIndex();
            dfsExpand(fp1, startAttr, minSupp, minL, m, incAdjLists, decAdjLists, dataset, result);
            fp1.setAdjList(null); // 释放首层内存
        }

        return result;
    }

    private void dfsExpand(GradualPattern3 prefix, int lastAttr, double minSupp, int minL, int m,
                           Map<Integer, int[][]> incAdjLists,
                           Map<Integer, int[][]> decAdjLists,
                           Dataset dataset, List<GradualPattern3> result) {
        for (int next = lastAttr + 1; next < m; next++) {
            String nextName = dataset.getAttributeName(next);

            if (incAdjLists.containsKey(next)) {
                processCandidate(prefix, new GradualItem(next, nextName, Variation.INCREASING),
                        next, minSupp, minL, dataset, result, incAdjLists, decAdjLists);
            }
            if (decAdjLists.containsKey(next)) {
                processCandidate(prefix, new GradualItem(next, nextName, Variation.DECREASING),
                        next, minSupp, minL, dataset, result, incAdjLists, decAdjLists);
            }
        }
    }

    private void processCandidate(GradualPattern3 prefix, GradualItem newItem,
                                  int nextAttr, double minSupp, int minL, Dataset dataset,
                                  List<GradualPattern3> result,
                                  Map<Integer, int[][]> incAdjLists,
                                  Map<Integer, int[][]> decAdjLists) {
        int n = dataset.getNumRows();
        int[][] parentAdj = prefix.getAdjList();
        int[][] childAdj = new int[n][];
        boolean isIncreasing = newItem.getVariation() == Variation.INCREASING;

        int maxOutDeg = 0;
        int activeNodes = 0;
        long totalEdges = 0;

        TimeLogger.start("Edge_Filtering_And_Bounds");
        // 【融合核心】：在 O(E_parent) 边过滤的同时，零额外开销统计精确图特征
        for (int u = 0; u < n; u++) {
            if (parentAdj[u] == null) continue;

            int[] tempEdges = new int[parentAdj[u].length];
            int edgeCount = 0;
            double valU = dataset.getValue(u, nextAttr);

            for (int v : parentAdj[u]) {
                double valV = dataset.getValue(v, nextAttr);
                if (isIncreasing ? valU < valV : valU > valV) {
                    tempEdges[edgeCount++] = v;
                }
            }

            if (edgeCount > 0) {
                childAdj[u] = Arrays.copyOf(tempEdges, edgeCount);
                // 实时伴随统计
                activeNodes++;
                totalEdges += edgeCount;
                if (edgeCount > maxOutDeg) maxOutDeg = edgeCount;
            }
        }
        TimeLogger.stop("Edge_Filtering_And_Bounds");

        // 【终极精确剪枝】：直接使用生成的精确特征，没有 O(n) 的虚假遍历
        long minEdgesRequired = ((long) minL * (minL + 1)) / 2;
        if (maxOutDeg < minL || activeNodes < minL || totalEdges < minEdgesRequired) {
            return; // 直接剪枝！无需跑 DFS。
        }

        List<GradualItem> newItems = new ArrayList<>(prefix.getItems());
        newItems.add(newItem);
        GradualPattern3 candidate = new GradualPattern3(newItems);
        candidate.setAdjList(childAdj);

        TimeLogger.start("Support_Evaluation");
        double supp = SupportEvaluator3.evaluateSupport(candidate, n);
        TimeLogger.stop("Support_Evaluation");

        MemoryLogger.check();

        if (supp >= minSupp) {
            result.add(candidate);
            dfsExpand(candidate, nextAttr, minSupp, minL, dataset.getNumCols(), incAdjLists, decAdjLists, dataset, result);
            candidate.setAdjList(null);
        }
    }
}