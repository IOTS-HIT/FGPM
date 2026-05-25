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
2. A mining algorithm is invoked with `miner.mine(dataset, minSupp)`, returning `List<GradualPattern>`, `List<GradualPattern2>`, or `List<GradualPattern3>`.
3. Results are printed to stdout (redirected to `output/` files by `Main`).

### Core Domain Model (`src/core/`)

Three pattern classes, one per algorithm family:

- **GradualPattern**: Used by SGriteMiner and FGPMiner_1. Carries an `AdjacencyMatrix` (dense n×n byte array) plus a `double support`. Has an `outDegrees` field that is declared but never populated or read by any algorithm.
- **GradualPattern2**: Used by FGPMiner_2. Carries a sparse `int[][] adjList` instead of a dense matrix — `adjList[u]` stores the outgoing edge targets for node u.
- **GradualPattern3**: Used by FGPMiner (final version). Structurally identical to GradualPattern2 (sparse `int[][] adjList` + support). Separate type to distinguish algorithm output.

Supporting types:

- **Variation**: Enum — `INCREASING(+)` or `DECREASING(-)`. Provides `getComplement()` to flip between the two.
- **GradualItem**: An attribute index + name + Variation (e.g., "Age+"). Comparable (lexicographic by attribute index, then `+` before `-`).
- **Dataset**: Simple data container — `double[][] data` and `String[] attributeNames`.

Matrix types:

- **AdjacencyMatrix**: Dense n×n byte array. `flat[i*n + j] == 1` means edge i→j. Supports `and()` (element-wise AND, O(n²)) and `transpose()` (to derive decreasing matrix from increasing). Used by SGriteMiner and FGPMiner_1.

### Algorithms (`src/algorithm/`)

Four algorithms representing progressive optimization stages. In `Main.java`, switch via the `AlgoChoice` enum:

| Algorithm | 1-itemset Support | Data Structure | Support Evaluator | Key Optimization |
|---|---|---|---|---|
| **SGriteMiner** | O(n²) build full matrix + DFS | AdjacencyMatrix (n×n) | SupportEvaluator | Baseline (no optimizations) |
| **FGPMiner_1** | O(n) hash-dedup `(uniqueVals-1)/(n-1)`; matrix built only if frequent | AdjacencyMatrix (n×n) | SupportEvaluator | LCSE: skip matrix build for infrequent 1-itemsets |
| **FGPMiner_2** | Build sparse adjList + DFS | int[][] sparse adjList | SupportEvaluator2 | Sparse adjacency: no dense matrices, edge filtering via O(E_parent) scan |
| **FGPMiner** | O(n) hash-dedup (LCSE) + lazy sparse adjList | int[][] sparse adjList | SupportEvaluator3 | Full combination: LCSE + sparse adjList + triple pruning |

All algorithms follow the same DFS + Apriori candidate generation structure:
1. Mine frequent 1-itemsets (positive/INCREASING only; negative patterns derived via complement).
2. DFS-extend: for each frequent prefix, try appending one more attribute (both + and - variants).
3. Candidate filtering: intersect the prefix's adjacency with the new item's adjacency, then evaluate support.

SGriteMiner and FGPMiner_1 return `List<GradualPattern>`. FGPMiner_2 returns `List<GradualPattern2>`. FGPMiner returns `List<GradualPattern3>`.

### Support Evaluation (`src/algorithm/`)

All evaluators use memoized DFS to find the longest path in a DAG. `support = longestPath / (n - 1)`.

- **SupportEvaluator**: Operates on `AdjacencyMatrix` (dense byte[n×n]). Scans `flat[u*n .. u*n+n-1]` per node for outgoing edges. Used by SGriteMiner and FGPMiner_1.
- **SupportEvaluator2**: Operates on sparse `int[][] adjList`. Iterates `adjList[u]` directly — only touches existing edges. Used by FGPMiner_2.
- **SupportEvaluator3**: Operates on sparse `int[][] adjList` (GradualPattern3). Same algorithm as SupportEvaluator2. Used by FGPMiner. The actual pruning (max out-degree, active nodes, edge count) happens in `FGPMiner.processCandidate()` before calling this evaluator.

### IO (`src/io/`)
- **DataLoader**: CSV loading + cleaning (see Data Flow above).
- **ResultWriter**: Writes `List<GradualPattern>` to text files. Only supports the base GradualPattern type. Currently unused by Main, which redirects stdout instead.

### Utilities (`src/util/`)
- **TimeLogger**: Named-stopwatch system using `System.nanoTime()`. Call `start(name)` / `stop(name)` for cumulative timing, then `printReport()` at the end. Each algorithm uses different timer keys:
  - SGriteMiner / FGPMiner_1: `"Matrix_AND_Operation"`, `"Support_Evaluation"`
  - FGPMiner_2: `"Edge_Filtering_No_Matrix"`, `"Support_Evaluation_v2"`
  - FGPMiner: `"Edge_Filtering_And_Bounds"`, `"Support_Evaluation"`
- **MemoryLogger**: Peak memory tracker. Call `start()` before mining, `check()` periodically during mining, then `printReport()` at the end. Reports peak delta from baseline in MB.

## Dataset Conventions

- Raw CSV files: `dataset/rawData/`
- Cleaned CSV files (auto-generated): `dataset/standardData/`
- Output logs: `output/` with naming convention `{AlgoChoice}_{DatasetName}_supp{minSupp}.txt`
