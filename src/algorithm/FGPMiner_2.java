package algorithm;

import core.*;
import util.TimeLogger;

import java.util.*;

/**
 * FGPMiner 变体 2 (FGPM_cttm) —— 仅 CTTM 优化
 *
 * 与 SGriteMiner 的区别：
 *   邻接矩阵从 byte[n²] (AdjacencyMatrix) 换为 byte[n*(n-1)/2] (TriStateMatrix)
 *
 * 带来的提升：
 *   · 内存：n*(n-1)/2 字节 ≈ 基线的 1/2
 *   · AND 操作：处理 n*(n-1)/2 个字节 ≈ 基线的 1/2
 *   · 1-项集矩阵构建：仅遍历上三角，迭代次数约减半
 *   · getComplement() 替代 transpose()：O(n*(n-1)/2) 无需转置
 *   · andWithDegree() 融合 AND + 出度统计，省一次 upper[] 扫描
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
            TriStateMatrix incMatrix = new TriStateMatrix(n);
            for (int u = 0; u < n; u++) {
                for (int v = u + 1; v < n; v++) {
                    double valU = dataset.getValue(u, i);
                    double valV = dataset.getValue(v, i);
                    if      (valU < valV) incMatrix.setRelation(u, v, true);
                    else if (valU > valV) incMatrix.setRelation(u, v, false);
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
                decMatrices.put(i, incMatrix.getComplement());
                util.MemoryLogger.check();
            }
        }

        // ===== Step 2: DFS 扩展（CTTM AND + 融合出度统计，无剪枝）=====
        for (GradualPattern2 prefix : frequentPos1) {
            int lastIdx = prefix.getItems().get(0).getAttributeIndex();
            dfsExpand(prefix, lastIdx, minSupp, m, incMatrices, decMatrices, dataset, result);
            prefix.setTriStateMatrix(null);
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

        // 融合 AND + 出度统计：一次遍历同时完成 AND 运算和出度计算
        TimeLogger.start("Matrix_AND_Operation_v2");
        Object[] andResult = prefix.getTriStateMatrix().andWithDegree(itemMatrix);
        TimeLogger.stop("Matrix_AND_Operation_v2");

        TriStateMatrix candMatrix = (TriStateMatrix) andResult[0];
        int[] degree = (int[]) andResult[1];
        candidate.setTriStateMatrix(candMatrix);

        // 使用已有出度直接构建 CSR，省去度数统计扫描
        TimeLogger.start("Support_Evaluation_v2");
        double supp = SupportEvaluator2.evaluateSupport(candMatrix, degree);
        TimeLogger.stop("Support_Evaluation_v2");

        candidate.setSupport(supp);
        util.MemoryLogger.check();

        if (supp >= minSupp) {
            result.add(candidate);
            dfsExpand(candidate, nextAttr, minSupp, m, incMatrices, decMatrices, dataset, result);
            candidate.setTriStateMatrix(null);
        }
    }
}
