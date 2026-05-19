package algorithm;

import core.*;
import util.TimeLogger;

import java.util.*;

/**
 * FGPMiner variant 3 — Optimization: heuristic pre-DFS pruning.
 *
 * Before running the full O(n²) memoized DFS for support evaluation,
 * three fast upper-bound checks are performed on the matrix:
 *   1. max out-degree < minL  → impossible to have path of length minL
 *   2. active nodes < minL    → not enough nodes for a path
 *   3. total edges < minL*(minL+1)/2 → insufficient edge density
 * If any check fails, DFS is skipped and support is set to 0.
 * Uses FullMatrix + O(n) hash-dedup 1-itemset support.
 */
public class FGPMiner_3 {

    public List<GradualPattern> mine(Dataset dataset, double minSupp) {
        int numRows = dataset.getNumRows();
        int numCols = dataset.getNumCols();
        int minL = (int) Math.ceil(minSupp * (numRows - 1));

        Map<Integer, IMatrix> incMatrices = new HashMap<>();
        Map<Integer, IMatrix> decMatrices = new HashMap<>();
        List<GradualPattern> frequentPositive1Itemsets = new ArrayList<>();
        List<GradualPattern> allFrequentPatterns = new ArrayList<>();

        // ── Step 1: O(n) hash-dedup + delayed matrix construction ──
        for (int i = 0; i < numCols; i++) {
            Set<Double> uniqueValues = new HashSet<>();
            for (int r = 0; r < numRows; r++) {
                uniqueValues.add(dataset.getValue(r, i));
            }
            double supp = (double) (uniqueValues.size() - 1) / (numRows - 1);

            if (supp >= minSupp) {
                FullMatrix incMatrix = new FullMatrix(numRows);
                for (int u = 0; u < numRows; u++) {
                    for (int v = 0; v < numRows; v++) {
                        if (u != v && dataset.getValue(u, i) < dataset.getValue(v, i)) {
                            incMatrix.set(u, v);
                        }
                    }
                }

                GradualItem itemPlus = new GradualItem(i, dataset.getAttributeName(i), Variation.INCREASING);
                GradualPattern pPlus = new GradualPattern(itemPlus);
                pPlus.setMatrix(incMatrix);
                pPlus.setSupport(supp);

                frequentPositive1Itemsets.add(pPlus);
                allFrequentPatterns.add(pPlus);
                incMatrices.put(i, incMatrix);
                decMatrices.put(i, incMatrix.complement());
                util.MemoryLogger.check();
            }
        }

        // ── Step 2 & 3: DFS expansion with pruning support evaluator ──
        for (GradualPattern prefix : frequentPositive1Itemsets) {
            int lastAttrIndex = prefix.getItems().get(0).getAttributeIndex();
            dfsExpand(prefix, lastAttrIndex, minSupp, minL, numCols, incMatrices, decMatrices, dataset, allFrequentPatterns);
        }

        return allFrequentPatterns;
    }

    private void dfsExpand(GradualPattern prefix, int lastAttrIndex, double minSupp, int minL, int numCols,
                           Map<Integer, IMatrix> incMatrices, Map<Integer, IMatrix> decMatrices,
                           Dataset dataset, List<GradualPattern> allFrequentPatterns) {
        for (int nextAttr = lastAttrIndex + 1; nextAttr < numCols; nextAttr++) {
            if (!incMatrices.containsKey(nextAttr)) continue;

            GradualItem itemPlus = new GradualItem(nextAttr, dataset.getAttributeName(nextAttr), Variation.INCREASING);
            processCandidate(prefix, itemPlus, incMatrices.get(nextAttr), nextAttr, minSupp, minL, numCols, incMatrices, decMatrices, dataset, allFrequentPatterns);

            GradualItem itemMinus = new GradualItem(nextAttr, dataset.getAttributeName(nextAttr), Variation.DECREASING);
            processCandidate(prefix, itemMinus, decMatrices.get(nextAttr), nextAttr, minSupp, minL, numCols, incMatrices, decMatrices, dataset, allFrequentPatterns);
        }
    }

    private void processCandidate(GradualPattern prefix, GradualItem newItem, IMatrix itemMatrix,
                                  int nextAttr, double minSupp, int minL, int numCols,
                                  Map<Integer, IMatrix> incMatrices, Map<Integer, IMatrix> decMatrices,
                                  Dataset dataset, List<GradualPattern> allFrequentPatterns) {
        List<GradualItem> newItems = new ArrayList<>(prefix.getItems());
        newItems.add(newItem);
        GradualPattern candidate = new GradualPattern(newItems);

        TimeLogger.start("Matrix_AND_Operation");
        IMatrix candidateMatrix = prefix.getMatrix().and(itemMatrix);
        TimeLogger.stop("Matrix_AND_Operation");
        candidate.setMatrix(candidateMatrix);

        TimeLogger.start("Support_Evaluation");
        double supp = SupportEvaluator.evaluateSupportWithPruning(candidate, minL);
        TimeLogger.stop("Support_Evaluation");

        util.MemoryLogger.check();

        if (supp >= minSupp) {
            allFrequentPatterns.add(candidate);
            dfsExpand(candidate, nextAttr, minSupp, minL, numCols, incMatrices, decMatrices, dataset, allFrequentPatterns);
        }
    }
}
