import java.io.File;
import java.util.*;

/**
 * 实验调度器 —— 自动为每个 (数据集, 支持度, 算法) 组合启动独立 JVM 进程运行 Main。
 * 直接运行本类的 main 方法即可完成全部实验，内存测量互相隔离。
 */
public class ExperimentRunner {

    // 所有可用的数据集 -> 原始文件路径（与 Main 保持一致）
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
        // ==================== 在这里配置实验 ====================
        Map<String, double[]> config = new LinkedHashMap<>();
        // 格式：数据集名 -> 支持度数组
        // config.put("air_quality1k", new double[]{0.01, 0.009, 0.008, 0.007, 0.006, 0.005});
        // config.put("breast_cancer", new double[]{0.1, 0.09, 0.08, 0.07, 0.06, 0.05});
        // config.put("eeg_eye_state", new double[]{0.01, 0.009, 0.008, 0.007, 0.006, 0.005});
        // config.put("page_blocks", new double[]{0.05, 0.045, 0.04, 0.035, 0.03, 0.025});
        config.put("parkinsons_telemonitoring", new double[]{0.05, 0.045, 0.04, 0.035, 0.03, 0.025});
        config.put("wall_following_robot_navigation", new double[]{0.05, 0.045, 0.04, 0.035, 0.03, 0.025});
        config.put("synthetic_n500_m20", new double[]{0.03});
        config.put("synthetic_n1k_m20", new double[]{0.03});
        config.put("synthetic_n2k_m20", new double[]{0.03});
        config.put("synthetic_n4k_m20", new double[]{0.03});
        config.put("synthetic_n8k_m20", new double[]{0.03});
        config.put("synthetic_n16k_m20", new double[]{0.03});
        // ============================================================

        // 要运行的算法（名字必须与 Main 中的 AlgoChoice 枚举一致）
        String[] algos = {"FGPMiner", "FGPMINER_2", "SGRITE", "FGPMINER_1"};
        // 获取 Java 可执行文件路径和当前类路径
        String javaHome = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
        String classpath = System.getProperty("java.class.path");

        System.out.println("调度器启动，Java路径: " + javaHome);
        System.out.println("Classpath: " + classpath);

        int total = 0;
        for (Map.Entry<String, double[]> entry : config.entrySet()) {
            String dataset = entry.getKey();
            double[] supps = entry.getValue();

            if (!DATASET_PATHS.containsKey(dataset)) {
                System.err.println("警告：数据集 " + dataset + " 的原始路径未定义，跳过。");
                continue;
            }

            for (double supp : supps) {
                for (String algo : algos) {
                    total++;
                    System.out.printf("[%d] 运行 %s | 数据集=%s | 支持度=%.3f%n", total, algo, dataset, supp);

                    ProcessBuilder pb = new ProcessBuilder(
                            javaHome,
                            "-Xmx16g",                // 给每个子进程固定堆大小，可按需修改
                            "-cp", classpath,
                            "Main",                  // 如果 Main 在某个包下，请写成 "包名.Main"
                            dataset,
                            String.valueOf(supp),
                            algo
                    );
                    // 子进程的 System.out 已在 Main 内部重定向到文件，这里只继承错误输出
                    pb.redirectErrorStream(false);
                    pb.redirectOutput(ProcessBuilder.Redirect.INHERIT); // 控制台可看到少量输出（如果 Main 有打印到控制台）
                    Process p = pb.start();
                    int exitCode = p.waitFor();      // 等待当前实验结束
                    if (exitCode != 0) {
                        System.err.printf("错误：子进程退出码 %d (数据集=%s, supp=%.3f, algo=%s)%n",
                                exitCode, dataset, supp, algo);
                    } else {
                        System.out.println("    完成 ✓");
                    }
                }
            }
        }

        System.out.println("全部实验结束！共运行 " + total + " 组。结果保存在 output/ 目录下。");
    }
}