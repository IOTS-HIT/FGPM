package core;

/**
 * 压缩三元拓扑矩阵 (CTTM - Condensed Ternary Topological Matrix) —— 优化点 2
 *
 * 核心设计：
 *   仅存储上三角区域 (i < j)，使用单一 byte[] 扁平数组。
 *   状态编码（每格 1 字节，与 AdjacencyMatrix 的每格 1 字节完全对等）：
 *     0  = 无边 (incomparable / equal)
 *     1  = 前向边 i→j  (val_i < val_j，递增方向)
 *     2  = 后向边 j→i  (val_i > val_j，逆向)
 *
 * 内存对比（公平基准：同一字节粒度）：
 *   AdjacencyMatrix : n² 字节
 *   TriStateMatrix  : n*(n-1)/2 字节  ← 严格等于前者的一半
 *
 * AND 操作对比：
 *   AdjacencyMatrix.and() : 处理 n² 个字节
 *   TriStateMatrix.and()  : 处理 n*(n-1)/2 个字节  ← 严格等于前者的一半
 *
 * 索引公式（i < j）：
 *   idx(i, j) = i*n - i*(i+1)/2 + j - i - 1
 *
 * 验证（n=4，共 6 格）：
 *   (0,1)→0  (0,2)→1  (0,3)→2
 *   (1,2)→3  (1,3)→4
 *   (2,3)→5
 */
public class TriStateMatrix {

    private final int n;
    /**
     * 上三角扁平数组，大小 n*(n-1)/2 字节
     * upper[idx(i,j)] ∈ {0, 1, 2}
     */
    private final byte[] upper;

    public TriStateMatrix(int n) {
        this.n = n;
        this.upper = new byte[n * (n - 1) / 2];
    }

    /**
     * 计算上三角线性索引，要求 i < j
     * idx(i,j) = i*n - i*(i+1)/2 + j - i - 1
     */
    public int idx(int i, int j) {
        return i * n - ((i * (i + 1)) >> 1) + j - i - 1;
    }

    /**
     * 计算节点 i 所在行的起始偏移（供评估器批量访问）
     * rowStart(i) = i*n - i*(i+1)/2
     */
    public int rowStart(int i) {
        return i * n - ((i * (i + 1)) >> 1);
    }

    /**
     * 设置 (i, j) 处的拓扑关系（要求 i < j）
     *   isForward=true  → state=1，前向边 i→j (val_i < val_j)
     *   isForward=false → state=2，后向边 j→i (val_i > val_j)
     *   相等时不调用此方法，保持 state=0
     */
    public void setRelation(int i, int j, boolean isForward) {
        if (i >= j) return;
        upper[idx(i, j)] = isForward ? (byte) 1 : (byte) 2;
    }

    /** 读取 (i, j) 处的状态（要求 i < j） */
    public byte getState(int i, int j) {
        return upper[idx(i, j)];
    }

    public int getSize()    { return n; }
    public byte[] getUpper(){ return upper; }

    /**
     * 三元 AND 运算（CTTM 核心操作）
     *
     * 规则（与论文 Table 1 对应）：
     *   state_a == state_b && state_a != 0  →  保留 state_a（双方一致）
     *   否则                                →  0（矛盾或含无边项）
     *
     * 处理量：n*(n-1)/2 个字节，严格为 AdjacencyMatrix AND 的一半。
     */
    public TriStateMatrix and(TriStateMatrix other) {
        if (this.n != other.n)
            throw new IllegalArgumentException("矩阵维度不一致！");
        TriStateMatrix result = new TriStateMatrix(n);
        byte[] a = this.upper, b = other.upper, c = result.upper;
        for (int k = 0; k < a.length; k++) {
            c[k] = (a[k] != 0 && a[k] == b[k]) ? a[k] : 0;
        }
        return result;
    }

    /**
     * O(n*(n-1)/2) 互补操作：递增矩阵 ↔ 递减矩阵
     * 只需将 1↔2 互换，无需转置，比 AdjacencyMatrix.transpose() 更快
     */
    public TriStateMatrix getComplement() {
        TriStateMatrix result = new TriStateMatrix(n);
        byte[] src = this.upper, dst = result.upper;
        for (int k = 0; k < src.length; k++) {
            if      (src[k] == 1) dst[k] = 2;
            else if (src[k] == 2) dst[k] = 1;
            // else: 0 → 0（无边保持不变）
        }
        return result;
    }

    /** 调试用：打印上三角拓扑关系 */
    public void printMatrix() {
        System.out.println("CTTM Upper Triangle (n=" + n + ", size=" + upper.length + " bytes):");
        for (int i = 0; i < n; i++) {
            int rs = rowStart(i);
            for (int j = i + 1; j < n; j++) {
                byte s = upper[rs + j - i - 1];
                if      (s == 1) System.out.println("  " + i + " → " + j + "  (forward)");
                else if (s == 2) System.out.println("  " + j + " → " + i + "  (backward)");
            }
        }
    }
}