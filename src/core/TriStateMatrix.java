package core;

import java.util.BitSet;

/**
 * 优化点 2：基于"三元上三角矩阵"的邻接矩阵
 * 仅存储上三角 (i < j)，利用单个 BitSet[] 数组的位偏移模拟三元逻辑：
 * - 每个 BitSet 的 [0, size-1] 位存储 lt 关系
 * - 每个 BitSet 的 [size, 2*size-1] 位存储 gt 关系
 */
public class TriStateMatrix {
    private final int size;
    // 使用一个 BitSet 数组来存储上三角矩阵的三元状态
    // 每个 BitSet 的前 size 位存储 lt 关系，后 size 位存储 gt 关系
    private final BitSet[] upperTriangularBits; // 存储上三角部分的 lt 和 gt 状态

    public TriStateMatrix(int size) {
        this.size = size;
        this.upperTriangularBits = new BitSet[size];
        for (int i = 0; i < size; i++) {
            // 每个 BitSet 至少需要 2 * size 位来存储 lt 和 gt 状态
            this.upperTriangularBits[i] = new BitSet(2 * size);
        }
    }

    /**
     * 设置三元状态 (强制保证 i < j)
     * 在单个 BitSet 中，通过偏移量区分 lt 和 gt 状态
     */
    public void setRelation(int i, int j, boolean isLessThan) {
        if (i >= j) return;
        if (isLessThan) {
            upperTriangularBits[i].set(j); // 设置 lt 状态位
            upperTriangularBits[i].clear(j + size); // 确保 gt 状态位为 0
        } else {
            upperTriangularBits[i].set(j + size); // 设置 gt 状态位
            upperTriangularBits[i].clear(j); // 确保 lt 状态位为 0
        }
    }

    // 获取 LT 状态的 BitSet 行 (克隆，避免外部修改)
    public BitSet getLtRow(int i) {
        BitSet ltRow = (BitSet) upperTriangularBits[i].clone();
        ltRow.clear(size, 2 * size); // 清除 gt 状态位
        return ltRow;
    }

    // 获取 GT 状态的 BitSet 行 (克隆，避免外部修改)
    public BitSet getGtRow(int i) {
        BitSet gtRow = (BitSet) upperTriangularBits[i].clone();
        gtRow.clear(0, size); // 清除 lt 状态位
        // 将 gt 状态位移动到 BitSet 的起始部分，以便像普通 BitSet 一样使用
        // 由于 BitSet 没有直接的位移操作，这里需要逐位拷贝或者重新构建
        BitSet shiftedGtRow = new BitSet(size);
        for (int j = gtRow.nextSetBit(size); j >= 0; j = gtRow.nextSetBit(j + 1)) {
            shiftedGtRow.set(j - size);
        }
        return shiftedGtRow;
    }

    public int getSize() {
        return size;
    }

    /**
     * 并行按位与 (AND)：直接消化了 ?*1=?, 1*0=? 等三元碰撞逻辑
     * 在单个 BitSet 中进行操作
     */
    public TriStateMatrix and(TriStateMatrix other) {
        TriStateMatrix result = new TriStateMatrix(this.size);
        for (int i = 0; i < this.size; i++) {
            // 克隆当前 BitSet，然后与 other 的对应 BitSet 进行 AND 操作
            result.upperTriangularBits[i] = (BitSet) this.upperTriangularBits[i].clone();
            result.upperTriangularBits[i].and(other.upperTriangularBits[i]);
        }
        return result;
    }

    /**
     * O(1)极速互补：递减矩阵直接颠倒 lt 和 gt 状态
     * 通过交换 BitSet 中的 lt 和 gt 部分来实现
     */
    public TriStateMatrix getComplement() {
        TriStateMatrix result = new TriStateMatrix(this.size);
        for (int i = 0; i < this.size; i++) {
            BitSet currentBits = this.upperTriangularBits[i];
            BitSet complementedBits = new BitSet(2 * size);

            // 复制 gt 部分到新 BitSet 的 lt 部分
            for (int j = currentBits.nextSetBit(size); j >= 0 && j < 2 * size; j = currentBits.nextSetBit(j + 1)) {
                complementedBits.set(j - size); // gt (j) -> lt (j-size)
            }
            // 复制 lt 部分到新 BitSet 的 gt 部分
            for (int j = currentBits.nextSetBit(0); j >= 0 && j < size; j = currentBits.nextSetBit(j + 1)) {
                complementedBits.set(j + size); // lt (j) -> gt (j+size)
            }
            result.upperTriangularBits[i] = complementedBits;
        }
        return result;
    }

    public void printMatrix() {
        System.out.println("Upper Triangular Tri-State Representation:");
        for (int i = 0; i < size; i++) {
            for (int j = i + 1; j < size; j++) {
                boolean isLt = upperTriangularBits[i].get(j);
                boolean isGt = upperTriangularBits[i].get(j + size);

                if (isLt && !isGt) {
                    System.out.println(i + " -> " + j + " (State LT)");
                } else if (!isLt && isGt) {
                    System.out.println(i + " <- " + j + " (State GT)");
                } else if (!isLt && !isGt) {
                    // System.out.println(i + " <-> " + j + " (State UNKNOWN/NO_RELATION)");
                } else {
                    // This case should ideally not happen if setRelation is used correctly
                    System.out.println(i + " <-> " + j + " (State CONTRADICTION)");
                }
            }
        }
    }
}