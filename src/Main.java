import algorithm.*;
import core.Dataset;
import core.GradualPattern;
import core.GradualPattern2;
import core.GradualPattern3;
import io.DataLoader;
import util.MemoryLogger;
import util.TimeLogger;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.List;

/**
 * 主入口 —— 批量运行版
 *
 * 支持的算法：
 *   SGriteMiner  —— Baseline，无优化
 *   FGPMiner_1   —— FGPM_lcse：仅 LCSE 优化
 *   FGPMiner_2   —— FGPM_cttm：仅 稀疏邻接表优化 优化（返回 GradualPattern2）
 *   FGPMiner     —— 完整版：LCSE + CTTM + 剪枝（返回 GradualPattern3）
 *
 * 本版本会遍历所有算法和多个支持度阈值，依次执行并记录结果。
 */
public class Main {

    // ==================== 算法选择枚举 ====================
    enum AlgoChoice { SGRITE, FGPMINER_1, FGPMINER_2, FGPMiner}

    public static void main(String[] args) {
        // ==================== 1. 参数配置 ====================
        String rawFilePath      = "dataset/rawData/air_quality1k.csv";
        String standardFilePath = "dataset/standardData/air_quality1k_clean.csv";

        // ★ 在此数组中设置需要测试的支持度阈值
        double[] minSupps = {0.006, 0.005, 0.004};

        // ==================== 2. 准备数据（仅需一次） ====================
        try {
            prepareSampleData(rawFilePath);
            Dataset dataset = DataLoader.loadAndCleanData(rawFilePath, standardFilePath);

            String dsName = new File(rawFilePath).getName().replaceAll("\\.csv$", "");
            String outputDir = "output/";
            new File(outputDir).mkdirs();

            PrintStream originalOut = System.out;   // 保存原始控制台输出

            // ==================== 3. 遍历所有支持度与算法 ====================
            for (double minSupp : minSupps) {
                for (AlgoChoice algo : AlgoChoice.values()) {
                    // 构造日志文件名，包含算法、数据集名和支持度
                    String logFile = String.format("%s%s_%s_supp%s.txt",
                            outputDir, algo.name(), dsName, minSupp);

                    PrintStream fileOut = null;
                    try {
                        fileOut = new PrintStream(new FileOutputStream(logFile));
                        System.setOut(fileOut);     // 重定向到文件

                        // 每次运行前重置计时与内存统计
                        TimeLogger.reset();
                        MemoryLogger.reset();
                        MemoryLogger.start();
                        TimeLogger.start("Total_Algorithm_Time");

                        System.out.println("================ 1. 数据清洗阶段 ================");
                        System.out.println("（已提前完成，直接使用缓存数据）");

                        System.out.println("\n================ 2. 模式挖掘阶段 ================");
                        System.out.println("算法: " + algo.name());
                        System.out.println("最小支持度: " + minSupp);

                        int patternCount = 0;

                        // 根据算法类型执行挖掘
                        switch (algo) {
                            case SGRITE: {
                                SGriteMiner miner = new SGriteMiner();
                                List<GradualPattern> patterns = miner.mine(dataset, minSupp);
                                TimeLogger.stop("Total_Algorithm_Time");
                                printStats(patterns, patternCount = patterns.size());
                                break;
                            }
                            case FGPMINER_1: {
                                FGPMiner_1 miner = new FGPMiner_1();
                                List<GradualPattern> patterns = miner.mine(dataset, minSupp);
                                TimeLogger.stop("Total_Algorithm_Time");
                                printStats(patterns, patternCount = patterns.size());
                                break;
                            }
                            case FGPMINER_2: {
                                FGPMiner_2 miner = new FGPMiner_2();
                                List<GradualPattern2> patterns = miner.mine(dataset, minSupp);
                                TimeLogger.stop("Total_Algorithm_Time");
                                printStats2(patterns, patternCount = patterns.size());
                                break;
                            }
                            case FGPMiner: {
                                FGPMiner miner = new FGPMiner();
                                List<GradualPattern3> patterns = miner.mine(dataset, minSupp);
                                TimeLogger.stop("Total_Algorithm_Time");
                                printStats3(patterns, patternCount = patterns.size());
                                break;
                            }
                        }

                    } catch (Exception e) {
                        // 出错时先将错误信息输出到 originalOut，避免被重定向掩盖
                        System.setOut(originalOut);
                        System.err.println("运行出错 [" + algo.name() + ", supp=" + minSupp + "]: " + e.getMessage());
                        e.printStackTrace();
                    } finally {
                        // 刷新并关闭文件输出流，恢复原始输出
                        if (fileOut != null) {
                            System.out.flush();
                            fileOut.close();
                        }
                        System.setOut(originalOut);
                    }
                }
            }
            System.out.println("全部运行结束！结果保存在 " + outputDir + " 目录下。");
        } catch (Exception e) {
            System.err.println("全局错误: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ==================== 辅助方法（保持不变） ====================

    private static void printStats(List<GradualPattern> patterns, int count) {
        TimeLogger.printReport();
        MemoryLogger.printReport();
        System.out.println("\n================ 3. 频繁渐进模式结果 (" + count + " 个) ================");
        for (GradualPattern p : patterns)
            System.out.printf("模式: %-35s | 支持度: %.4f%n", p.toString(), p.getSupport());
        System.out.println("======================================================================");
    }

    private static void printStats2(List<GradualPattern2> patterns, int count) {
        TimeLogger.printReport();
        MemoryLogger.printReport();
        System.out.println("\n================ 3. 频繁渐进模式结果 (" + count + " 个) ================");
        for (GradualPattern2 p : patterns)
            System.out.printf("模式: %-35s | 支持度: %.4f%n", p.toString(), p.getSupport());
        System.out.println("======================================================================");
    }

    private static void printStats3(List<GradualPattern3> patterns, int count) {
        TimeLogger.printReport();
        MemoryLogger.printReport();
        System.out.println("\n================ 3. 频繁渐进模式结果 (" + count + " 个) ================");
        for (GradualPattern3 p : patterns)
            System.out.printf("模式: %-35s | 支持度: %.4f%n", p.toString(), p.getSupport());
        System.out.println("======================================================================");
    }

    /** 若数据文件不存在则自动生成示例 CSV */
    private static void prepareSampleData(String rawFilePath) throws java.io.IOException {
        File file = new File(rawFilePath);
        if (file.exists()) return;
        if (file.getParentFile() != null) file.getParentFile().mkdirs();
        try (java.io.FileWriter w = new java.io.FileWriter(file)) {
            w.write("Name,Age,Salary,Vehicle\n");
            w.write("o1,20,1200,1\n");
            w.write("o2,28,1850,1\n");
            w.write("o3,24,1200,0\n");
            w.write("o4,35,2200,1\n");
            w.write("o5,30,2000,1\n");
            w.write("o6,40,3400,1\n");
            w.write("o_dirty,45,-200,1\n");
            w.write("o7,52,3400,2\n");
            w.write("o8,41,5000,2\n");
        }
    }
}