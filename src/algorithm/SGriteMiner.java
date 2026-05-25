package algorithm;

import core.*;
import util.CandidateCounter;
import util.TimeLogger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SGriteMiner —— Baseline 对照算法（DFS 版本）
 *
 * 无任何优化：
 *   · 1-项集：O(n²) 构建完整邻接矩阵 → 计算支持度 → 过滤
 *   · 多项集：AdjacencyMatrix AND (n² 字节) + 记忆化 DFS
 *
 * 使用 byte[] AdjacencyMatrix（公平比较基准）。
 */
public class SGriteMiner {

    public List<GradualPattern> mine(Dataset dataset, double minSupp) {
        int n = dataset.getNumRows();
        int m = dataset.getNumCols();

        Map<Integer, AdjacencyMatrix> incMatrices = new HashMap<>();
        Map<Integer, AdjacencyMatrix> decMatrices = new HashMap<>();
        List<GradualPattern> frequentPos1 = new ArrayList<>();
        List<GradualPattern> result = new ArrayList<>();

        // ===== Step 1: 逐列构建完整 n×n 矩阵，计算并过滤 1-项集 =====
        for (int i = 0; i < m; i++) {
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

            TimeLogger.start("Support_Evaluation");
            CandidateCounter.increment();
            double supp = SupportEvaluator.evaluateSupport(pPlus);
            TimeLogger.stop("Support_Evaluation");

            if (supp >= minSupp) {
                frequentPos1.add(pPlus);
                result.add(pPlus);
                incMatrices.put(i, incMatrix);
                decMatrices.put(i, incMatrix.transpose());
                util.MemoryLogger.check();
            }
        }

        // ===== Step 2: DFS 扩展多项集 =====
        for (GradualPattern prefix : frequentPos1) {
            int lastIdx = prefix.getItems().get(0).getAttributeIndex();
            dfsExpand(prefix, lastIdx, minSupp, m, incMatrices, decMatrices, dataset, result);
            prefix.setAdjacencyMatrix(null); // DFS 完成，释放 1-项集模式上的矩阵引用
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