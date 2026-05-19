import algorithm.*;
import core.Dataset;
import core.GradualPattern;
import core.GradualPattern2;
import io.DataLoader;
import util.MemoryLogger;
import util.TimeLogger;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.List;

/**
 * 主入口
 *
 * 支持的算法（取消注释所需行即可切换）：
 *   SGriteMiner  —— Baseline，无优化
 *   FGPMiner_1   —— FGPM_lcse：仅 LCSE 优化
 *   FGPMiner_2   —— FGPM_cttm：仅 CTTM 优化（返回 GradualPattern2）
 *   FGPMiner_3   —— FGPM_prun：仅剪枝优化
 *   FGPMiner     —— 完整版：LCSE + CTTM + 剪枝（返回 GradualPattern2）
 */
public class Main {

    // ==================== 算法选择枚举 ====================
    enum AlgoChoice { SGRITE, FGPMINER_1, FGPMINER_2, FGPMINER_3, FGPMINER }

    public static void main(String[] args) {
        // ==================== 1. 参数配置 ====================
        String rawFilePath      = "dataset/rawData/air_quality1k.csv";
        String standardFilePath = "dataset/standardData/air_quality1k_clean.csv";
        double minSupp          = 0.009;

        // ★ 切换算法：修改此处即可
        AlgoChoice algo = AlgoChoice.FGPMINER;

        // ==================== 2. 输出文件路径 ====================
        File rawFile = new File(rawFilePath);
        String dsName = rawFile.getName().replaceAll("\\.csv$", "");
        String outputDir = "output/";
        new File(outputDir).mkdirs();
        String logFile = String.format("%s%s_%s_supp%s.txt",
                outputDir, algo.name(), dsName, minSupp);

        PrintStream originalOut = System.out;
        try (PrintStream fileOut = new PrintStream(new FileOutputStream(logFile))) {
            System.setOut(fileOut);

            // ==================== 3. 准备示例数据 ====================
            prepareSampleData(rawFilePath);

            // ==================== 4. 数据加载 ====================
            System.out.println("================ 1. 数据清洗阶段 ================");
            Dataset dataset = DataLoader.loadAndCleanData(rawFilePath, standardFilePath);

            // ==================== 5. 执行算法 ====================
            System.out.println("\n================ 2. 模式挖掘阶段 ================");
            System.out.println("算法: " + algo.name());
            System.out.println("最小支持度: " + minSupp);

            TimeLogger.reset();
            MemoryLogger.reset();
            MemoryLogger.start();
            TimeLogger.start("Total_Algorithm_Time");

            int patternCount = 0;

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
                case FGPMINER_3: {
                    FGPMiner_3 miner = new FGPMiner_3();
                    List<GradualPattern> patterns = miner.mine(dataset, minSupp);
                    TimeLogger.stop("Total_Algorithm_Time");
                    printStats(patterns, patternCount = patterns.size());
                    break;
                }
                case FGPMINER: {
                    FGPMiner miner = new FGPMiner();
                    List<GradualPattern2> patterns = miner.mine(dataset, minSupp);
                    TimeLogger.stop("Total_Algorithm_Time");
                    printStats2(patterns, patternCount = patterns.size());
                    break;
                }
            }

        } catch (Exception e) {
            System.setOut(originalOut);
            System.err.println("执行出错: " + e.getMessage());
            e.printStackTrace();
        } finally {
            System.setOut(originalOut);
            System.out.println("完成！日志已保存至: " + logFile);
        }
    }

    // ==================== 辅助方法 ====================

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