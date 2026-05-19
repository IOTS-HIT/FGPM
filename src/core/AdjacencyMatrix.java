package core;

/**
 * 候选渐进模式的邻接矩阵（公平比较基准版本）
 *
 * 实现：byte[] 扁平数组，维度 n×n，每格 1 字节（取值 0 或 1）
 * 内存：n² 字节
 * AND：处理 n² 个字节
 *
 * 与 TriStateMatrix 公平对比：同一元素粒度（字节），CTTM 仅存上三角 n*(n-1)/2 字节，
 * 严格等于本矩阵的一半。
 */
public class AdjacencyMatrix {

    private final int n;
    /**
     * flat[i*n + j] = 1 表示有向边 i→j；0 表示无边
     */
    private final byte[] flat;

    public AdjacencyMatrix(int n) {
        this.n = n;
        this.flat = new byte[n * n];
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

    /** 直接暴露内部数组引用，供评估器高效访问，避免逐行拷贝 */
    public byte[] getFlat() { return flat; }

    /**
     * 矩阵按位与 (AND)
     * 处理量：n² 个字节（与 TriStateMatrix.and() 的 n*(n-1)/2 字节形成 2× 对比）
     */
    public AdjacencyMatrix and(AdjacencyMatrix other) {
        if (this.n != other.n)
            throw new IllegalArgumentException("矩阵维度不一致！");
        AdjacencyMatrix result = new AdjacencyMatrix(n);
        byte[] a = this.flat, b = other.flat, c = result.flat;
        for (int k = 0; k < a.length; k++) {
            c[k] = (byte) (a[k] & b[k]);   // byte 级 AND，等价于 BitSet 按位 AND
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

    /** 调试用：打印矩阵 */
    public void printMatrix() {
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++)
                System.out.print(flat[i * n + j] + " ");
            System.out.println();
        }
    }
}