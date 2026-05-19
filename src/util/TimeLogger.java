package util;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 时间监控工具类
 * 采用纳秒(nanoTime)进行高精度计时，支持多任务分段统计
 */
public class TimeLogger {
    private static final Map<String, Long> startTimes = new LinkedHashMap<>();
    private static final Map<String, Long> totalTimes = new LinkedHashMap<>();

    /**
     * 开始对某个任务计时
     * @param taskName 任务名称 (如 "Total_Mining_Time", "Matrix_AND")
     */
    public static void start(String taskName) {
        startTimes.put(taskName, System.nanoTime());
    }

    /**
     * 停止计时并累加到总耗时中
     */
    public static void stop(String taskName) {
        if (startTimes.containsKey(taskName)) {
            long elapsed = System.nanoTime() - startTimes.get(taskName);
            totalTimes.put(taskName, totalTimes.getOrDefault(taskName, 0L) + elapsed);
            startTimes.remove(taskName);
        }
    }

    /**
     * 打印所有被监控任务的耗时统计
     */
    public static void printReport() {
        System.out.println("\n============= CPU 执行时间统计 =============");
        if (totalTimes.isEmpty()) {
            System.out.println("暂无计时数据。");
        } else {
            for (Map.Entry<String, Long> entry : totalTimes.entrySet()) {
                double ms = entry.getValue() / 1_000_000.0;
                System.out.printf("%-25s : %10.3f ms\n", entry.getKey(), ms);
            }
        }
        System.out.println("==========================================");
    }

    public static void reset() {
        startTimes.clear();
        totalTimes.clear();
    }
}
