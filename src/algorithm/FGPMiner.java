package algorithm;

import core.*;
import util.TimeLogger;

import java.util.*;

/**
 * FGPMiner —— 完整优化版渐进模式挖掘算法
 *
 * 集成三个优化点：
 *
 *   (1) LCSE (Linear Cardinality Support Evaluation)
 *       1-项集支持度 O(n) 哈希去重精确计算，仅对频繁属性惰性构建矩阵。
 *       剪掉：不频繁属性的 O(n²) 矩阵构建 + O(n²) DFS 支持度计算。
 *
 *   (2) CTTM (Condensed Ternary Topological Matrix)
 *       byte[n*(n-1)/2] 上三角矩阵，内存严格为 AdjacencyMatrix 的 1/2。
 *       AND 操作处理元素数量严格为 AdjacencyMatrix 的 1/2。
 *       getComplement() O(n*(n-1)/2) 替代 transpose() O(n²)。
 *
 *   (3) 三重启发式上界剪枝（基于传递闭包特性）
 *       AND 后扫描 n*(n-1)/2 元素，若任一上界不满足则整棵子树剪枝：
 *         ① 最大出度   ≥ minL
 *         ② 活跃节点数 ≥ minL
 *         ③ 总边数     ≥ minL*(minL+1)/2
 */
public class FGPMiner {

    public List<GradualPattern2> mine(Dataset dataset, double minSupp) {
        int n = dataset.getNumRows();
        int m = dataset.getNumCols();
        // 预计算频繁所需最短路径长度
        int minL = (int) Math.ceil(minSupp * (n - 1));

        Map<Integer, TriStateMatrix> incMatrices = new HashMap<>();
        Map<Integer, TriStateMatrix> decMatrices = new HashMap<>();
        List<GradualPattern2> frequentPos1 = new ArrayList<>();
        List<GradualPattern2> result = new ArrayList<>();

        // ===== Step 1: LCSE + CTTM 联合初始化 =====
        for (int i = 0; i < m; i++) {

            // ── (1) LCSE: O(n) 去重，精确计算 1-项集支持度 ──
            Set<Double> uniqueVals = new HashSet<>();
            for (int r = 0; r < n; r++) uniqueVals.add(dataset.getValue(r, i));
            double supp = (double) (uniqueVals.size() - 1) / (n - 1);

            if (supp >= minSupp) {
                // ── (2) CTTM: 仅遍历上三角，构建 byte[n*(n-1)/2] 矩阵 ──
                TriStateMatrix incMatrix = new TriStateMatrix(n);
                for (int u = 0; u < n; u++) {
                    for (int v = u + 1; v < n; v++) {
                        double valU = dataset.getValue(u, i);
                        double valV = dataset.getValue(v, i);
                        if      (valU < valV) incMatrix.setRelation(u, v, true);   // state=1
                        else if (valU > valV) incMatrix.setRelation(u, v, false);  // state=2
                    }
                }

                GradualItem itemPlus = new GradualItem(i, dataset.getAttributeName(i), Variation.INCREASING);
                GradualPattern2 pPlus = new GradualPattern2(itemPlus);
                pPlus.setTriStateMatrix(incMatrix);
                pPlus.setSupport(supp);    // LCSE 直接赋值，跳过 DFS

                frequentPos1.add(pPlus);
                result.add(pPlus);
                incMatrices.put(i, incMatrix);
                // getComplement() 替代 transpose()：O(n*(n-1)/2) 状态交换
                decMatrices.put(i, incMatrix.getComplement());
                util.MemoryLogger.check();
            }
            // 不频繁：矩阵和 DFS 全部跳过
        }

        // ===== Step 2: DFS 扩展（CTTM AND + 三重剪枝）=====
        for (GradualPattern2 prefix : frequentPos1) {
            int lastIdx = prefix.getItems().get(0).getAttributeIndex();
            dfsExpand(prefix, lastIdx, minSupp, minL, m,
                    incMatrices, decMatrices, dataset, result);
        }
        return result;
    }

    private void dfsExpand(GradualPattern2 prefix, int lastIdx,
                           double minSupp, int minL, int m,
                           Map<Integer, TriStateMatrix> incMatrices,
                           Map<Integer, TriStateMatrix> decMatrices,
                           Dataset dataset, List<GradualPattern2> result) {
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

    private void processCandidate(GradualPattern2 prefix, GradualItem newItem,
                                  TriStateMatrix itemMatrix, int nextAttr,
                                  double minSupp, int minL, int m,
                                  Map<Integer, TriStateMatrix> incMatrices,
                                  Map<Integer, TriStateMatrix> decMatrices,
                                  Dataset dataset, List<GradualPattern2> result) {
        List<GradualItem> newItems = new ArrayList<>(prefix.getItems());
        newItems.add(newItem);
        GradualPattern2 candidate = new GradualPattern2(newItems);

        // ── (2) CTTM AND: 处理 n*(n-1)/2 字节 ──
        TimeLogger.start("Matrix_AND_Operation");
        TriStateMatrix candMatrix = prefix.getTriStateMatrix().and(itemMatrix);
        TimeLogger.stop("Matrix_AND_Operation");
        candidate.setTriStateMatrix(candMatrix);

        // ── (3) 三重上界剪枝 + 精确 DFS ──
        TimeLogger.start("Support_Evaluation");
        double supp = SupportEvaluatorFGPM.evaluateSupportWithPruning(candidate, minL);
        TimeLogger.stop("Support_Evaluation");

        util.MemoryLogger.check();

        if (supp >= minSupp) {
            result.add(candidate);
            dfsExpand(candidate, nextAttr, minSupp, minL, m,
                    incMatrices, decMatrices, dataset, result);
        }
    }
}