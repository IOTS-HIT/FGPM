package algorithm;

import core.*;
import util.TimeLogger;

import java.util.*;

/**
 * FGPMiner 变体 2 (FGPM_cttm) —— 仅 CTTM 优化
 *
 * 与 SGriteMiner 的唯一区别：
 *   邻接矩阵从 byte[n²] (AdjacencyMatrix) 换为 byte[n*(n-1)/2] (TriStateMatrix)
 *
 * 带来的提升：
 *   · 内存：n*(n-1)/2 字节 ≈ 基线的 1/2
 *   · AND 操作：处理 n*(n-1)/2 个字节 ≈ 基线的 1/2
 *   · 1-项集矩阵构建：仅遍历上三角，迭代次数约减半
 *   · getComplement() 替代 transpose()：O(n*(n-1)/2) 无需转置
 *
 * 1-项集支持度计算仍走 DFS（无 LCSE），体现单独 CTTM 的贡献。
 */
public class FGPMiner_2 {

    public List<GradualPattern2> mine(Dataset dataset, double minSupp) {
        int n = dataset.getNumRows();
        int m = dataset.getNumCols();

        Map<Integer, TriStateMatrix> incMatrices = new HashMap<>();
        Map<Integer, TriStateMatrix> decMatrices = new HashMap<>();
        List<GradualPattern2> frequentPos1 = new ArrayList<>();
        List<GradualPattern2> result = new ArrayList<>();

        // ===== Step 1: 仅遍历上三角构建 CTTM，再计算支持度过滤 =====
        for (int i = 0; i < m; i++) {
            // [CTTM 核心] 仅遍历 n*(n-1)/2 个对，约为全矩阵的一半
            TriStateMatrix incMatrix = new TriStateMatrix(n);
            for (int u = 0; u < n; u++) {
                for (int v = u + 1; v < n; v++) {
                    double valU = dataset.getValue(u, i);
                    double valV = dataset.getValue(v, i);
                    if      (valU < valV) incMatrix.setRelation(u, v, true);   // state=1: u→v
                    else if (valU > valV) incMatrix.setRelation(u, v, false);  // state=2: v→u
                    // 相等：state 保持 0（无边）
                }
            }

            GradualItem itemPlus = new GradualItem(i, dataset.getAttributeName(i), Variation.INCREASING);
            GradualPattern2 pPlus = new GradualPattern2(itemPlus);
            pPlus.setTriStateMatrix(incMatrix);

            TimeLogger.start("Support_Evaluation_v2");
            double supp = SupportEvaluator2.evaluateSupport(pPlus);
            TimeLogger.stop("Support_Evaluation_v2");

            if (supp >= minSupp) {
                frequentPos1.add(pPlus);
                result.add(pPlus);
                incMatrices.put(i, incMatrix);
                // [O(n*(n-1)/2) 互补] 替代 O(n²) 转置，1↔2 状态交换即可
                decMatrices.put(i, incMatrix.getComplement());
                util.MemoryLogger.check();
            }
        }

        // ===== Step 2: DFS 扩展（CTTM AND，无剪枝）=====
        for (GradualPattern2 prefix : frequentPos1) {
            int lastIdx = prefix.getItems().get(0).getAttributeIndex();
            dfsExpand(prefix, lastIdx, minSupp, m, incMatrices, decMatrices, dataset, result);
        }
        return result;
    }

    private void dfsExpand(GradualPattern2 prefix, int lastIdx, double minSupp, int m,
                           Map<Integer, TriStateMatrix> incMatrices,
                           Map<Integer, TriStateMatrix> decMatrices,
                           Dataset dataset, List<GradualPattern2> result) {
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

    private void processCandidate(GradualPattern2 prefix, GradualItem newItem,
                                  TriStateMatrix itemMatrix, int nextAttr,
                                  double minSupp, int m,
                                  Map<Integer, TriStateMatrix> incMatrices,
                                  Map<Integer, TriStateMatrix> decMatrices,
                                  Dataset dataset, List<GradualPattern2> result) {
        List<GradualItem> newItems = new ArrayList<>(prefix.getItems());
        newItems.add(newItem);
        GradualPattern2 candidate = new GradualPattern2(newItems);

        // [CTTM AND 核心] 处理 n*(n-1)/2 个字节，严格为 baseline AND 的一半
        TimeLogger.start("Matrix_AND_Operation_v2");
        TriStateMatrix candMatrix = prefix.getTriStateMatrix().and(itemMatrix);
        TimeLogger.stop("Matrix_AND_Operation_v2");
        candidate.setTriStateMatrix(candMatrix);

        TimeLogger.start("Support_Evaluation_v2");
        double supp = SupportEvaluator2.evaluateSupport(candidate);
        TimeLogger.stop("Support_Evaluation_v2");

        util.MemoryLogger.check();

        if (supp >= minSupp) {
            result.add(candidate);
            dfsExpand(candidate, nextAttr, minSupp, m, incMatrices, decMatrices, dataset, result);
        }
    }
}