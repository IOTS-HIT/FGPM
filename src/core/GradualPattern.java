package core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 渐进模式 (Gradual Pattern / Gradual Itemset)
 * 对应文献 Definition 2.2 和 2.4
 * 由一组按字典序排列的 GradualItem 组成，并携带其邻接矩阵和支持度。
 */
public class GradualPattern {

    // 组成该模式的渐进项集合 (必须保持有序)
    private final List<GradualItem> items;

    // 该模式在数据集上导出的邻接矩阵 (用于支持度计算和生成下一层模式)
    private AdjacencyMatrix adjacencyMatrix;

    // 该模式的渐进支持度 (Gradual Support)
    private double support;

    /**
     * 构造函数 (传入 item 列表)
     * 内部会自动对其进行字典序排序，保证模式的唯一性表示
     */
    public GradualPattern(List<GradualItem> items) {
        this.items = new ArrayList<>(items);
        Collections.sort(this.items); // 确保内部始终维持字典序
    }

    /**
     * 构造函数 (从单个渐进项构造，即长度为 1 的模式)
     */
    public GradualPattern(GradualItem item) {
        this.items = new ArrayList<>();
        this.items.add(item);
    }

    public List<GradualItem> getItems() {
        return Collections.unmodifiableList(items); // 返回不可变列表，保护内部数据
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

    /**
     * 判断当前模式是否与另一个模式发生属性冲突（即同一属性既要求递增又要求递减）
     * 文献中提到需要 skipping contradictory patterns (跳过矛盾模式)
     */
    public boolean hasContradiction() {
        for (int i = 0; i < items.size() - 1; i++) {
            // 因为列表是按字典序排好的，同一个属性的不同变化趋势必定相邻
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
        // 输出格式例如: {A+, S-}
        return "{" + items.stream()
                .map(GradualItem::toString)
                .collect(Collectors.joining(", ")) + "}";
    }
}