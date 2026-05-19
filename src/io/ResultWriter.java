package io;

import core.GradualPattern;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.List;

/**
 * 结果输出器
 * 负责将挖掘出的频繁渐进模式写入到文本文件中
 */
public class ResultWriter {

    /**
     * 将频繁模式列表按格式写入到指定的输出文件中
     *
     * @param patterns   挖掘出的渐进模式列表
     * @param outputPath 结果输出文件路径
     * @param minSupp    挖掘时使用的最小支持度阈值 (用于记录在文件头部)
     */
    public static void writePatterns(List<GradualPattern> patterns, String outputPath, double minSupp) throws IOException {
        File targetFile = new File(outputPath);
        if (targetFile.getParentFile() != null) {
            targetFile.getParentFile().mkdirs();
        }

        try (BufferedWriter bw = new BufferedWriter(new FileWriter(targetFile))) {
            // 写入文件头信息
            bw.write("=========================================");
            bw.newLine();
            bw.write("Gradual Pattern Mining Results");
            bw.newLine();
            bw.write("Total Patterns Found: " + patterns.size());
            bw.newLine();
            bw.write("Minimum Support Threshold: " + String.format("%.2f%%", minSupp * 100));
            bw.newLine();
            bw.write("=========================================");
            bw.newLine();
            bw.newLine();

            // 如果没有模式，直接结束
            if (patterns.isEmpty()) {
                bw.write("No frequent gradual patterns found.");
                return;
            }

            // 按格式遍历输出模式
            // 格式示例: Pattern: {Age+, Salary-}, Support: 0.8500
            for (GradualPattern pattern : patterns) {
                String patternStr = String.format("Pattern: %-30s | Support: %.4f",
                        pattern.toString(), pattern.getSupport());
                bw.write(patternStr);
                bw.newLine();
            }

            System.out.println("挖掘结果已成功写入到: " + outputPath);
        }
    }
}
