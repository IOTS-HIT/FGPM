package util;

/**
 * 候选模式计数器
 * 统计算法运行期间"计算过支持度"的候选模式总数（包括 1-项集）。
 */
public class CandidateCounter {
    private static long count = 0;

    /** 每次计算一个候选模式的支持度前调用 */
    public static void increment() {
        count++;
    }

    public static long getCount() {
        return count;
    }

    public static void printReport() {
        System.out.println("\n============ 候选模式统计 (Candidate Count) ============");
        System.out.println("计算过支持度的候选模式总数 : " + count);
        System.out.println("======================================================");
    }

    public static void reset() {
        count = 0;
    }
}
