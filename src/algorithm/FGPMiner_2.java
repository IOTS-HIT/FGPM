package algorithm;

import core.*;
import util.TimeLogger;

import java.util.*;

/**
 * FGPMiner variant 2 — Optimization: Compact upper-triangular 3-state matrix.
 *
 * Uses CompactTriMatrix which stores only the upper triangle (i < j) with
 * 2-bit encoding per cell (lt/gt states). This approximately halves the
 * bit storage vs FullMatrix and provides O(1) complement via view flip.
 *
 * Also uses upper-tri-only traversal for 1-itemset construction (O(n²/2)
 * instead of O(n²) pair comparisons).
 */
public class FGPMiner_2 {

    public List<GradualPattern> mine(Dataset dataset, double minSupp) {
        int numRows = dataset.getNumRows();
        int numCols = dataset.getNumCols();

        Map<Integer, IMatrix> incMatrices = new HashMap<>();
        Map<Integer, IMatrix> decMatrices = new HashMap<>();
        List<GradualPattern> frequentPositive1Itemsets = new ArrayList<>();
        List<GradualPattern> allFrequentPatterns = new ArrayList<>();

        // ── Step 1: Upper-tri-only traversal for 1-itemsets ──
        for (int i = 0; i < numCols; i++) {
            CompactTriMatrix incMatrix = new CompactTriMatrix(numRows);

            // Only traverse upper triangle (u < v)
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

            TimeLogger.start("Support_Evaluation");
            double supp = SupportEvaluator.evaluateSupport(pPlus);
            TimeLogger.stop("Support_Evaluation");

            if (supp >= minSupp) {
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
