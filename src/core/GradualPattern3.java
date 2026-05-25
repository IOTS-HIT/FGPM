package core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 渐进模式终极版 (Gradual Pattern)
 * 采用稀疏邻接表 (Sparse Adjacency List) 实现，极限压缩内存
 */
public class GradualPattern3 {

    private final List<GradualItem> items;
    private short[][] adjList; // 稀疏邻接表，绝不使用稠密矩阵
    private double support;

    public GradualPattern3(List<GradualItem> items) {
        this.items = new ArrayList<>(items);
        Collections.sort(this.items);
    }

    public GradualPattern3(GradualItem item) {
        this.items = new ArrayList<>();
        this.items.add(item);
    }

    public List<GradualItem> getItems() { return Collections.unmodifiableList(items); }
    public short[][] getAdjList() { return adjList; }
    public void setAdjList(short[][] adjList) { this.adjList = adjList; }
    public double getSupport() { return support; }
    public void setSupport(double support) { this.support = support; }

    public int length() { return items.size(); }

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
        GradualPattern3 that = (GradualPattern3) o;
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