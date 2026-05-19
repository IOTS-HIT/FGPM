package algorithm;

import core.*;
import util.TimeLogger;

import java.util.*;

/**
 * FGPMiner — Combined optimized gradual pattern miner.
 *
 * Integrates all three optimizations:
 *   1. O(n) hash-dedup 1-itemset support (uniqueValues-1)/(n-1), delayed matrix build
 *   2. CompactTriMatrix — upper-triangular 3-state storage (~half memory vs FullMatrix,
 *      O(1) complement via view flip, upper-tri-only 1-itemset construction)
 *   3. Heuristic pre-DFS pruning — max out-degree, active node count, edge count bounds
 *
 * This is the final unified optimized algorithm. All three optimizations compose
 * naturally since the IMatrix interface abstracts the matrix implementation, and
 * the pruning checks work on any IMatrix via outDegree().
 */
public class FGPMiner {

    public List<GradualPattern> mine(Dataset dataset, double minSupp) {
        int numRows = dataset.getNumRows();
        int numCols = dataset.getNumCols();
        int minL = (int) Math.ceil(minSupp * (numRows - 1));

        Map<Integer, IMatrix> incMatrices = new HashMap<>();
        Map<Integer, IMatrix> decMatrices = new HashMap<>();
        List<GradualPattern> frequentPositive1Itemsets = new ArrayList<>();
        List<GradualPattern> allFrequentPatterns = new ArrayList<>();

        // ── Step 1: O(n) hash-dedup + upper-tri-only CompactTriMatrix ──
        // Combines Optimizations 1 and 2
        for (int i = 0; i < numCols; i++) {
            // Opt 1: O(n) hash-dedup support
            Set<Double> uniqueValues = new HashSet<>();
            for (int r = 0; r < numRows; r++) {
                uniqueValues.add(dataset.getValue(r, i));
            }
            double supp = (double) (uniqueValues.size() - 1) / (numRows - 1);

            if (supp >= minSupp) {
                // Opt 2: upper-tri-only construction with CompactTriMatrix
                CompactTriMatrix incMatrix = new CompactTriMatrix(numRows);
                for (int u = 0; u < numRows; u++) {
                    for (int v = u + 1; v < numRows; v++) {
                        double valU = dataset.getValue(u, i);
                        double valV = dataset.getValue(v, i);
                        if (valU < valV) {
                            incMatrix.set(u, v);
                        } else if (valU > valV) {
                            incMatrix.set(v, u);
                        }
                    }
                }

                GradualItem itemPlus = new GradualItem(i, dataset.getAttributeName(i), Variation.INCREASING);
                GradualPattern pPlus = new GradualPattern(itemPlus);
                pPlus.setMatrix(incMatrix);
                pPlus.setSupport(supp); // exact from hash-dedup, no DFS needed

                frequentPositive1Itemsets.add(pPlus);
                allFrequentPatterns.add(pPlus);
                incMatrices.put(i, incMatrix);
                decMatrices.put(i, incMatrix.complement());
                util.MemoryLogger.check();
            }
        }

        // ── Step 2 & 3: DFS expansion with pruning ──
        // Combines Optimization 3 (pre-DFS pruning) with CompactTriMatrix AND ops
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

        // Opt 3: heuristic pruning before full DFS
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
