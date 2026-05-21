package algorithm;

import core.*;
import util.TimeLogger;
import util.MemoryLogger;

import java.util.*;

/**
 * FGPMiner 变体 2 (FGPM_sparse) —— 稀疏邻接表优化（取正向一半模式版本）
 */
public class FGPMiner_2 {

    public List<GradualPattern2> mine(Dataset dataset, double minSupp) {
        int n = dataset.getNumRows();
        int m = dataset.getNumCols();

        Map<Integer, int[][]> incAdjLists = new HashMap<>();
        Map<Integer, int[][]> decAdjLists = new HashMap<>();
        List<GradualPattern2> frequentPos1 = new ArrayList<>();
        List<GradualPattern2> result = new ArrayList<>();

        // ===== Step 1: 1-项集构建稀疏邻接表并过滤（只以正向 + 为源头扩展） =====
        for (int i = 0; i < m; i++) {
            String attrName = dataset.getAttributeName(i);

            // 1. 构建递增(+)的稀疏邻接表
            int[][] incAdj = new int[n][];
            for (int u = 0; u < n; u++) {
                int[] temp = new int[n];
                int count = 0;
                double valU = dataset.getValue(u, i);
                for (int v = 0; v < n; v++) {
                    if (u != v && valU < dataset.getValue(v, i)) {
                        temp[count++] = v;
                    }
                }
                if (count > 0) {
                    incAdj[u] = Arrays.copyOf(temp, count);
                }
            }

            GradualItem incItem = new GradualItem(i, attrName, Variation.INCREASING);
            GradualPattern2 incPattern = new GradualPattern2(incItem);
            incPattern.setAdjList(incAdj);

            // 仅对正向项计算支持度
            double incSupp = SupportEvaluator2.evaluateSupport(incPattern, n);
            if (incSupp >= minSupp) {
                frequentPos1.add(incPattern);
                result.add(incPattern);
                incAdjLists.put(i, incAdj);

                // 2. 【核心优化】：只有当该列频繁时，才构建递减(-)的稀疏邻接表
                // 仅用于后续 DFS 阶段作为右子树扩展项，不单独计算支持度，也不加入 frequentPos1
                int[][] decAdj = new int[n][];
                for (int u = 0; u < n; u++) {
                    int[] temp = new int[n];
                    int count = 0;
                    double valU = dataset.getValue(u, i);
                    for (int v = 0; v < n; v++) {
                        if (u != v && valU > dataset.getValue(v, i)) {
                            temp[count++] = v;
                        }
                    }
                    if (count > 0) {
                        decAdj[u] = Arrays.copyOf(temp, count);
                    }
                }
                decAdjLists.put(i, decAdj);
            }
        }

        // ===== Step 2: 深度优先搜索 (DFS) 扩展多项集 =====
        for (GradualPattern2 fp1 : frequentPos1) {
            int startAttr = fp1.getItems().get(0).getAttributeIndex();
            dfsExpand(fp1, startAttr, minSupp, m, incAdjLists, decAdjLists, dataset, result);
        }

        return result;
    }

    private void dfsExpand(GradualPattern2 prefix, int lastAttr, double minSupp, int m,
                           Map<Integer, int[][]> incAdjLists,
                           Map<Integer, int[][]> decAdjLists,
                           Dataset dataset, List<GradualPattern2> result) {
        for (int next = lastAttr + 1; next < m; next++) {
            String nextName = dataset.getAttributeName(next);

            // 虽然后续扩展项可以是 + 或 -，但它们的前提是该属性在 1-项集阶段是频繁的
            if (incAdjLists.containsKey(next)) {
                processCandidate(prefix, new GradualItem(next, nextName, Variation.INCREASING),
                        next, minSupp, dataset, result, incAdjLists, decAdjLists);
            }
            if (decAdjLists.containsKey(next)) {
                processCandidate(prefix, new GradualItem(next, nextName, Variation.DECREASING),
                        next, minSupp, dataset, result, incAdjLists, decAdjLists);
            }
        }
    }

    private void processCandidate(GradualPattern2 prefix, GradualItem newItem,
                                  int nextAttr, double minSupp, Dataset dataset,
                                  List<GradualPattern2> result,
                                  Map<Integer, int[][]> incAdjLists,
                                  Map<Integer, int[][]> decAdjLists) {
        int n = dataset.getNumRows();
        int[][] parentAdj = prefix.getAdjList();
        int[][] childAdj = new int[n][];
        boolean isIncreasing = newItem.getVariation() == Variation.INCREASING;

        TimeLogger.start("Edge_Filtering_No_Matrix");
        for (int u = 0; u < n; u++) {
            if (parentAdj[u] == null || parentAdj[u].length == 0) continue;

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
            }
        }
        TimeLogger.stop("Edge_Filtering_No_Matrix");

        List<GradualItem> newItems = new ArrayList<>(prefix.getItems());
        newItems.add(newItem);
        GradualPattern2 candidate = new GradualPattern2(newItems);
        candidate.setAdjList(childAdj);

        TimeLogger.start("Support_Evaluation_v2");
        double supp = SupportEvaluator2.evaluateSupport(candidate, n);
        TimeLogger.stop("Support_Evaluation_v2");

        MemoryLogger.check();

        if (supp >= minSupp) {
            result.add(candidate);
            dfsExpand(candidate, nextAttr, minSupp, dataset.getNumCols(), incAdjLists, decAdjLists, dataset, result);
            candidate.setAdjList(null);
        }
    }
}