import algorithm.*;
import core.Dataset;
import core.GradualPattern;
import core.GradualPattern2;
import core.GradualPattern3;
import io.DataLoader;
import util.CandidateCounter;
import util.MemoryLogger;
import util.TimeLogger;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 单次实验执行器 —— 通过命令行参数指定 (数据集, 支持度, 算法)
 * 用法: java Main <数据集名> <支持度> <算法名>
 */
public class Main {

    enum AlgoChoice { FGPMINER_1, FGPMiner, FGPMINER_2, SGRITE }

    private static final Map<String, String> DATASET_PATHS = new LinkedHashMap<>();
    static {
        DATASET_PATHS.put("air_quality1k",      "dataset/rawData/air_quality1k.csv");
        DATASET_PATHS.put("breast_cancer",      "dataset/rawData/breast_cancer_wisconsin_diagnostic/wdbc.data");
        DATASET_PATHS.put("eeg_eye_state",      "dataset/rawData/eeg_eye_state.csv");
        DATASET_PATHS.put("page_blocks",        "dataset/rawData/page_blocks_classification/page-blocks.data.Z");
        DATASET_PATHS.put("parkinsons_telemonitoring", "dataset/rawData/parkinsons_telemonitoring/parkinsons_updrs.data");
        DATASET_PATHS.put("wall_following_robot_navigation",  "dataset/rawData/wall_following_robot_navigation/sensor_readings_24.data");
        DATASET_PATHS.put("synthetic_n500_m20",       "dataset/rawData/synthetic_n500_m20.csv");
        DATASET_PATHS.put("synthetic_n1k_m20",       "dataset/rawData/synthetic_n1k_m20.csv");
        DATASET_PATHS.put("synthetic_n2k_m20",       "dataset/rawData/synthetic_n2k_m20.csv");
        DATASET_PATHS.put("synthetic_n4k_m20",       "dataset/rawData/synthetic_n4k_m20.csv");
        DATASET_PATHS.put("synthetic_n8k_m20",       "dataset/rawData/synthetic_n8k_m20.csv");
        DATASET_PATHS.put("synthetic_n16k_m20",       "dataset/rawData/synthetic_n16k_m20.csv");
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            System.out.println("用法: java Main <数据集名> <支持度> <算法名>");
            System.out.println("算法名可选: SGRITE, FGPMINER_1, FGPMINER_2, FGPMiner");
            System.exit(1);
        }

        String datasetName = args[0];
        double minSupp = Double.parseDouble(args[1]);
        AlgoChoice algo = AlgoChoice.valueOf(args[2]);

        // 1. 加载数据
        String rawPath = DATASET_PATHS.get(datasetName);
        if (rawPath == null) {
            System.err.println("未知数据集: " + datasetName);
            System.exit(1);
        }
        String standardPath = "dataset/standardData/" + datasetName + "_clean.csv";
        Dataset dataset = DataLoader.loadAndCleanData(rawPath, standardPath);

        // 2. 输出重定向到文件
        String outputDir = "output/";
        new File(outputDir).mkdirs();
        String logFile = String.format("%s%s_%s_supp%s.txt",
                outputDir, algo.name(), datasetName, minSupp);
        PrintStream fileOut = new PrintStream(new FileOutputStream(logFile));
        System.setOut(fileOut);

        // 3. 初始化测量工具
        TimeLogger.reset();
        MemoryLogger.reset();
        CandidateCounter.reset();
        MemoryLogger.start();
        TimeLogger.start("Total_Algorithm_Time");

        // 4. 打印基本信息
        System.out.println("================ 1. 数据清洗阶段 ================");
        System.out.println("数据集: " + datasetName);
        System.out.println("清洗后维度: " + dataset.getNumRows() + " x " + dataset.getNumCols());
        System.out.println("\n================ 2. 模式挖掘阶段 ================");
        System.out.println("算法: " + algo.name());
        System.out.println("最小支持度: " + minSupp);

        // 5. 执行算法
        int patternCount = 0;
        switch (algo) {
            case SGRITE: {
                SGriteMiner miner = new SGriteMiner();
                List<GradualPattern> patterns = miner.mine(dataset, minSupp);
                TimeLogger.stop("Total_Algorithm_Time");
                printStats(patterns);
                patternCount = patterns.size();
                break;
            }
            case FGPMINER_1: {
                FGPMiner_1 miner = new FGPMiner_1();
                List<GradualPattern> patterns = miner.mine(dataset, minSupp);
                TimeLogger.stop("Total_Algorithm_Time");
                printStats(patterns);
                patternCount = patterns.size();
                break;
            }
            case FGPMINER_2: {
                FGPMiner_2 miner = new FGPMiner_2();
                List<GradualPattern2> patterns = miner.mine(dataset, minSupp);
                TimeLogger.stop("Total_Algorithm_Time");
                printStats2(patterns);
                patternCount = patterns.size();
                break;
            }
            case FGPMiner: {
                FGPMiner miner = new FGPMiner();
                List<GradualPattern3> patterns = miner.mine(dataset, minSupp);
                TimeLogger.stop("Total_Algorithm_Time");
                printStats3(patterns);
                patternCount = patterns.size();
                break;
            }
        }

        System.out.println("\n模式总数: " + patternCount);
        fileOut.flush();
        fileOut.close();
        System.exit(0);
    }

    // 辅助打印方法
    private static void printStats(List<GradualPattern> patterns) {
        TimeLogger.printReport();
        MemoryLogger.printReport();
        CandidateCounter.printReport();
        System.out.println("\n================ 3. 频繁渐进模式结果 (" + patterns.size() + " 个) ================");
        for (GradualPattern p : patterns)
            System.out.printf("模式: %-35s | 支持度: %.4f%n", p.toString(), p.getSupport());
        System.out.println("======================================================================");
    }

    private static void printStats2(List<GradualPattern2> patterns) {
        TimeLogger.printReport();
        MemoryLogger.printReport();
        CandidateCounter.printReport();
        System.out.println("\n================ 3. 频繁渐进模式结果 (" + patterns.size() + " 个) ================");
        for (GradualPattern2 p : patterns)
            System.out.printf("模式: %-35s | 支持度: %.4f%n", p.toString(), p.getSupport());
        System.out.println("======================================================================");
    }

    private static void printStats3(List<GradualPattern3> patterns) {
        TimeLogger.printReport();
        MemoryLogger.printReport();
        CandidateCounter.printReport();
        System.out.println("\n================ 3. 频繁渐进模式结果 (" + patterns.size() + " 个) ================");
        for (GradualPattern3 p : patterns)
            System.out.printf("模式: %-35s | 支持度: %.4f%n", p.toString(), p.getSupport());
        System.out.println("======================================================================");
    }
}