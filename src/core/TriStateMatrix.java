package core;

/**
 * 压缩三元拓扑矩阵 (CTTM) —— 修正版
 *
 * 存储：byte[] upper，大小 n*(n-1)/2（内存严格为全矩阵一半）
 * 状态编码：0=无边, 1=前向边 i→j, 2=后向边 j→i
 *
 * 【修正要点】AND 操作改用查表法，消除分支，恢复向量化能力：
 *   原始：(a != 0 && a == b) ? a : 0   ← 含条件分支，JIT 无法 SIMD
 *   修正：AND_TABLE[a][b]               ← 3×3 查表，无分支，JIT 可展开
 */
public class TriStateMatrix {

    private final int n;
    private final byte[] upper;  // 大小 n*(n-1)/2 字节

    /**
     * 三元 AND 真值表（3×3，行=prefix状态，列=append状态）
     * 规则：双方状态相同且非0 → 保留；否则 → 0
     */
    private static final byte[][] AND_TABLE = {
            // append:  0  1  2
            /* prefix 0 */ { 0, 0, 0 },
            /* prefix 1 */ { 0, 1, 0 },
            /* prefix 2 */ { 0, 0, 2 }
    };

    public TriStateMatrix(int n) {
        this.n = n;
        this.upper = new byte[n * (n - 1) / 2];
    }

    /** 计算 (i,j) 的线性索引，要求 i < j */
    public int idx(int i, int j) {
        return i * n - ((i * (i + 1)) >> 1) + j - i - 1;
    }

    /** 行 i 在 upper[] 中的起始偏移 */
    public int rowStart(int i) {
        return i * n - ((i * (i + 1)) >> 1);
    }

    public void setRelation(int i, int j, boolean isForward) {
        if (i >= j) return;
        upper[idx(i, j)] = isForward ? (byte) 1 : (byte) 2;
    }

    public byte getState(int i, int j) { return upper[idx(i, j)]; }
    public int getSize()    { return n; }
    public byte[] getUpper(){ return upper; }

    /**
     * 三元 AND（查表法，无分支）
     * 处理 n*(n-1)/2 个字节 → 严格为全矩阵 AND 的一半
     */
    public TriStateMatrix and(TriStateMatrix other) {
        TriStateMatrix result = new TriStateMatrix(n);
        byte[] a = this.upper, b = other.upper, c = result.upper;
        byte[][] tbl = AND_TABLE;
        for (int k = 0; k < a.length; k++) {
            c[k] = tbl[a[k]][b[k]];
        }
        return result;
    }

    /**
     * O(n*(n-1)/2) 互补：状态 1↔2 交换
     */
    public TriStateMatrix getComplement() {
        TriStateMatrix result = new TriStateMatrix(n);
        byte[] src = this.upper, dst = result.upper;
        // 用查表代替 if-else：[0→0, 1→2, 2→1]
        byte[] flipTable = {0, 2, 1};
        for (int k = 0; k < src.length; k++) {
            dst[k] = flipTable[src[k]];
        }
        return result;
    }

    /**
     * 从 upper[] 构建"出边邻接数组" —— 供 DFS 使用
     *
     * 对 upper[] 做唯一一次顺序扫描（cache 友好），同时推导出每个节点的所有出边。
     * 结果以 CSR (Compressed Sparse Row) 格式存储，DFS 时顺序读取，无缓存缺失。
     *
     * CSR 格式：
     *   succIdx[i] .. succIdx[i+1]-1  对应节点 i 的所有出边目标节点
     *
     * @return int[2][]：[0]=succIdx（长度 n+1），[1]=succList（长度 = 总边数）
     */
    public int[][] buildSuccessorCSR() {
        byte[] up = this.upper;
        int[] degree = new int[n];

        // 第一次扫描：统计每个节点的出度
        for (int i = 0; i < n; i++) {
            int rs = rowStart(i);
            for (int j = i + 1; j < n; j++) {
                byte s = up[rs + j - i - 1];
                if      (s == 1) degree[i]++;   // 前向边 i→j
                else if (s == 2) degree[j]++;   // 后向边 j→i
            }
        }

        // 前缀和 → 每个节点在 succList 中的起始位置
        int[] succIdx = new int[n + 1];
        for (int i = 0; i < n; i++) succIdx[i + 1] = succIdx[i] + degree[i];

        // 第二次扫描：填充出边列表
        int totalEdges = succIdx[n];
        int[] succList = new int[totalEdges];
        int[] cursor = succIdx.clone();   // 写入游标

        for (int i = 0; i < n; i++) {
            int rs = rowStart(i);
            for (int j = i + 1; j < n; j++) {
                byte s = up[rs + j - i - 1];
                if      (s == 1) succList[cursor[i]++] = j;   // i→j
                else if (s == 2) succList[cursor[j]++] = i;   // j→i
            }
        }

        return new int[][]{succIdx, succList};
    }
}