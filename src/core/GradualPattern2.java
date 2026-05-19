package core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 专为 FGPMiner_2 (优化版本) 设计的候选模式
 * 内部承载的矩阵类型替换为 TriStateMatrix
 */
public class GradualPattern2 {

    private final List<GradualItem> items;
    private TriStateMatrix triStateMatrix;
    private double support;

    public GradualPattern2(List<GradualItem> items) {
        this.items = new ArrayList<>(items);
        Collections.sort(this.items);
    }

    public GradualPattern2(GradualItem item) {
        this.items = new ArrayList<>();
        this.items.add(item);
    }

    public List<GradualItem> getItems() { return Collections.unmodifiableList(items); }
    public TriStateMatrix getTriStateMatrix() { return triStateMatrix; }
    public void setTriStateMatrix(TriStateMatrix triStateMatrix) { this.triStateMatrix = triStateMatrix; }
    public double getSupport() { return support; }
    public void setSupport(double support) { this.support = support; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GradualPattern2 that = (GradualPattern2) o;
        return Objects.equals(items, that.items);
    }

    @Override
    public int hashCode() {
        return Objects.hash(items);
    }

    @Override
    public String toString() {
        return "{" + items.stream()
                .map(GradualItem::toString)
                .collect(Collectors.joining(", ")) + "}";
    }
}