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
2. A mining algorithm is invoked with `miner.mine(dataset, minSupp)`, returning `List<GradualPattern>` or `List<GradualPattern2>`.
3. Results are printed to stdout (redirected to `output/` files by `Main`).

### Core Domain Model (`src/core/`)
- **Variation**: Enum — `INCREASING(+)` or `DECREASING(-)`.
- **GradualItem**: An attribute index + name + Variation (e.g., "Age+"). Comparable (lexicographic by attribute index, then + before -).
- **GradualPattern**: Sorted list of GradualItems + an AdjacencyMatrix + support value. Detects contradictions (same attribute with both + and - via `hasContradiction()`, currently unused).
- **GradualPattern2**: Same as GradualPattern but carries a TriStateMatrix instead of AdjacencyMatrix (used by FGPMiner_2 and FGPMiner).
- **AdjacencyMatrix**: n×n byte array. Supports `and()` (element-wise AND for pattern intersection) and `transpose()` (for deriving decreasing from increasing).
- **TriStateMatrix**: Upper-triangular matrix stored as `byte[n*(n-1)/2]` encoding 3-state logic (0=none, 1=forward, 2=backward). `and()` uses a 3×3 lookup table to eliminate branches; `getComplement()` swaps states 1↔2 for O(n²/2) decreasing matrix derivation. Also provides `buildSuccessorCSR()` to construct cache-friendly CSR adjacency for DFS.

### Algorithms (`src/algorithm/`)

All algorithms follow the same DFS + Apriori pruning structure. In `Main.java`, switch via the `AlgoChoice` enum (line 36):

| Algorithm | 1-itemset Support | Matrix Type | Support Evaluator | Key Optimization |
|---|---|---|---|---|
| **SGriteMiner** | Build full matrix + DFS longest path | AdjacencyMatrix | SupportEvaluator | Baseline (no optimizations) |
| **FGPMiner_1** | O(n) hash-dedup `(uniqueVals-1)/(n-1)`; matrix built only if frequent | AdjacencyMatrix | SupportEvaluator | LCSE: delayed matrix construction |
| **FGPMiner_2** | Full matrix (upper-tri only) | TriStateMatrix | SupportEvaluator2 | CTTM: upper-tri 3-state matrix halves storage; O(1) complement |
| **FGPMiner_3** | Same as SGriteMiner | AdjacencyMatrix | SupportEvaluator3 | Heuristic upper-bound pruning before DFS (max out-degree, active nodes, edge count) |
| **FGPMiner** | Same as FGPMiner_1 | TriStateMatrix | SupportEvaluatorFGPM | Full combination: LCSE + CTTM + triple pruning |

FGPMiner_2 and FGPMiner return `List<GradualPattern2>`; the other three return `List<GradualPattern>`.

### Support Evaluation (`src/algorithm/`)
- **SupportEvaluator**: Memoized DFS for longest path in DAG over AdjacencyMatrix `byte[n*n]`. `support = longestPath / (n - 1)`.
- **SupportEvaluator2**: Same algorithm adapted for TriStateMatrix. Builds CSR adjacency from upper-tri data, then runs cache-friendly DFS.
- **SupportEvaluator3**: Extends SupportEvaluator with 3 fast pre-DFS pruning checks (max out-degree < minL, active nodes < minL, total edges < minL*(minL+1)/2). Falls through to full DFS only if bounds pass.
- **SupportEvaluatorFGPM**: Combined approach — single-pass upper-tri scan collects pruning stats AND builds CSR, then applies all three bounds before DFS. Used only by the full FGPMiner.

### IO (`src/io/`)
- **DataLoader**: CSV loading + cleaning (see Data Flow above).
- **ResultWriter**: Writes patterns to text files (currently unused by Main, which redirects stdout instead).

### Utilities (`src/util/`)
- **TimeLogger**: Named-stopwatch system using `System.nanoTime()`. Used to profile matrix AND operations and support evaluation separately. Call `start(name)` / `stop(name)`, then `printReport()` at the end. Timers are cumulative across multiple start/stop cycles.
- **MemoryLogger**: Peak memory tracker. Call `start()` before mining, `check()` periodically during mining, then `printReport()` at the end. Reports peak delta from baseline.

### FGPMiner_2 and FGPMiner use different TimeLogger keys
They append `_v2` to timer names (e.g., `"Matrix_AND_Operation_v2"`, `"Support_Evaluation_v2"`) to allow separate profiling when comparing against the AdjacencyMatrix-based algorithms.

## Dataset Conventions

- Raw CSV files: `dataset/rawData/`
- Cleaned CSV files (auto-generated): `dataset/standardData/`
- Output logs: `output/` with naming convention `{AlgoChoice}_{DatasetName}_supp{minSupp}.txt`
