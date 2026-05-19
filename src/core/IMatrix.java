package core;

/**
 * Unified matrix interface for gradual pattern mining.
 * All algorithms use this interface so that the only difference between
 * baseline and optimized variants is the concrete matrix implementation.
 */
public interface IMatrix {

    /** Matrix dimension (number of data rows). */
    int getSize();

    /** Set edge i→j in the increasing view (val[i] < val[j]). */
    void set(int i, int j);

    /** Matrix AND for pattern intersection. Both matrices must have same size. */
    IMatrix and(IMatrix other);

    /**
     * Complement / transpose.
     * For the increasing view, returns the decreasing-view matrix.
     * The result is an independent copy.
     */
    IMatrix complement();

    /**
     * Next outgoing neighbor from node u, starting at fromIndex (inclusive).
     * Returns the smallest v >= fromIndex with edge u→v, or -1 if none.
     */
    int nextSetBit(int u, int fromIndex);

    /** Number of outgoing edges from node u. */
    int outDegree(int u);
}
