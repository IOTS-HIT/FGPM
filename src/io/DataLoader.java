package io;

import core.Dataset;

import java.io.*;
import java.util.*;

/**
 * 数据加载与清洗器
 *
 * 支持多种数据格式的自动识别和统一清洗：
 *   .csv       — 标准CSV（带表头）
 *   .data      — CSV格式无表头（如breast_cancer）
 *   .dat       — SVM-light稀疏格式（如gas_sensor单文件）
 *   目录        — 多个.dat稀疏文件的合并（如gas_sensor批次）
 *   .Z         — Unix压缩文件，空格分隔无表头（如page_blocks）
 *
 * 清洗流程：
 *   1. 按列名删除日期/时间列（date, time 等）
 *   2. 删除含无效值（空值、NA、-200等）的行
 *   3. 删除非数值列
 *   4. 删除离散列（唯一值 ≤ 15，如类别标签）
 *   5. 删除ID列（唯一值占比 > 99%）
 *   6. 对保留的列做日期值模式检测，删除日期列
 */
public class DataLoader {

    private static final int DISCRETE_UNIQUE_MAX = 15;
    private static final double ID_UNIQUE_RATIO = 0.99;

    private static final Set<String> INVALID_TOKENS = Set.of(
            "", "NA", "N/A", "?", "null", "none",
            "-200", "-200.0", "NaN", "Infinity", "-Infinity"
    );

    private static final Set<String> TIME_COL_NAMES = Set.of(
            "date", "time", "datetime", "timestamp", "date_time"
    );

    // ==================== 公开入口 ====================

    /**
     * 加载原始数据、清洗、保存为标准CSV、返回Dataset。
     *
     * @param rawPath        原始数据路径（文件或目录）
     * @param standardFilePath  清洗后输出路径
     */
    public static Dataset loadAndCleanData(String rawPath, String standardFilePath) throws IOException {
        System.out.println("========== 数据清洗阶段 ==========");

        // ---- 1. 解析原始数据 ----
        ParsedData parsed = parseRawData(rawPath);
        List<String[]> rows = parsed.rows;
        String[] headers = parsed.headers;
        int nCols = headers.length;

        System.out.println("原始维度: " + rows.size() + " 行 x " + nCols + " 列");

        // ---- 2. 标记待删除的列 ----
        Set<Integer> removedCols = new LinkedHashSet<>();

        // 2a. 按列名删除日期/时间列
        for (int j = 0; j < nCols; j++) {
            if (isTimeColumnName(headers[j])) {
                removedCols.add(j);
            }
        }

        // ---- 3. 删除含无效值的行（仅检查未被标记删除的列）----
        List<String[]> validRows = new ArrayList<>();
        for (String[] row : rows) {
            boolean valid = true;
            for (int j = 0; j < nCols; j++) {
                if (removedCols.contains(j)) continue;
                String token = cleanToken(row[j]);
                if (INVALID_TOKENS.contains(token.toLowerCase())) {
                    valid = false;
                    break;
                }
            }
            if (valid) validRows.add(row);
        }
        int rowsRemoved = rows.size() - validRows.size();
        rows = validRows;

        // ---- 4. 逐列分类（单次遍历同时检测非数值/离散/ID/日期） ----
        for (int j = 0; j < nCols; j++) {
            if (removedCols.contains(j)) continue;
            ColumnClass cls = classifyColumn(rows, j);
            if (cls != ColumnClass.KEEP) {
                removedCols.add(j);
            }
        }

        // ---- 5. 构建 Dataset ----
        List<Integer> keepCols = new ArrayList<>();
        for (int j = 0; j < nCols; j++) {
            if (!removedCols.contains(j)) keepCols.add(j);
        }

        int numRows = rows.size();
        int numCols = keepCols.size();

        if (numRows == 0) throw new RuntimeException("清洗后无有效数据行！");
        if (numCols == 0) throw new RuntimeException("清洗后无有效数据列！");

        double[][] data = new double[numRows][numCols];
        String[] cleanHeaders = new String[numCols];

        for (int j = 0; j < numCols; j++) {
            int srcCol = keepCols.get(j);
            cleanHeaders[j] = headers[srcCol];
            // 清理表头中的引号和空格
            cleanHeaders[j] = cleanToken(cleanHeaders[j]);
        }

        for (int i = 0; i < numRows; i++) {
            String[] row = rows.get(i);
            for (int j = 0; j < numCols; j++) {
                int srcCol = keepCols.get(j);
                data[i][j] = Double.parseDouble(cleanToken(row[srcCol]));
            }
        }

        // ---- 6. 输出清洗摘要 ----
        System.out.println("- 剔除行: " + rowsRemoved + "（含无效值）");
        System.out.println("- 剔除列: " + removedCols.size());
        for (int col : removedCols) {
            System.out.println("    · " + headers[col] + " (" + col + ")");
        }
        System.out.println("清洗后维度: " + numRows + " 行 x " + numCols + " 列");

        // ---- 7. 保存标准数据 ----
        saveStandardData(standardFilePath, cleanHeaders, data);

        return new Dataset(data, cleanHeaders);
    }

    // ==================== 列分类 ====================

    private enum ColumnClass { KEEP, NON_NUMERIC, DISCRETE, ID, DATE }

    /**
     * 单次遍历列值，同时判断是否为非数值/离散/ID/日期列。
     */
    private static ColumnClass classifyColumn(List<String[]> rows, int colIdx) {
        Set<Double> uniqueSet = new HashSet<>();
        int dateHits = 0;
        int sampleSize = Math.min(10, rows.size());

        for (int i = 0; i < rows.size(); i++) {
            String token = cleanToken(rows.get(i)[colIdx]);

            // 检查日期模式（仅采样前10行）
            if (i < sampleSize && isDateLike(token)) {
                dateHits++;
            }

            double val;
            try {
                val = Double.parseDouble(token);
            } catch (NumberFormatException e) {
                return ColumnClass.NON_NUMERIC;
            }

            uniqueSet.add(val);
            // 提前终止：唯一值已足够多，不可能是离散或ID列
            if (uniqueSet.size() > DISCRETE_UNIQUE_MAX && uniqueSet.size() < rows.size() * ID_UNIQUE_RATIO) {
                // 既不是离散也不是ID，继续检查日期
                if (i >= sampleSize && dateHits <= sampleSize * 0.6) {
                    return ColumnClass.KEEP; // 提前确认可保留
                }
            }
        }

        // 日期检测：大多数采样值匹配日期模式
        if (dateHits > sampleSize * 0.6) {
            return ColumnClass.DATE;
        }

        int uniqueCount = uniqueSet.size();
        int totalRows = rows.size();

        // 离散检测
        if (uniqueCount <= DISCRETE_UNIQUE_MAX) {
            return ColumnClass.DISCRETE;
        }

        // ID列检测
        if ((double) uniqueCount / totalRows > ID_UNIQUE_RATIO) {
            return ColumnClass.ID;
        }

        return ColumnClass.KEEP;
    }

    // ==================== 格式解析器 ====================

    private static class ParsedData {
        final List<String[]> rows;
        final String[] headers;
        ParsedData(List<String[]> rows, String[] headers) {
            this.rows = rows;
            this.headers = headers;
        }
    }

    private static ParsedData parseRawData(String rawPath) throws IOException {
        File file = new File(rawPath);

        // 目录 → 合并所有 .dat 稀疏文件
        if (file.isDirectory()) {
            return parseSparseDirectory(rawPath);
        }

        String name = file.getName().toLowerCase();

        // Unix 压缩文件 (.Z)
        if (name.endsWith(".z")) {
            return parseCompressedFile(rawPath);
        }

        // SVM-light 稀疏格式 (.dat)
        if (name.endsWith(".dat")) {
            return parseSparseFile(rawPath);
        }

        // 标准CSV（带表头）
        if (name.endsWith(".csv")) {
            return parseDelimitedFile(rawPath, ",", true);
        }

        // .data 文件（自动检测是否有表头：首行含非数值token则视为表头）
        if (name.endsWith(".data")) {
            boolean hasHeader = detectHeader(rawPath, ",");
            return parseDelimitedFile(rawPath, ",", hasHeader);
        }

        // 兜底：尝试CSV带表头
        return parseDelimitedFile(rawPath, ",", true);
    }

    // ---- 分隔符文件（CSV / .data） ----

    private static ParsedData parseDelimitedFile(String path, String delimiter, boolean hasHeader) throws IOException {
        List<String[]> allRows = new ArrayList<>();

        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] tokens = line.split(delimiter, -1);
                // 清洗每个token：去引号、去空格
                for (int i = 0; i < tokens.length; i++) {
                    tokens[i] = cleanToken(tokens[i]);
                }
                allRows.add(tokens);
            }
        }

        if (allRows.isEmpty()) throw new IOException("数据文件为空: " + path);

        String[] headers;
        List<String[]> dataRows;

        if (hasHeader) {
            headers = allRows.get(0);
            dataRows = new ArrayList<>(allRows.subList(1, allRows.size()));
        } else {
            int nCols = allRows.get(0).length;
            headers = generateHeaders(nCols, "attr");
            dataRows = allRows;
        }

        return new ParsedData(dataRows, headers);
    }

    // ---- SVM-light 稀疏格式 ----

    /**
     * SVM-light 格式：label idx:val idx:val ...
     * 转换为稠密表示 [label, feat_1_val, feat_2_val, ...]
     */
    private static ParsedData parseSparseFile(String path) throws IOException {
        List<String[]> denseRows = new ArrayList<>();
        int maxFeatureIdx = 0;

        // 第一遍：确定最大特征索引
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] tokens = line.split("\\s+");
                for (int k = 1; k < tokens.length; k++) {
                    int idx = Integer.parseInt(tokens[k].substring(0, tokens[k].indexOf(':')));
                    if (idx > maxFeatureIdx) maxFeatureIdx = idx;
                }
            }
        }

        // 第二遍：转换为稠密行
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] tokens = line.split("\\s+");

                // class + all features, default "0.0" for missing
                String[] dense = new String[1 + maxFeatureIdx];
                dense[0] = tokens[0]; // class label
                Arrays.fill(dense, 1, dense.length, "0.0");

                for (int k = 1; k < tokens.length; k++) {
                    String pair = tokens[k];
                    int colonPos = pair.indexOf(':');
                    int idx = Integer.parseInt(pair.substring(0, colonPos));
                    String val = pair.substring(colonPos + 1);
                    dense[idx] = val;
                }
                denseRows.add(dense);
            }
        }

        String[] headers = new String[1 + maxFeatureIdx];
        headers[0] = "class";
        for (int i = 1; i <= maxFeatureIdx; i++) {
            headers[i] = "feat_" + i;
        }

        return new ParsedData(denseRows, headers);
    }

    /**
     * 合并目录下所有 .dat 稀疏文件
     */
    private static ParsedData parseSparseDirectory(String dirPath) throws IOException {
        File dir = new File(dirPath);
        File[] datFiles = dir.listFiles((d, name) -> name.endsWith(".dat"));
        if (datFiles == null || datFiles.length == 0) {
            throw new IOException("目录下没有找到 .dat 文件: " + dirPath);
        }

        Arrays.sort(datFiles, Comparator.comparing(File::getName));
        System.out.println("  发现 " + datFiles.length + " 个批次文件，正在合并...");

        List<String[]> allRows = new ArrayList<>();
        int maxFeatureIdx = 0;

        // 第一遍：确定全局最大特征索引
        for (File f : datFiles) {
            try (BufferedReader br = new BufferedReader(new FileReader(f))) {
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    String[] tokens = line.split("\\s+");
                    for (int k = 1; k < tokens.length; k++) {
                        int idx = Integer.parseInt(tokens[k].substring(0, tokens[k].indexOf(':')));
                        if (idx > maxFeatureIdx) maxFeatureIdx = idx;
                    }
                }
            }
        }

        // 第二遍：转换为稠密行
        for (File f : datFiles) {
            try (BufferedReader br = new BufferedReader(new FileReader(f))) {
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    String[] tokens = line.split("\\s+");

                    String[] dense = new String[1 + maxFeatureIdx];
                    dense[0] = tokens[0];
                    Arrays.fill(dense, 1, dense.length, "0.0");

                    for (int k = 1; k < tokens.length; k++) {
                        String pair = tokens[k];
                        int colonPos = pair.indexOf(':');
                        int idx = Integer.parseInt(pair.substring(0, colonPos));
                        dense[idx] = pair.substring(colonPos + 1);
                    }
                    allRows.add(dense);
                }
            }
        }

        String[] headers = new String[1 + maxFeatureIdx];
        headers[0] = "class";
        for (int i = 1; i <= maxFeatureIdx; i++) {
            headers[i] = "feat_" + i;
        }

        return new ParsedData(allRows, headers);
    }

    // ---- Unix 压缩文件 (.Z) ----

    private static ParsedData parseCompressedFile(String path) throws IOException {
        File zFile = new File(path);
        String decompressedPath = path.replaceAll("\\.Z$", "") + ".decompressed";

        // 检查是否已有解压后的文件
        File decompressedFile = new File(decompressedPath);
        if (!decompressedFile.exists()) {
            decompressedFile = new File(path.replaceAll("\\.Z$", ""));
        }

        if (!decompressedFile.exists()) {
            // 尝试用系统命令解压
            System.out.println("  正在解压 .Z 文件...");
            boolean ok = decompressWithCommand(path, decompressedFile.getPath());
            if (!ok) {
                throw new IOException(
                    "无法解压 .Z 文件: " + path + "\n" +
                    "请手动解压（如使用 7-Zip），或将解压后的文件放在同目录下。"
                );
            }
        }

        // 解析为空格分隔的无表头文件
        List<String[]> allRows = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(decompressedFile))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] tokens = line.split("\\s+");
                allRows.add(tokens);
            }
        }

        if (allRows.isEmpty()) throw new IOException("解压后文件为空: " + decompressedFile);

        int nCols = allRows.get(0).length;
        String[] headers = generateHeaders(nCols, "attr");

        return new ParsedData(allRows, headers);
    }

    private static boolean decompressWithCommand(String inputPath, String outputPath) {
        // 尝试多种解压命令
        String[][] commands = {
            {"gzip", "-d", "-c", inputPath},
            {"gunzip", "-c", inputPath},
            {"7z", "e", "-so", inputPath},
            {"bash", "-c", "gzip -d -c \"" + inputPath.replace("\\", "/") + "\""},
        };

        for (String[] cmd : commands) {
            try {
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.redirectErrorStream(true);
                Process p = pb.start();

                try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
                     BufferedWriter writer = new BufferedWriter(new FileWriter(outputPath))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        writer.write(line);
                        writer.newLine();
                    }
                }

                int exitCode = p.waitFor();
                if (exitCode == 0) {
                    System.out.println("  解压成功（使用 " + cmd[0] + "）");
                    return true;
                }
            } catch (Exception ignored) {
                // 尝试下一个命令
            }
        }
        return false;
    }

    // ==================== 辅助方法 ====================

    /**
     * 自动检测分隔符文件的首行是否为表头：
     * 如果首行中没有任何一个token能解析为数字，则视为表头行。
     * 这区分了"纯文字表头"（如 subject#,age,sex,...）和
     * "含混合类型数据的首行"（如 842302,M,17.99,...）。
     */
    private static boolean detectHeader(String path, String delimiter) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String firstLine = br.readLine();
            if (firstLine == null || firstLine.trim().isEmpty()) return false;
            String[] tokens = firstLine.split(delimiter, -1);
            for (String token : tokens) {
                String cleaned = cleanToken(token);
                if (cleaned.isEmpty()) continue;
                try {
                    Double.parseDouble(cleaned);
                    return false; // 有任何一个数值token → 不是表头
                } catch (NumberFormatException e) {
                    // 继续检查下一个token
                }
            }
        }
        return true; // 全部token都不是数值 → 是表头
    }

    /**
     * 清洗token：去除首尾空格、去除配对引号
     */
    static String cleanToken(String token) {
        if (token == null) return "";
        token = token.trim();
        if (token.length() >= 2) {
            char first = token.charAt(0);
            char last = token.charAt(token.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                token = token.substring(1, token.length() - 1).trim();
            }
        }
        return token;
    }

    private static boolean isTimeColumnName(String name) {
        String lower = cleanToken(name).toLowerCase();
        return TIME_COL_NAMES.contains(lower) || lower.startsWith("date") || lower.startsWith("time");
    }

    /**
     * 检查是否为日期/时间格式的值
     * 匹配：YYYY-MM-DD, M/D/YYYY, HH:MM:SS 等
     */
    private static boolean isDateLike(String token) {
        if (token.isEmpty()) return false;
        // ISO日期: 2016-01-11 或 2016-01-11 17:00:00
        if (token.matches("\\d{4}-\\d{2}-\\d{2}.*")) return true;
        // 美国日期: 3/10/2004
        if (token.matches("\\d{1,2}/\\d{1,2}/\\d{4}")) return true;
        // 时间: HH:MM:SS
        if (token.matches("\\d{2}:\\d{2}:\\d{2}")) return true;
        return false;
    }

    private static String[] generateHeaders(int nCols, String prefix) {
        String[] headers = new String[nCols];
        for (int i = 0; i < nCols; i++) {
            headers[i] = prefix + "_" + i;
        }
        return headers;
    }

    private static String[] generateHeaders(int nCols, String firstColPrefix, String restPrefix) {
        String[] headers = new String[nCols];
        headers[0] = firstColPrefix;
        for (int i = 1; i < nCols; i++) {
            headers[i] = restPrefix + "_" + i;
        }
        return headers;
    }

    // ==================== 保存标准数据 ====================

    private static void saveStandardData(String path, String[] headers, double[][] data) throws IOException {
        File targetFile = new File(path);
        if (targetFile.getParentFile() != null) {
            targetFile.getParentFile().mkdirs();
        }

        try (BufferedWriter bw = new BufferedWriter(new FileWriter(targetFile))) {
            bw.write(String.join(",", headers));
            bw.newLine();

            for (double[] row : data) {
                StringBuilder sb = new StringBuilder();
                for (int j = 0; j < row.length; j++) {
                    sb.append(row[j]);
                    if (j < row.length - 1) sb.append(",");
                }
                bw.write(sb.toString());
                bw.newLine();
            }
        }

        System.out.println("标准数据已保存至: " + path);
    }
}
