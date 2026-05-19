package algorithm;

import core.*;
import util.TimeLogger;

import java.util.*;

/**
 * FGPMiner variant 1 — Optimization: O(n) hash-dedup 1-itemset support.
 *
 * Instead of building the full matrix and running DFS for 1-itemsets,
 * support is computed as (uniqueValues - 1) / (n - 1). The matrix is
 * only built (O(n²) cost) if the 1-itemset passes the support threshold.
 * Uses FullMatrix for matrix storage.
 */
public class FGPMiner_1 {

    public List<GradualPattern> mine(Dataset dataset, double minSupp) {
        int numRows = dataset.getNumRows();
        int numCols = dataset.getNumCols();

        Map<Integer, IMatrix> incMatrices = new HashMap<>();
        Map<Integer, IMatrix> decMatrices = new HashMap<>();
        List<GradualPattern> frequentPositive1Itemsets = new ArrayList<>();
        List<GradualPattern> allFrequentPatterns = new ArrayList<>();

        // ── Step 1 (optimized): O(n) hash-dedup support, delayed matrix construction ──
        for (int i = 0; i < numCols; i++) {
            Set<Double> uniqueValues = new HashSet<>();
            for (int r = 0; r < numRows; r++) {
                uniqueValues.add(dataset.getValue(r, i));
            }
            double supp = (double) (uniqueValues.size() - 1) / (numRows - 1);

            if (supp >= minSupp) {
                // Only build the O(n²) matrix for frequent 1-itemsets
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
                pPlus.setSupport(supp); // exact support from hash-dedup, no DFS needed

                frequentPositive1Itemsets.add(pPlus);
                allFrequentPatterns.add(pPlus);
                incMatrices.put(i, incMatrix);
                decMatrices.put(i, incMatrix.complement());
                util.MemoryLogger.check();
            }
        }

        // ── Step 2 & 3: DFS expansion ──
        for (GradualPattern prefix : frequentPositive1Itemsets) {
            int lastAttrIndex = prefix.getItems().get(0).getAttributeIndex();
            dfsExpand(prefix, lastAttrIndex, minSupp, numCols, incMatrices, decMatrices, dataset, allFrequentPatterns);
        }

        return allFrequentPatterns;
    }

    private void dfsExpand(GradualPattern prefix, int lastAttrIndex, double minSupp, int numCols,
                           Map<Integer, IMatrix> incMatrices, Map<Integer, IMatrix> decMatrices,
                           Dataset dataset, List<GradualPattern> allFrequentPatterns) {
        for (int nextAttr = lastAttrIndex + 1; nextAttr < numCols; nextAttr++) {
            if (!incMatrices.containsKey(nextAttr)) continue;

            GradualItem itemPlus = new GradualItem(nextAttr, dataset.getAttributeName(nextAttr), Variation.INCREASING);
            processCandidate(prefix, itemPlus, incMatrices.get(nextAttr), nextAttr, minSupp, numCols, incMatrices, decMatrices, dataset, allFrequentPatterns);

            GradualItem itemMinus = new GradualItem(nextAttr, dataset.getAttributeName(nextAttr), Variation.DECREASING);
            processCandidate(prefix, itemMinus, decMatrices.get(nextAttr), nextAttr, minSupp, numCols, incMatrices, decMatrices, dataset, allFrequentPatterns);
        }
    }

    private void processCandidate(GradualPattern prefix, GradualItem newItem, IMatrix itemMatrix,
                                  int nextAttr, double minSupp, int numCols,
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
        double supp = SupportEvaluator.evaluateSupport(candidate);
        TimeLogger.stop("Support_Evaluation");

        util.MemoryLogger.check();

        if (supp >= minSupp) {
            allFrequentPatterns.add(candidate);
            dfsExpand(candidate, nextAttr, minSupp, numCols, incMatrices, decMatrices, dataset, allFrequentPatterns);
        }
    }
}
