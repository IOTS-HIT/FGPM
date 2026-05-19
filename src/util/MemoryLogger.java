package util;

/**
 * 内存监控工具类
 * 对应文献中的 Memory evaluation，用于评估算法运行期间的峰值内存开销
 */
public class MemoryLogger {
    private static final Runtime runtime = Runtime.getRuntime();
    private static long startMemory = 0;
    private static long peakMemory = 0;

    /**
     * 在算法执行前调用，清理垃圾并记录基础内存
     */
    public static void start() {
        System.gc(); // 强制垃圾回收以获取干净的基础环境
        try {
            Thread.sleep(100); // 稍微等待 GC 线程完成
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        startMemory = runtime.totalMemory() - runtime.freeMemory();
        peakMemory = startMemory;
    }

    /**
     * 在算法循环的密集处调用，不断采样更新峰值内存
     */
    public static void check() {
        long currentMemory = runtime.totalMemory() - runtime.freeMemory();
        if (currentMemory > peakMemory) {
            peakMemory = currentMemory;
        }
    }

    /**
     * 打印内存报告
     */
    public static void printReport() {
        double usedMB = (peakMemory - startMemory) / (1024.0 * 1024.0);
        System.out.println("\n============= 内存占用统计 (Peak Memory) =============");
        System.out.printf("算法执行产生的峰值内存增量 : %.3f MB\n", Math.max(0, usedMB));
        System.out.println("======================================================");
    }

    public static void reset() {
        startMemory = 0;
        peakMemory = 0;
    }
}