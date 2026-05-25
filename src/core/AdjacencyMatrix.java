package core;

/**
 * 候选渐进模式的邻接矩阵
 *
 * 实现：short[] 扁平数组，维度 n×n
 */
public class AdjacencyMatrix {

    private final int n;
    private final short[] flat;

    public AdjacencyMatrix(int n) {
        this.n = n;
        this.flat = new short[n * n];
    }

    /** 设置边 i→j */
    public void set(int i, int j) {
        flat[i * n + j] = 1;
    }

    /** 查询是否存在边 i→j */
    public boolean get(int i, int j) {
        return flat[i * n + j] == 1;
    }

    /** 矩阵维度 */
    public int getSize() { return n; }

    /** 直接暴露内部数组引用，供评估器高效访问 */
    public short[] getFlat() { return flat; }

    /**
     * 矩阵按位与 (AND)
     * 处理量：n² 个 short
     */
    public AdjacencyMatrix and(AdjacencyMatrix other) {
        if (this.n != other.n)
            throw new IllegalArgumentException("矩阵维度不一致！");
        AdjacencyMatrix result = new AdjacencyMatrix(n);
        short[] a = this.flat, b = other.flat, c = result.flat;
        for (int k = 0; k < a.length; k++) {
            c[k] = (short) (a[k] & b[k]);
        }
        return result;
    }

    /**
     * 矩阵转置：从递增矩阵推导递减矩阵
     * flat[i*n+j]=1 → result[j*n+i]=1
     */
    public AdjacencyMatrix transpose() {
        AdjacencyMatrix result = new AdjacencyMatrix(n);
        for (int i = 0; i < n; i++) {
            int base = i * n;
            for (int j = 0; j < n; j++) {
                if (flat[base + j] == 1)
                    result.flat[j * n + i] = 1;
            }
        }
        return result;
    }
}
