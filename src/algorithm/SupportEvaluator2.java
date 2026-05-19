package algorithm;

import core.GradualPattern2;
import core.TriStateMatrix;

import java.util.Arrays;

/**
 * 渐进模式支持度评估器（CTTM 优化版）
 *
 * 优化策略：
 *   1. 使用 andWithDegree() 融合 AND + 出度统计（省一次 upper[] 扫描）
 *   2. 使用 buildCSRFromDegree() 从已知出度构建 CSR（省一次 upper[] 扫描）
 *   3. DFS 基于 CSR 邻接表（顺序访问，cache 友好）
 *
 * 整体：AND + 出度统计 = 1 次扫描，CSR 填充 = 1 次扫描，DFS = O(V+E)
 * 对比旧版：AND 1 次 + CSR 度数统计 1 次 + CSR 填充 1 次 + DFS = 3 次扫描
 */
public class SupportEvaluator2 {

    /**
     * 从 andWithDegree() 的融合结果直接评估支持度
     * 省去 buildSuccessorCSR() 的出度统计扫描
     *
     * @param matrix AND 结果矩阵
     * @param degree 已统计好的出度数组（由 andWithDegree 产生）
     */
    public static double evaluateSupport(TriStateMatrix matrix, int[] degree) {
        int n = matrix.getSize();
        if (n <= 1) return 0.0;

        int[][] csr = matrix.buildCSRFromDegree(degree);
        int[] succIdx  = csr[0];
        int[] succList = csr[1];

        int[] memo = new int[n];
        Arrays.fill(memo, -1);

        int maxPath = 0;
        for (int i = 0; i < n; i++)
            maxPath = Math.max(maxPath, dfs(i, succIdx, succList, memo));

        return (double) maxPath / (n - 1);
    }

    /**
     * 保留兼容接口：从 GradualPattern2 评估支持度
     * 内部走 buildSuccessorCSR() 全流程
     */
    public static double evaluateSupport(GradualPattern2 pattern) {
        TriStateMatrix matrix = pattern.getTriStateMatrix();
        if (matrix == null)
            throw new IllegalStateException("邻接矩阵为空！");

        int n = matrix.getSize();
        if (n <= 1) { pattern.setSupport(0.0); return 0.0; }

        int[][] csr = matrix.buildSuccessorCSR();
        int[] succIdx  = csr[0];
        int[] succList = csr[1];

        int[] memo = new int[n];
        Arrays.fill(memo, -1);

        int maxPath = 0;
        for (int i = 0; i < n; i++)
            maxPath = Math.max(maxPath, dfs(i, succIdx, succList, memo));

        double support = (double) maxPath / (n - 1);
        pattern.setSupport(support);
        return support;
    }

    static int dfs(int u, int[] succIdx, int[] succList, int[] memo) {
        if (memo[u] != -1) return memo[u];
        int max = 0;
        for (int k = succIdx[u]; k < succIdx[u + 1]; k++)
            max = Math.max(max, 1 + dfs(succList[k], succIdx, succList, memo));
        return memo[u] = max;
    }
}
