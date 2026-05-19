import algorithm.*;
import core.Dataset;
import core.GradualPattern;
import io.DataLoader;
import util.MemoryLogger;
import util.TimeLogger;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.List;

public class Main {

    // ── Algorithm selection ──
    // Change this to switch between algorithms for benchmarking:
    //   "SGriteMiner"  — Baseline (FullMatrix)
    //   "FGPMiner_1"   — Opt 1: O(n) hash-dedup 1-itemset support
    //   "FGPMiner_2"   — Opt 2: CompactTriMatrix (upper-tri 3-state)
    //   "FGPMiner_3"   — Opt 3: Heuristic pre-DFS pruning
    //   "FGPMiner"     — All three optimizations combined
    private static final String ALGORITHM = "FGPMiner";

    public static void main(String[] args) {
        // ==========================================
        // 1. Define parameters
        // ==========================================
        String rawDataDir = "dataset/rawData/";
        String rawFilePath = rawDataDir + "air_quality1k.csv";
        String standardFilePath = "dataset/standardData/air_quality1k_clean.csv";
        double minSupp = 0.05;

        // ==========================================
        // 2. Build output file path
        // ==========================================
        File rawFile = new File(rawFilePath);
        String datasetName = rawFile.getName().contains(".")
                ? rawFile.getName().substring(0, rawFile.getName().lastIndexOf('.'))
                : rawFile.getName();

        String outputDir = "output/";
        File dir = new File(outputDir);
        if (!dir.exists()) dir.mkdirs();

        String logFileName = String.format("%s%s_%s_%s.txt", outputDir, ALGORITHM, datasetName, minSupp);

        PrintStream originalOut = System.out;

        try (PrintStream fileOut = new PrintStream(new FileOutputStream(logFileName))) {
            System.setOut(fileOut);

            prepareSampleData(rawFilePath);

            // ==========================================
            // 4. Data loading & cleaning
            // ==========================================
            System.out.println("================ 1. Data Cleaning ================");
            Dataset dataset = DataLoader.loadAndCleanData(rawFilePath, standardFilePath);

            // ==========================================
            // 5. Run mining algorithm with performance monitoring
            // ==========================================
            System.out.println("\n================ 2. Pattern Mining ================");
            System.out.println("Algorithm: " + ALGORITHM);
            System.out.println("Min support threshold: " + minSupp);

            TimeLogger.reset();
            MemoryLogger.reset();
            MemoryLogger.start();
            TimeLogger.start("Total_Algorithm_Time");

            List<GradualPattern> frequentPatterns = runAlgorithm(dataset, minSupp);

            TimeLogger.stop("Total_Algorithm_Time");

            // ==========================================
            // 6. Print performance stats & results
            // ==========================================
            TimeLogger.printReport();
            MemoryLogger.printReport();

            System.out.println("\n================ 3. Frequent Gradual Patterns (" + frequentPatterns.size() + " found) ================");
            for (GradualPattern p : frequentPatterns) {
                System.out.printf("Pattern: %-30s | Support: %.4f\n", p.toString(), p.getSupport());
            }
            System.out.println("======================================================================");

        } catch (Exception e) {
            System.setOut(originalOut);
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
        } finally {
            System.setOut(originalOut);
            System.out.println("Done! Log saved to: " + logFileName);
        }
    }

    private static List<GradualPattern> runAlgorithm(Dataset dataset, double minSupp) {
        switch (ALGORITHM) {
            case "SGriteMiner":
                return new SGriteMiner().mine(dataset, minSupp);
            case "FGPMiner_1":
                return new FGPMiner_1().mine(dataset, minSupp);
            case "FGPMiner_2":
                return new FGPMiner_2().mine(dataset, minSupp);
            case "FGPMiner_3":
                return new FGPMiner_3().mine(dataset, minSupp);
            case "FGPMiner":
                return new FGPMiner().mine(dataset, minSupp);
            default:
                throw new IllegalArgumentException("Unknown algorithm: " + ALGORITHM);
        }
    }

    // Generate sample test data if the raw file doesn't exist
    private static void prepareSampleData(String rawFilePath) throws java.io.IOException {
        File file = new File(rawFilePath);
        if (file.exists()) return;
        if (file.getParentFile() != null) file.getParentFile().mkdirs();
        try (java.io.FileWriter writer = new java.io.FileWriter(file)) {
            writer.write("Name,Age,Salary,Vehicle\n");
            writer.write("o1,20,1200,1\n");
            writer.write("o2,28,1850,1\n");
            writer.write("o3,24,1200,0\n");
            writer.write("o4,35,2200,1\n");
            writer.write("o5,30,2000,1\n");
            writer.write("o6,40,3400,1\n");
            writer.write("o_dirty,45,-200,1\n");
            writer.write("o7,52,3400,2\n");
            writer.write("o8,41,5000,2\n");
        }
    }
}
