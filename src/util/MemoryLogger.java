package util;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;

/**
 * 内存监控工具类
 * 对应文献中的 Memory evaluation，用于评估算法运行期间的峰值内存开销
 *
 * 使用 JVM MemoryPoolMXBean 的 getPeakUsage()：
 *   JVM 在每次 GC 或分配时自动精确追踪每个内存池的峰值已用量，
 *   不受 GC 时机随机性影响，结果在同参数下稳定可复现。
 */
public class MemoryLogger {
    private static long baselineHeapPeak = 0;

    /**
     * 在算法执行前调用：
     * 1. 先触发一次 GC，让之前的垃圾尽量回收
     * 2. 重置所有堆内存池的峰值计数器
     * 3. 记录当前各堆池的已用量之和作为基准
     */
    public static void start() {
        System.gc();
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // 重置峰值计数器并记录基准
        long baseline = 0;
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            if (pool.getType() == MemoryType.HEAP) {
                pool.resetPeakUsage();          // 将峰值重置为当前值
                baseline += pool.getUsage().getUsed();
            }
        }
        baselineHeapPeak = baseline;
    }

    /**
     * 空操作（保持接口兼容）。
     * JVM 自动追踪峰值，无需手动采样。
     */
    public static void check() {
        // no-op: JVM tracks peak automatically
    }

    /**
     * 打印内存报告：读取各堆内存池的峰值并求和，减去基准得到算法增量。
     */
    public static void printReport() {
        long peakTotal = 0;
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            if (pool.getType() == MemoryType.HEAP) {
                peakTotal += pool.getPeakUsage().getUsed();
            }
        }
        double usedMB = (peakTotal - baselineHeapPeak) / (1024.0 * 1024.0);
        System.out.println("\n============= 内存占用统计 (Peak Memory) =============");
        System.out.printf("算法执行产生的峰值内存增量 : %.3f MB%n", Math.max(0, usedMB));
        System.out.println("======================================================");
    }

    public static void reset() {
        baselineHeapPeak = 0;
    }
}
