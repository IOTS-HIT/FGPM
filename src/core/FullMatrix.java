package core;

import java.util.BitSet;

/**
 * Full n×n adjacency matrix using n BitSet arrays.
 * Used by the baseline SGriteMiner and optimization variants 1 and 3.
 *
 * Memory: n BitSets, each covering n bits → ~n² bits.
 */
public class FullMatrix implements IMatrix {

    private final int size;
    private final BitSet[] rows;

    public FullMatrix(int size) {
        this.size = size;
        this.rows = new BitSet[size];
        for (int i = 0; i < size; i++) {
            this.rows[i] = new BitSet(size);
        }
    }

    /** Internal constructor: takes pre-built rows (no copy). */
    private FullMatrix(int size, BitSet[] rows) {
        this.size = size;
        this.rows = rows;
    }

    @Override
    public int getSize() {
        return size;
    }

    @Override
    public void set(int i, int j) {
        rows[i].set(j);
    }

    @Override
    public IMatrix and(IMatrix other) {
        if (other instanceof FullMatrix) {
            return andFull((FullMatrix) other);
        }
        throw new IllegalArgumentException("Cannot AND FullMatrix with " + other.getClass().getSimpleName());
    }

    private FullMatrix andFull(FullMatrix other) {
        if (this.size != other.size) {
            throw new IllegalArgumentException("Matrix size mismatch: " + this.size + " vs " + other.size);
        }
        BitSet[] resultRows = new BitSet[size];
        for (int i = 0; i < size; i++) {
            resultRows[i] = (BitSet) this.rows[i].clone();
            resultRows[i].and(other.rows[i]);
        }
        return new FullMatrix(size, resultRows);
    }

    @Override
    public IMatrix complement() {
        BitSet[] resultRows = new BitSet[size];
        for (int i = 0; i < size; i++) {
            resultRows[i] = new BitSet(size);
        }
        for (int i = 0; i < size; i++) {
            BitSet row = this.rows[i];
            for (int j = row.nextSetBit(0); j >= 0; j = row.nextSetBit(j + 1)) {
                resultRows[j].set(i);
            }
        }
        return new FullMatrix(size, resultRows);
    }

    @Override
    public int nextSetBit(int u, int fromIndex) {
        return rows[u].nextSetBit(fromIndex);
    }

    @Override
    public int outDegree(int u) {
        return rows[u].cardinality();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < size && i < 20; i++) {
            for (int j = 0; j < size && j < 20; j++) {
                sb.append(rows[i].get(j) ? "1 " : "0 ");
            }
            if (size > 20) sb.append("...");
            sb.append('\n');
        }
        if (size > 20) sb.append("...\n");
        return sb.toString();
    }
}
