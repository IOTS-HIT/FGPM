package core;

import java.util.BitSet;

/**
 * 候选渐进模式对应的邻接矩阵
 * 采用 BitSet 数组实现，以极大压缩内存消耗并加速按位与（AND）运算。
 */
public class AdjacencyMatrix {

    // 矩阵的维度大小 (n * n，通常 n 为数据集中的行数)
    private final int size;

    // 存储矩阵每一行的 BitSet 数组
    // matrix[i] 表示第 i 行的数据，matrix[i].get(j) 代表 i 行 j 列的值
    private final BitSet[] matrix;

    /**
     * 构造一个全为 0 的 n * n 邻接矩阵
     *
     * @param size 矩阵的维度（数据集的对象数/行数）
     */
    public AdjacencyMatrix(int size) {
        this.size = size;
        this.matrix = new BitSet[size];
        for (int i = 0; i < size; i++) {
            // 初始化每一行的 BitSet
            this.matrix[i] = new BitSet(size);
        }
    }

    /**
     * 将第 i 行第 j 列的值设为 1
     */
    public void set(int i, int j) {
        matrix[i].set(j);
    }

    /**
     * 获取第 i 行第 j 列的值
     *
     * @return 如果为 1 返回 true，否则返回 false
     */
    public boolean get(int i, int j) {
        return matrix[i].get(j);
    }

    /**
     * 实现 IMatrix 接口：获取指定行的 BitSet 引用，表示从节点 u 出发的所有出边
     */
    public BitSet getOutNeighbors(int u) {
        return matrix[u];
    }

    /**
     * 核心操作：矩阵按位与（AND）运算。
     * 只有当两个矩阵在 i 行 j 列都为 1 时，新矩阵的 i 行 j 列才为 1。
     *
     * @param other 另一个同维度的邻接矩阵
     * @return 经过与运算后产生的新邻接矩阵
     */
    public AdjacencyMatrix and(AdjacencyMatrix other) {
        if (this.size != other.size) {
            throw new IllegalArgumentException("两个邻接矩阵的维度不一致，无法进行与运算！");
        }

        AdjacencyMatrix result = new AdjacencyMatrix(this.size);

        for (int i = 0; i < this.size; i++) {
            // 1. 先克隆当前矩阵的第 i 行
            BitSet clonedRow = (BitSet) this.matrix[i].clone();
            // 2. 利用 JDK 底层的位运算直接与 other 矩阵的第 i 行做 AND 操作（极速）
            clonedRow.and(other.matrix[i]);
            // 3. 将结果赋值给新矩阵
            result.matrix[i] = clonedRow;
        }

        return result;
    }

    /**
     * 矩阵转置（Transpose）
     * 用于从递增矩阵推导递减矩阵。
     * 如果原矩阵 i行j列 为 1 (表示 val_i < val_j)，
     * 则转置矩阵的 j行i列 设为 1 (对应 val_j > val_i，即互补的递减关系)，其余保持为 0。
     *
     * @return 转置后的新邻接矩阵
     */
    public AdjacencyMatrix transpose() {
        AdjacencyMatrix result = new AdjacencyMatrix(this.size);
        for (int i = 0; i < this.size; i++) {
            BitSet row = this.matrix[i];
            // 【极速遍历】跳过所有为 0 的位，只提取为 1 的列索引 j
            for (int j = row.nextSetBit(0); j >= 0; j = row.nextSetBit(j + 1)) {
                // 将转置矩阵的 (j, i) 位置为 1
                result.set(j, i);
            }
        }
        return result;
    }

    /**
     * 获取矩阵的大小
     */
    public int getSize() {
        return size;
    }

    /**
     * 用于调试：打印矩阵 (数据量大时请谨慎调用)
     */
    public void printMatrix() {
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                System.out.print(matrix[i].get(j) ? "1 " : "0 ");
            }
            System.out.println();
        }
    }
}