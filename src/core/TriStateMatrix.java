package core;

/**
 * 压缩三元拓扑矩阵 (CTTM) —— 高性能版
 *
 * 存储：byte[] upper，大小 n*(n-1)/2（内存严格为全矩阵一半）
 * 状态编码：0=无边, 1=前向边 i→j, 2=后向边 j→i
 *
 * AND 操作使用直接比较代替查表，JIT 可将其编译为条件传送（cmov）指令，
 * 比二维数组查表更快：避免两次间接寻址，利于 SIMD 自动向量化。
 *
 * 提供 andWithDegree() 方法，在一次遍历中同时完成 AND 和出度统计，
 * 消除独立的 CSR 构建扫描。支持度评估器可基于出度数组直接做 DFS，
 * 无需额外构建 CSR。
 */
public class TriStateMatrix {

    private final int n;
    private final byte[] upper;  // 大小 n*(n-1)/2 字节

    /** 行 i 在 upper[] 中的起始偏移，预计算避免重复运算 */
    private final int[] rowOffsets;

    public TriStateMatrix(int n) {
        this.n = n;
        this.upper = new byte[n * (n - 1) / 2];
        this.rowOffsets = new int[n];
        for (int i = 0; i < n; i++) {
            rowOffsets[i] = i * n - ((i * (i + 1)) >> 1);
        }
    }

    /** 计算 (i,j) 的线性索引，要求 i < j */
    public int idx(int i, int j) {
        return rowOffsets[i] + j - i - 1;
    }

    /** 行 i 在 upper[] 中的起始偏移 */
    public int rowStart(int i) {
        return rowOffsets[i];
    }

    public void setRelation(int i, int j, boolean isForward) {
        if (i >= j) return;
        upper[idx(i, j)] = isForward ? (byte) 1 : (byte) 2;
    }

    public byte getState(int i, int j) { return upper[idx(i, j)]; }
    public int getSize()    { return n; }
    public byte[] getUpper(){ return upper; }
    public int[] getRowOffsets() { return rowOffsets; }

    /**
     * 三元 AND（直接比较，避免二维数组查表）
     */
    public TriStateMatrix and(TriStateMatrix other) {
        TriStateMatrix result = new TriStateMatrix(n);
        byte[] a = this.upper, b = other.upper, c = result.upper;
        for (int k = 0; k < a.length; k++) {
            byte ak = a[k];
            c[k] = ak == b[k] ? ak : 0;
        }
        return result;
    }

    /**
     * AND + 出度统计融合：一次遍历同时完成 AND 运算和出度统计
     *
     * 返回 int[2][]：
     *   [0] = AND 结果矩阵（byte[] upper 数组）
     *   [1] = 各节点出度（int[] degree 数组）
     *
     * 比分别执行 and() + buildSuccessorCSR() 的第一次扫描省一次遍历。
     */
    public Object[] andWithDegree(TriStateMatrix other) {
        byte[] a = this.upper, b = other.upper;
        int len = a.length;
        byte[] c = new byte[len];
        int[] degree = new int[n];

        for (int i = 0, k = 0; i < n; i++) {
            int rs = rowOffsets[i];
            int rowLen = n - i - 1; // 行 i 有 n-i-1 个元素
            for (int d = 0; d < rowLen; d++, k++) {
                byte ak = a[k];
                byte val = ak == b[k] ? ak : 0;
                c[k] = val;
                if (val == 1) degree[i]++;       // 前向边 i→(i+d+1)
                else if (val == 2) degree[i + d + 1]++; // 后向边 (i+d+1)→i
            }
        }

        // 构建结果矩阵（共享 rowOffsets 无需重算）
        TriStateMatrix result = new TriStateMatrix(n);
        System.arraycopy(c, 0, result.upper, 0, len);

        return new Object[]{result, degree};
    }

    /**
     * O(n*(n-1)/2) 互补：状态 1↔2 交换
     */
    public TriStateMatrix getComplement() {
        TriStateMatrix result = new TriStateMatrix(n);
        byte[] src = this.upper, dst = result.upper;
        for (int k = 0; k < src.length; k++) {
            byte s = src[k];
            dst[k] = s == 0 ? 0 : (byte)(s ^ 3);
        }
        return result;
    }

    /**
     * 从 upper[] 构建 CSR 邻接表（供 DFS 使用）
     * 仍保留供不支持融合路径的场景使用。
     */
    public int[][] buildSuccessorCSR() {
        byte[] up = this.upper;
        int[] degree = new int[n];

        for (int i = 0; i < n; i++) {
            int rs = rowOffsets[i];
            for (int j = i + 1; j < n; j++) {
                byte s = up[rs + j - i - 1];
                if      (s == 1) degree[i]++;
                else if (s == 2) degree[j]++;
            }
        }

        int[] succIdx = new int[n + 1];
        for (int i = 0; i < n; i++) succIdx[i + 1] = succIdx[i] + degree[i];

        int totalEdges = succIdx[n];
        int[] succList = new int[totalEdges];
        int[] cursor = succIdx.clone();

        for (int i = 0; i < n; i++) {
            int rs = rowOffsets[i];
            for (int j = i + 1; j < n; j++) {
                byte s = up[rs + j - i - 1];
                if      (s == 1) succList[cursor[i]++] = j;
                else if (s == 2) succList[cursor[j]++] = i;
            }
        }

        return new int[][]{succIdx, succList};
    }

    /**
     * 从已有的 degree[] 和 upper[] 构建 CSR（省去度数统计扫描）
     *
     * @param degree 已统计好的出度数组
     * @return CSR 格式 [succIdx, succList]
     */
    public int[][] buildCSRFromDegree(int[] degree) {
        int[] succIdx = new int[n + 1];
        for (int i = 0; i < n; i++) succIdx[i + 1] = succIdx[i] + degree[i];

        int totalEdges = succIdx[n];
        int[] succList = new int[totalEdges];
        int[] cursor = succIdx.clone();

        for (int i = 0; i < n; i++) {
            int rs = rowOffsets[i];
            for (int j = i + 1; j < n; j++) {
                byte s = upper[rs + j - i - 1];
                if      (s == 1) succList[cursor[i]++] = j;
                else if (s == 2) succList[cursor[j]++] = i;
            }
        }

        return new int[][]{succIdx, succList};
    }
}