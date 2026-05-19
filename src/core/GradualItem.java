package core;

import java.util.Objects;

/**
 * 渐进项 (Gradual Item)
 * 对应文献 Definition 2.1
 * 包含一个属性的索引（代表某一列）和它的变化趋势（递增/递减）
 */
public class GradualItem implements Comparable<GradualItem> {

    private final int attributeIndex;   // 属性在数据集中的列索引 (如 0代表Age)
    private final String attributeName; // 属性名 (仅用于展示, 如 "Age")
    private final Variation variation;  // 变化趋势 (+ 或 -)

    public GradualItem(int attributeIndex, String attributeName, Variation variation) {
        this.attributeIndex = attributeIndex;
        this.attributeName = attributeName;
        this.variation = variation;
    }

    public int getAttributeIndex() {
        return attributeIndex;
    }

    public String getAttributeName() {
        return attributeName;
    }

    public Variation getVariation() {
        return variation;
    }

    /**
     * 获取当前渐进项的互补项 (例如 A+ 的互补项是 A-)
     */
    public GradualItem getComplement() {
        return new GradualItem(this.attributeIndex, this.attributeName, this.variation.getComplement());
    }

    /**
     * 判定两个渐进项是否完全相同
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GradualItem that = (GradualItem) o;
        return attributeIndex == that.attributeIndex && variation == that.variation;
    }

    @Override
    public int hashCode() {
        return Objects.hash(attributeIndex, variation);
    }

    /**
     * 实现字典序排序 (Lexicographical order)
     * 先按属性索引比较，属性相同时，INCREASING (+) 排在 DECREASING (-) 前面
     */
    @Override
    public int compareTo(GradualItem other) {
        if (this.attributeIndex != other.attributeIndex) {
            return Integer.compare(this.attributeIndex, other.attributeIndex);
        }
        // 同一个属性，先 + 后 -
        if (this.variation != other.variation) {
            return this.variation == Variation.INCREASING ? -1 : 1;
        }
        return 0;
    }

    @Override
    public String toString() {
        return attributeName + variation.getSymbol();
    }
}