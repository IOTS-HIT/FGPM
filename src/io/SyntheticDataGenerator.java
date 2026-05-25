package io;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Random;

/**
 * 渐进模式挖掘专用——合成数据集生成器
 */
public class SyntheticDataGenerator {

    /**
     * @param outputPath 输出文件路径
     * @param numRows    行数 (n) - 数据集规模
     * @param numCols    列数 (m) - 属性维度
     * @param noiseLevel 噪声水平 (0.0 到 1.0), 越大则序关系越乱
     */
    public static void generateDataset(String outputPath, int numRows, int numCols, double noiseLevel) throws IOException {
        double[][] data = new double[numRows][numCols];
        Random rand = new Random(42); // 固定随机种子以保证实验可复现

        // 为每列随机分配一种基础变化趋势，确保列与列之间存在潜在的渐进模式
        // 0: 递增, 1: 递减, 2: 周期震荡, 3: 随机无序
        int[] columnTrends = new int[numCols];
        for (int j = 0; j < numCols; j++) {
            columnTrends[j] = rand.nextInt(4);
        }

        for (int i = 0; i < numRows; i++) {
            // 归一化时间步/进度因子 (0.0 ~ 1.0)
            double progress = (double) i / (numRows - 1);

            for (int j = 0; j < numCols; j++) {
                double baseValue = 0.0;

                switch (columnTrends[j]) {
                    case 0: // 强递增趋势 (例如：模拟某个随时间增长的指标)
                        baseValue = progress * 100.0;
                        break;
                    case 1: // 强递减趋势
                        baseValue = (1.0 - progress) * 100.0;
                        break;
                    case 2: // 周期震荡趋势 (制造局部的序变化)
                        baseValue = Math.sin(progress * Math.PI * 4) * 50.0 + 50.0;
                        break;
                    case 3: // 纯随机分布
                        baseValue = rand.nextDouble() * 100.0;
                        break;
                }

                // 注入高斯噪声，模拟现实中的测量误差或微小波动
                // 噪声水平决定了最终支持度的大小（噪声越小，频繁模式越明显）
                double noise = rand.nextGaussian() * noiseLevel * 20.0;
                data[i][j] = baseValue + noise;
            }
        }

        // 写入 CSV 文件
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(outputPath))) {
            // 生成表头 Attr0, Attr1, ...
            StringBuilder header = new StringBuilder();
            for (int j = 0; j < numCols; j++) {
                header.append("Attr").append(j).append(j == numCols - 1 ? "" : ",");
            }
            bw.write(header.toString());
            bw.newLine();

            // 写入数据
            for (int i = 0; i < numRows; i++) {
                StringBuilder row = new StringBuilder();
                for (int j = 0; j < numCols; j++) {
                    row.append(String.format("%.4f", data[i][j])).append(j == numCols - 1 ? "" : ",");
                }
                bw.write(row.toString());
                bw.newLine();
            }
        }
        System.out.println("成功生成合成数据集: " + outputPath + " [" + numRows + " x " + numCols + "]");
    }

    public static void main(String[] args) throws IOException {
        // 示例：生成 6 个不同规模的合成数据集用于 Scalability 测试

        // 1-3: 测试行数 n 的变动 (固定列数 m = 20)
        generateDataset("dataset/rawData/synthetic_n500_m20.csv", 500, 20, 0.1);
        generateDataset("dataset/rawData/synthetic_n1k_m20.csv", 1000, 20, 0.1);
        generateDataset("dataset/rawData/synthetic_n2k_m20.csv", 2000, 20, 0.1);

        // 4-6: 测试列数 m 的变动 (固定行数 n = 2000)
        generateDataset("dataset/rawData/synthetic_n4k_m40.csv", 4000, 40, 0.1);
        generateDataset("dataset/rawData/synthetic_n8k_m40.csv", 8000, 40, 0.1);
        generateDataset("dataset/rawData/synthetic_n16k_m40.csv", 16000, 40, 0.1);
    }
}