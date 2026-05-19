package io;

import core.Dataset;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 数据加载与清洗器
 * 升级版：支持排除特定非数值列（如 Date, Time），并精准处理传感器异常值（如 -200）
 */
public class DataLoader {

    /**
     * 读取原始数据，进行清洗，将其保存为标准数据，并加载到内存
     */
    public static Dataset loadAndCleanData(String rawFilePath, String standardFilePath) throws IOException {
        List<String[]> validRows = new ArrayList<>();
        String[] headers = null;

        // ==========================================
        // 第一阶段：确定要保留的目标列，并清洗无效数据行
        // ==========================================
        List<Integer> targetColIndices = new ArrayList<>();

        try (BufferedReader br = new BufferedReader(new FileReader(rawFilePath))) {
            String line = br.readLine();
            if (line == null) {
                throw new IOException("数据集为空！");
            }
            headers = line.split(",", -1);

            // 1. 显式排除与时间相关的列
            for (int i = 0; i < headers.length; i++) {
                String colName = headers[i].trim().toLowerCase();
                // 只要列名不是 date 或 time，就加入目标考察范围
                if (!colName.equals("date") && !colName.equals("time")) {
                    targetColIndices.add(i);
                }
            }

            // 2. 读取数据行，剔除包含空值或异常缺失值（-200）的行
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue; // 跳过空行

                String[] values = line.split(",", -1);
                if (values.length != headers.length) continue; // 跳过列数不匹配的坏数据

                boolean hasInvalid = false;
                // 只检查目标保留列中的数据是否有效
                for (int colIdx : targetColIndices) {
                    String val = values[colIdx].trim();

                    // 【关键修复】针对传感器数据集的特殊缺失值 -200 进行拦截
                    if (val.isEmpty() || val.equalsIgnoreCase("NA") || val.equals("?")
                            || val.equals("-200") || val.equals("-200.0")) {
                        hasInvalid = true;
                        break;
                    }
                }

                // 如果目标列全部有效，则保留该行
                if (!hasInvalid) {
                    validRows.add(values);
                }
            }
        }

        if (validRows.isEmpty()) {
            throw new RuntimeException("数据清洗失败：清洗后没有剩余的有效数据行！请检查过滤条件。");
        }

        // ==========================================
        // 第二阶段：二次扫描，确保保留下来的列都是纯数值型
        // ==========================================
        List<Integer> numericColIndices = new ArrayList<>();
        for (int colIdx : targetColIndices) {
            boolean isNumeric = true;
            for (String[] row : validRows) {
                try {
                    Double.parseDouble(row[colIdx].trim());
                } catch (NumberFormatException e) {
                    isNumeric = false;
                    break;
                }
            }
            if (isNumeric) {
                numericColIndices.add(colIdx);
            }
        }

        // ==========================================
        // 第三阶段：构建内存 Dataset 并持久化到标准文件
        // ==========================================
        int numRows = validRows.size();
        int numCols = numericColIndices.size();
        double[][] data = new double[numRows][numCols];
        String[] cleanHeaders = new String[numCols];

        // 提取最终保留的表头
        for (int j = 0; j < numCols; j++) {
            cleanHeaders[j] = headers[numericColIndices.get(j)].trim();
        }

        // 提取最终双精度浮点数据
        for (int i = 0; i < numRows; i++) {
            String[] row = validRows.get(i);
            for (int j = 0; j < numCols; j++) {
                data[i][j] = Double.parseDouble(row[numericColIndices.get(j)].trim());
            }
        }

        saveStandardData(standardFilePath, cleanHeaders, data);

        System.out.println("数据清洗完毕！");
        System.out.println("- 剔除了 Date, Time 列");
        System.out.println("- 剔除了含有 -200 (传感器缺失值) 的脏数据行");
        System.out.println("原始维度: ? x " + headers.length + " -> 干净数据维度: " + numRows + " x " + numCols);

        return new Dataset(data, cleanHeaders);
    }

    /**
     * 将清洗后的数据写入标准目录
     */
    private static void saveStandardData(String path, String[] headers, double[][] data) throws IOException {
        File targetFile = new File(path);
        if (targetFile.getParentFile() != null) {
            targetFile.getParentFile().mkdirs();
        }

        try (BufferedWriter bw = new BufferedWriter(new FileWriter(targetFile))) {
            bw.write(String.join(",", headers));
            bw.newLine();

            for (int i = 0; i < data.length; i++) {
                StringBuilder rowStr = new StringBuilder();
                for (int j = 0; j < data[i].length; j++) {
                    rowStr.append(data[i][j]);
                    if (j < data[i].length - 1) {
                        rowStr.append(",");
                    }
                }
                bw.write(rowStr.toString());
                bw.newLine();
            }
        }
    }
}
