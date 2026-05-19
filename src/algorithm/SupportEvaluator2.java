package algorithm;

import core.GradualPattern2;
import core.TriStateMatrix;

import java.util.Arrays;

/**
 * 渐进模式支持度评估器（CTTM 修正版）
 *
 * 【性能问题根因与修复】
 *
 * 旧版 DFS 的缓存缺失问题：
 *   找节点 u 的出边时，v < u 的部分需访问 upper[idx(v,u)] for v=0..u-1
 *   这些位置散落在 upper[] 的不同行起点，导致 L1/L2 缓存频繁缺失。
 *
 * 修复方案：分离存储与查询
 *   (1) upper[] 保留用于 AND 操作（顺序访问，cache 友好，严格一半元素）
 *   (2) AND 完成后，对 upper[] 做一次顺序扫描，建立 CSR 邻接表
 *   (3) DFS 基于 CSR 邻接表（顺序访问，无缓存缺失）
 *
 * 整体复杂度：
 *   建表：O(n*(n-1)/2)，顺序读 upper[]（cache 友好）
 *   DFS：O(V + E)，顺序读邻接表（cache 友好）
 *   总计 O(n²/2 + edges)，比旧版 O(n²) + 缓存缺失惩罚 更快
 */
public class SupportEvaluator2 {

    public static double evaluateSupport(GradualPattern2 pattern) {
        TriStateMatrix matrix = pattern.getTriStateMatrix();
        if (matrix == null)
            throw new IllegalStateException("邻接矩阵为空！");

        int n = matrix.getSize();
        if (n <= 1) { pattern.setSupport(0.0); return 0.0; }

        // ===== 第一步：顺序扫描 upper[]，建立 CSR 邻接表 =====
        // 此步骤只访问 n*(n-1)/2 个字节，且完全顺序（cache 友好）
        int[][] csr = matrix.buildSuccessorCSR();
        int[] succIdx  = csr[0];   // succIdx[i]..succIdx[i+1]-1 = 节点 i 的出边范围
        int[] succList = csr[1];   // 出边目标节点列表

        // ===== 第二步：在 CSR 邻接表上做记忆化 DFS =====
        // DFS 访问 succList 的连续片段，顺序读取，无缓存缺失
        int[] memo = new int[n];
        Arrays.fill(memo, -1);

        int maxPath = 0;
        for (int i = 0; i < n; i++)
            maxPath = Math.max(maxPath, dfs(i, succIdx, succList, memo));

        double support = (double) maxPath / (n - 1);
        pattern.setSupport(support);
        return support;
    }

    /**
     * 记忆化 DFS（CSR 邻接表版）
     * 访问 succList[succIdx[u]..succIdx[u+1]-1]：连续内存，cache 友好
     */
    static int dfs(int u, int[] succIdx, int[] succList, int[] memo) {
        if (memo[u] != -1) return memo[u];
        int max = 0;
        for (int k = succIdx[u]; k < succIdx[u + 1]; k++)
            max = Math.max(max, 1 + dfs(succList[k], succIdx, succList, memo));
        return memo[u] = max;
    }
}