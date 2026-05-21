package core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 渐进模式 (Gradual Pattern / Gradual Itemset)
 * 扩展版：添加了 outDegrees 数组，作为支持度最长路径计算过程中的 O(n) 副产物，用于高效剪枝。
 */
public class GradualPattern {

    private final List<GradualItem> items;
    private AdjacencyMatrix adjacencyMatrix;
    private double support;
    private int[] outDegrees; // [新增副产物] 每个节点的精确出度，用于 O(n) 的前置上界推导剪枝

    public GradualPattern(List<GradualItem> items) {
        this.items = new ArrayList<>(items);
        Collections.sort(this.items);
    }

    public GradualPattern(GradualItem item) {
        this.items = new ArrayList<>();
        this.items.add(item);
    }

    public List<GradualItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public int length() {
        return items.size();
    }

    public AdjacencyMatrix getAdjacencyMatrix() {
        return adjacencyMatrix;
    }

    public void setAdjacencyMatrix(AdjacencyMatrix adjacencyMatrix) {
        this.adjacencyMatrix = adjacencyMatrix;
    }

    public double getSupport() {
        return support;
    }

    public void setSupport(double support) {
        this.support = support;
    }

    public int[] getOutDegrees() {
        return outDegrees;
    }

    public void setOutDegrees(int[] outDegrees) {
        this.outDegrees = outDegrees;
    }

    public boolean hasContradiction() {
        for (int i = 0; i < items.size() - 1; i++) {
            if (items.get(i).getAttributeIndex() == items.get(i + 1).getAttributeIndex()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GradualPattern that = (GradualPattern) o;
        return Objects.equals(items, that.items);
    }

    @Override
    public int hashCode() {
        return Objects.hash(items);
    }

    @Override
    public String toString() {
        return "{" + items.stream()
                .map(item -> item.getAttributeName() + item.getVariation().getSymbol())
                .collect(java.util.stream.Collectors.joining(", ")) + "}";
    }
}