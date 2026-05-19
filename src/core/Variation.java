package core;

/**
 * 属性的变化趋势
 * 对应文献中的比较操作符（只考虑严格的递增和递减）
 */
public enum Variation {
    INCREASING("+"),  // 递增 (the more ... increases)
    DECREASING("-");  // 递减 (the more ... decreases)

    private final String symbol;

    Variation(String symbol) {
        this.symbol = symbol;
    }

    public String getSymbol() {
        return symbol;
    }

    /**
     * 获取互补的变化趋势 (Lemma 1 会用到，虽然你不挖掘最大模式，但可以用来减半搜索空间)
     */
    public Variation getComplement() {
        return this == INCREASING ? DECREASING : INCREASING;
    }
}