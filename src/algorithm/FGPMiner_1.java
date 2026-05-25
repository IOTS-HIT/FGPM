package algorithm;

import core.*;
import util.CandidateCounter;
import util.TimeLogger;

import java.util.*;

/**
 * FGPMiner 变体 1 (FGPM_lcse) —— 仅 LCSE 优化
 *
 * 与 SGriteMiner 的唯一区别：
 *   1-项集支持度通过 O(n) 哈希去重直接计算（Lemma 1），
 *   仅对支持度 ≥ minSupp 的属性才执行 O(n²) 矩阵构建。
 *
 * 多项集阶段与 SGriteMiner 完全相同（AdjacencyMatrix，无剪枝）。
 */
public class FGPMiner_1 {

    public List<GradualPattern> mine(Dataset dataset, double minSupp) {
        int n = dataset.getNumRows();
        int m = dataset.getNumCols();

        Map<Integer, AdjacencyMatrix> incMatrices = new HashMap<>();
        Map<Integer, AdjacencyMatrix> decMatrices = new HashMap<>();
        List<GradualPattern> frequentPos1 = new ArrayList<>();
        List<GradualPattern> result = new ArrayList<>();

        // ===== Step 1: LCSE —— O(n) 哈希去重，惰性构建矩阵 =====
        for (int i = 0; i < m; i++) {

            // [LCSE 核心] O(n) 计算精确支持度，无需构建矩阵
            Set<Double> uniqueVals = new HashSet<>();
            for (int r = 0; r < n; r++) uniqueVals.add(dataset.getValue(r, i));
            // Lemma 1：1-项集最长路径 = 唯一值个数 - 1
            double supp = (double) (uniqueVals.size() - 1) / (n - 1);
            CandidateCounter.increment();

            if (supp >= minSupp) {
                // [惰性实例化] 只有频繁时才构建 O(n²) 矩阵
                AdjacencyMatrix incMatrix = new AdjacencyMatrix(n);
                for (int u = 0; u < n; u++) {
                    for (int v = 0; v < n; v++) {
                        if (u != v && dataset.getValue(u, i) < dataset.getValue(v, i))
                            incMatrix.set(u, v);
                    }
                }

                GradualItem itemPlus = new GradualItem(i, dataset.getAttributeName(i), Variation.INCREASING);
                GradualPattern pPlus = new GradualPattern(itemPlus);
                pPlus.setAdjacencyMatrix(incMatrix);
                pPlus.setSupport(supp);     // LCSE 直接赋值，跳过 DFS 计算

                frequentPos1.add(pPlus);
                result.add(pPlus);
                incMatrices.put(i, incMatrix);
                decMatrices.put(i, incMatrix.transpose());
                util.MemoryLogger.check();
            }
            // 不频繁时：连矩阵都不建，同时跳过 DFS —— 双重节省
        }

        // ===== Step 2: DFS 扩展（与 Baseline 相同，无剪枝）=====
        for (GradualPattern prefix : frequentPos1) {
            int lastIdx = prefix.getItems().get(0).getAttributeIndex();
            dfsExpand(prefix, lastIdx, minSupp, m, incMatrices, decMatrices, dataset, result);
            prefix.setAdjacencyMatrix(null);
        }
        return result;
    }

    private void dfsExpand(GradualPattern prefix, int lastIdx, double minSupp, int m,
                           Map<Integer, AdjacencyMatrix> incMatrices,
                           Map<Integer, AdjacencyMatrix> decMatrices,
                           Dataset dataset, List<GradualPattern> result) {
        for (int next = lastIdx + 1; next < m; next++) {
            if (!incMatrices.containsKey(next)) continue;
            String name = dataset.getAttributeName(next);

            processCandidate(prefix,
                    new GradualItem(next, name, Variation.INCREASING),
                    incMatrices.get(next), next, minSupp, m,
                    incMatrices, decMatrices, dataset, result);

            processCandidate(prefix,
                    new GradualItem(next, name, Variation.DECREASING),
                    decMatrices.get(next), next, minSupp, m,
                    incMatrices, decMatrices, dataset, result);
        }
    }

    private void processCandidate(GradualPattern prefix, GradualItem newItem,
                                  AdjacencyMatrix itemMatrix, int nextAttr,
                                  double minSupp, int m,
                                  Map<Integer, AdjacencyMatrix> incMatrices,
                                  Map<Integer, AdjacencyMatrix> decMatrices,
                                  Dataset dataset, List<GradualPattern> result) {
        List<GradualItem> newItems = new ArrayList<>(prefix.getItems());
        newItems.add(newItem);
        GradualPattern candidate = new GradualPattern(newItems);

        TimeLogger.start("Matrix_AND_Operation");
        AdjacencyMatrix candMatrix = prefix.getAdjacencyMatrix().and(itemMatrix);
        TimeLogger.stop("Matrix_AND_Operation");
        candidate.setAdjacencyMatrix(candMatrix);

        TimeLogger.start("Support_Evaluation");
        CandidateCounter.increment();
        double supp = SupportEvaluator.evaluateSupport(candidate);
        TimeLogger.stop("Support_Evaluation");

        util.MemoryLogger.check();

        if (supp >= minSupp) {
            result.add(candidate);
            dfsExpand(candidate, nextAttr, minSupp, m, incMatrices, decMatrices, dataset, result);
            candidate.setAdjacencyMatrix(null); // 释放矩阵内存，只保留 items 和 support
        }
    }
}