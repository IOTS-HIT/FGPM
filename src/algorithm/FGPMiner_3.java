package algorithm;

import core.*;
import util.TimeLogger;

import java.util.*;

/**
 * FGPMiner 变体 3 (FGPM_prun) —— 仅启发式上界剪枝优化
 *
 * 与 SGriteMiner 的唯一区别：
 *   在多项集 DFS 每次候选评估前，先执行三重上界剪枝：
 *     ① 最大出度  ≥ minL
 *     ② 活跃节点数 ≥ minL
 *     ③ 总边数    ≥ minL*(minL+1)/2
 *   任一不满足则直接返回，跳过 DFS 并剪掉整棵子树。
 *
 * 1-项集阶段与 SGriteMiner 完全相同（无 LCSE，完整 O(n²) 构建）。
 * 矩阵类型与 SGriteMiner 相同（AdjacencyMatrix byte[n²]），公平单点对比。
 */
public class FGPMiner_3 {

    public List<GradualPattern> mine(Dataset dataset, double minSupp) {
        int n = dataset.getNumRows();
        int m = dataset.getNumCols();
        // 预计算最短频繁路径长度
        int minL = (int) Math.ceil(minSupp * (n - 1));

        Map<Integer, AdjacencyMatrix> incMatrices = new HashMap<>();
        Map<Integer, AdjacencyMatrix> decMatrices = new HashMap<>();
        List<GradualPattern> frequentPos1 = new ArrayList<>();
        List<GradualPattern> result = new ArrayList<>();

        // ===== Step 1: Baseline 初始化（无 LCSE，与 SGriteMiner 完全相同）=====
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

        // ===== Step 2: DFS 扩展（带三重上界剪枝）=====
        for (GradualPattern prefix : frequentPos1) {
            int lastIdx = prefix.getItems().get(0).getAttributeIndex();
            dfsExpand(prefix, lastIdx, minSupp, minL, m,
                    incMatrices, decMatrices, dataset, result);
            prefix.setAdjacencyMatrix(null);
        }
        return result;
    }

    private void dfsExpand(GradualPattern prefix, int lastIdx,
                           double minSupp, int minL, int m,
                           Map<Integer, AdjacencyMatrix> incMatrices,
                           Map<Integer, AdjacencyMatrix> decMatrices,
                           Dataset dataset, List<GradualPattern> result) {
        for (int next = lastIdx + 1; next < m; next++) {
            if (!incMatrices.containsKey(next)) continue;
            String name = dataset.getAttributeName(next);

            processCandidate(prefix,
                    new GradualItem(next, name, Variation.INCREASING),
                    incMatrices.get(next), next, minSupp, minL, m,
                    incMatrices, decMatrices, dataset, result);

            processCandidate(prefix,
                    new GradualItem(next, name, Variation.DECREASING),
                    decMatrices.get(next), next, minSupp, minL, m,
                    incMatrices, decMatrices, dataset, result);
        }
    }

    private void processCandidate(GradualPattern prefix, GradualItem newItem,
                                  AdjacencyMatrix itemMatrix, int nextAttr,
                                  double minSupp, int minL, int m,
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

        // [剪枝核心] 三重上界检查，通过后才执行 DFS
        TimeLogger.start("Support_Evaluation");
        double supp = SupportEvaluator3.evaluateSupportWithPruning(candidate, minL);
        TimeLogger.stop("Support_Evaluation");

        util.MemoryLogger.check();

        if (supp >= minSupp) {
            result.add(candidate);
            dfsExpand(candidate, nextAttr, minSupp, minL, m,
                    incMatrices, decMatrices, dataset, result);
            candidate.setAdjacencyMatrix(null); // 释放矩阵内存，只保留 items 和 support
        }
    }
}