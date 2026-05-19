# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

FGP (Frequent Gradual Pattern) Miner — a Java research project implementing gradual pattern mining algorithms. Given a numeric dataset and a minimum support threshold, it discovers gradual patterns of the form "the more X increases, the more Y decreases" (e.g., `{Age+, Salary-}`).

## Build & Run

This is an IntelliJ IDEA project (no Maven/Gradle). JDK 21 is required.

- **Compile and run**: Use IntelliJ's Run button on `src/Main.java`, or from CLI:
  ```
  javac -cp lib/RoaringBitmap-1.3.0.jar -d out src/core/*.java src/algorithm/*.java src/io/*.java src/util/*.java src/Main.java
  java -cp out:lib/RoaringBitmap-1.3.0.jar Main
  ```
- **External dependency**: `lib/RoaringBitmap-1.3.0.jar` (currently on classpath but not yet used in code)

There are no tests in this project.

## Architecture

### Data Flow
1. `DataLoader.loadAndCleanData()` reads raw CSV from `dataset/rawData/`, cleans it (drops Date/Time columns, removes rows with `-200` sensor missing values, filters to numeric-only columns), writes cleaned CSV to `dataset/standardData/`, and returns a `Dataset` object.
2. A mining algorithm is invoked with `miner.mine(dataset, minSupp)`, returning `List<GradualPattern>`.
3. Results are printed to stdout (redirected to `output/` files by `Main`).

### Core Domain Model (`src/core/`)
- **Variation**: Enum — `INCREASING(+)` or `DECREASING(-)`.
- **GradualItem**: An attribute index + Variation (e.g., "Age+"). Comparable (lexicographic by attribute index, then + before -).
- **GradualPattern**: Sorted list of GradualItems + an AdjacencyMatrix + support value. Detects contradictions (same attribute with both + and -).
- **GradualPattern2**: Same as GradualPattern but carries a TriStateMatrix instead of AdjacencyMatrix (used only by FGPMiner_2).
- **AdjacencyMatrix**: n×n binary matrix stored as `BitSet[]`. Supports `and()` (bitwise AND for pattern intersection) and `transpose()` (for deriving decreasing from increasing).
- **TriStateMatrix**: Upper-triangular matrix with two BitSet arrays (`ltBits`/`gtBits`) encoding 3-state logic. `and()` merges states; `getComplement()` swaps lt/gt for O(1) decreasing matrix derivation.

### Algorithms (`src/algorithm/`) — Progressive Optimization Variants

All algorithms follow the same DFS + Apriori pruning structure, differing in optimization strategies:

| Algorithm | 1-itemset Support | Matrix Type | Support Evaluator | Key Optimization |
|---|---|---|---|---|
| **SGriteMiner** | Build full matrix + DFS longest path | AdjacencyMatrix | SupportEvaluator | Baseline |
| **FGPMiner_1** | O(n) hash-dedup (unique values - 1) / (rows - 1); matrix built only if frequent | AdjacencyMatrix | SupportEvaluator | Delayed matrix construction for 1-itemsets |
| **FGPMiner_2** | Full matrix (upper-tri only) | TriStateMatrix | SupportEvaluator2 | Upper-tri 3-state matrix halves storage; O(1) complement |
| **FGPMiner_3** | Same as FGPMiner_1 | AdjacencyMatrix | SupportEvaluator3 | Heuristic upper-bound pruning before DFS (max out-degree, active node count, edge count) |

### Support Evaluation (`src/algorithm/`)
- **SupportEvaluator**: Memoized DFS for longest path in DAG over AdjacencyMatrix. `support = longestPath / (n - 1)`.
- **SupportEvaluator2**: Same algorithm adapted for TriStateMatrix's split lt/gt edge traversal.
- **SupportEvaluator3**: Adds 3 fast pre-DFS pruning checks (max out-degree < minL, active nodes < minL, total edges < minL*(minL+1)/2). Falls through to full DFS only if bounds pass.

### IO (`src/io/`)
- **DataLoader**: CSV loading + cleaning (see Data Flow above).
- **ResultWriter**: Writes patterns to text files (currently unused by Main, which redirects stdout instead).

### Utilities (`src/util/`)
- **TimeLogger**: Named-stopwatch system using `System.nanoTime()`. Used to profile matrix AND operations and support evaluation separately.
- **MemoryLogger**: Peak memory tracker using `Runtime` memory queries, sampled via `check()` calls throughout mining.

## Switching Algorithms

In `Main.java`, uncomment/comment the algorithm instantiation block (lines ~78-81) and the output filename format (lines ~38-41). FGPMiner_2 returns `GradualPattern2` so its result list type differs from the other three which return `GradualPattern`.

## Dataset Conventions

- Raw CSV files: `dataset/rawData/`
- Cleaned CSV files (auto-generated): `dataset/standardData/`
- Output logs: `output/` with naming convention `{Algorithm}_{DatasetName}_{minSupp}.txt`
