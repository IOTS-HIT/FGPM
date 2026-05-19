package core;

import java.util.BitSet;

/**
 * Compact upper-triangular 3-state matrix.
 *
 * Only stores entries (i, j) with i < j. Each cell encodes 3 states via 2 bits:
 *   - lt bit: val[i] < val[j]
 *   - gt bit: val[i] > val[j]
 *   - neither: val[i] == val[j] (or contradictory both-set after AND)
 *
 * Storage per row i: 2*(size-i-1) bits in a single BitSet.
 * For j > i, bits at positions [2*(j-i-1), 2*(j-i-1)+1] encode the relation.
 *
 * Memory: sum(2*(n-i-1)) = n(n-1) bits, roughly half of FullMatrix's n² bits.
 * The complement() is O(1) interpretation flip — no bit shuffling needed.
 * Used by FGPMiner_2 and the combined FGPMiner.
 */
public class CompactTriMatrix implements IMatrix {

    private final int size;
    // rows[i] stores 2*(size-i-1) bits for j > i
    private final BitSet[] rows;
    // true = increasing view (lt→forward edge), false = decreasing view (gt→forward edge)
    private final boolean increasingView;

    /** Construct an empty increasing-view matrix. */
    public CompactTriMatrix(int size) {
        this(size, true);
    }

    private CompactTriMatrix(int size, boolean increasingView) {
        this.size = size;
        this.increasingView = increasingView;
        this.rows = new BitSet[size];
        for (int i = 0; i < size; i++) {
            this.rows[i] = new BitSet(2 * (size - i - 1));
        }
    }

    /** Internal: construct from pre-built rows with explicit view. */
    private CompactTriMatrix(int size, BitSet[] rows, boolean increasingView) {
        this.size = size;
        this.rows = rows;
        this.increasingView = increasingView;
    }

    @Override
    public int getSize() {
        return size;
    }

    // ──── bit-position helpers ────

    // Position of lt bit for cell (i, j) where i < j
    private static int ltPos(int i, int j) {
        return 2 * (j - i - 1);
    }

    // Position of gt bit for cell (i, j) where i < j
    private static int gtPos(int i, int j) {
        return 2 * (j - i - 1) + 1;
    }

    // Column index from pair position (0-based pair index in row i)
    private static int colFromPair(int i, int pairIdx) {
        return i + 1 + pairIdx;
    }

    // ──── IMatrix implementation ────

    @Override
    public void set(int i, int j) {
        if (i == j) return;
        if (increasingView) {
            // edge i→j means val[i] < val[j]
            if (i < j) {
                rows[i].set(ltPos(i, j));
            } else {
                // val[i] < val[j] with i > j → val[j] > val[i] → gt at (j, i)
                rows[j].set(gtPos(j, i));
            }
        } else {
            // decreasing view: edge i→j means val[i] > val[j]
            if (i < j) {
                rows[i].set(gtPos(i, j));
            } else {
                // val[i] > val[j] with i > j → val[j] < val[i] → lt at (j, i)
                rows[j].set(ltPos(j, i));
            }
        }
    }

    @Override
    public IMatrix and(IMatrix other) {
        if (other instanceof CompactTriMatrix) {
            return andCompact((CompactTriMatrix) other);
        }
        throw new IllegalArgumentException("Cannot AND CompactTriMatrix with " + other.getClass().getSimpleName());
    }

    private CompactTriMatrix andCompact(CompactTriMatrix other) {
        if (this.size != other.size) {
            throw new IllegalArgumentException("Matrix size mismatch: " + this.size + " vs " + other.size);
        }
        // Both must have the same view for AND to make sense
        BitSet[] resultRows = new BitSet[size];
        for (int i = 0; i < size; i++) {
            resultRows[i] = (BitSet) this.rows[i].clone();
            resultRows[i].and(other.rows[i]);
        }
        return new CompactTriMatrix(size, resultRows, this.increasingView);
    }

    @Override
    public IMatrix complement() {
        // Clone rows, flip view flag. No bit manipulation needed.
        BitSet[] clonedRows = new BitSet[size];
        for (int i = 0; i < size; i++) {
            clonedRows[i] = (BitSet) this.rows[i].clone();
        }
        return new CompactTriMatrix(size, clonedRows, !this.increasingView);
    }

    @Override
    public int nextSetBit(int u, int fromIndex) {
        if (increasingView) {
            return nextIncBit(u, fromIndex);
        } else {
            return nextDecBit(u, fromIndex);
        }
    }

    private int nextIncBit(int u, int fromIndex) {
        // (a) v < u: check gt bit at (v, u) for each v in [fromIndex, u-1]
        for (int v = fromIndex; v < u; v++) {
            int pos = gtPos(v, u);
            if (pos < rows[v].size() && rows[v].get(pos)) {
                return v;
            }
        }
        // (b) v > u: scan lt bits in row u
        int startPair = Math.max(0, fromIndex - u - 1);
        int startPos = 2 * startPair;
        BitSet row = rows[u];
        for (int p = row.nextSetBit(startPos); p >= 0; p = row.nextSetBit(p + 1)) {
            if (p % 2 == 0) { // lt bit
                return colFromPair(u, p / 2);
            }
        }
        return -1;
    }

    private int nextDecBit(int u, int fromIndex) {
        // (a) v < u: check lt bit at (v, u) for each v in [fromIndex, u-1]
        for (int v = fromIndex; v < u; v++) {
            int pos = ltPos(v, u);
            if (pos < rows[v].size() && rows[v].get(pos)) {
                return v;
            }
        }
        // (b) v > u: scan gt bits in row u
        int startPair = Math.max(0, fromIndex - u - 1);
        int startPos = 2 * startPair + 1; // first gt bit position
        if (startPos >= rows[u].size()) return -1;
        BitSet row = rows[u];
        for (int p = row.nextSetBit(startPos); p >= 0; p = row.nextSetBit(p + 1)) {
            if (p % 2 == 1) { // gt bit
                return colFromPair(u, p / 2);
            }
        }
        return -1;
    }

    @Override
    public int outDegree(int u) {
        if (increasingView) {
            return incOutDegree(u);
        } else {
            return decOutDegree(u);
        }
    }

    private int incOutDegree(int u) {
        int count = 0;
        // v > u: count lt bits in row u
        BitSet row = rows[u];
        for (int p = row.nextSetBit(0); p >= 0; p = row.nextSetBit(p + 1)) {
            if (p % 2 == 0) count++;
        }
        // v < u: count rows v where gt bit for (v, u) is set
        for (int v = 0; v < u; v++) {
            int pos = gtPos(v, u);
            if (pos < rows[v].size() && rows[v].get(pos)) {
                count++;
            }
        }
        return count;
    }

    private int decOutDegree(int u) {
        int count = 0;
        // v > u: count gt bits in row u
        BitSet row = rows[u];
        for (int p = row.nextSetBit(0); p >= 0; p = row.nextSetBit(p + 1)) {
            if (p % 2 == 1) count++;
        }
        // v < u: count rows v where lt bit for (v, u) is set
        for (int v = 0; v < u; v++) {
            int pos = ltPos(v, u);
            if (pos < rows[v].size() && rows[v].get(pos)) {
                count++;
            }
        }
        return count;
    }

    // ──── for debugging ────

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(increasingView ? "Increasing" : "Decreasing").append(" view:\n");
        for (int i = 0; i < Math.min(size, 20); i++) {
            for (int j = i + 1; j < Math.min(size, 20); j++) {
                boolean lt = rows[i].get(ltPos(i, j));
                boolean gt = rows[i].get(gtPos(i, j));
                sb.append(String.format("(%d,%d):%s ", i, j,
                        lt && gt ? "X" : lt ? "<" : gt ? ">" : "?"));
            }
            if (size > 20) sb.append("...");
            sb.append('\n');
        }
        if (size > 20) sb.append("...\n");
        return sb.toString();
    }
}
