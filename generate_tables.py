#!/usr/bin/env python3
"""
generate_tables.py  —  One-click result aggregation & CSV table generation
==========================================================================
Scans every .txt result file from the `output/` folder and writes:
  • time_comparison.csv       — Runtime table (Real Datasets)
  • memory_comparison.csv     — Peak Memory table (Real Datasets)
  • candidates_comparison.csv — Candidates table (Real Datasets)
  • scale_comparison.csv      — Scale Test Multi-metric table (Synthetic Data)
"""

import os, re, glob, sys, csv
from collections import defaultdict

# ═══════════════════════════  User Configuration  ═══════════════════════════

OUTPUT_DIR = 'output'
PLOTS_DIR  = 'plots'

# Must match AlgoChoice enum names in Main.java
ALGO_KEYS = ['SGRITE', 'FGPMINER_1', 'FGPMINER_2', 'FGPMiner']

ALGO_STYLE = {
    'SGRITE':     {'label': 'SGrite'},
    'FGPMINER_1': {'label': 'FGPM-lcse'},
    'FGPMINER_2': {'label': 'FGPM-csal'},
    'FGPMiner':   {'label': 'FGPM'},
}

DATASET_LABEL = {
    'air_quality1k':             'Air Quality',
    'eeg_eye_state':             'EEG Eye State',
    'appliances_energy':         'Appliances Energy',
    'breast_cancer':             'Breast Cancer',
    'parkinsons_telemonitoring': 'Parkinsons',
    'page_blocks':               'Page Blocks',
    'gas_sensor':                'Gas Sensor',
}

DATASET_ORDER = [
    'air_quality1k', 'eeg_eye_state', 'appliances_energy',
    'breast_cancer', 'parkinsons_telemonitoring', 'page_blocks', 'gas_sensor',
]

# ═══════════════════════════  File Parsing  ═════════════════════════════════

def _parse_file(path):
    rt = mem = cands = None
    try:
        text = open(path, encoding='utf-8', errors='replace').read()
        m = re.search(r'Total_Algorithm_Time\s*:\s*([\d.]+)\s*ms', text)
        if m: rt = float(m.group(1)) / 1000.0
        m = re.search(r'峰值内存增量\s*:\s*([\d.]+)\s*MB', text)
        if m: mem = float(m.group(1))
        m = re.search(r'候选模式总数\s*:\s*(\d+)', text)
        if m: cands = int(m.group(1))
    except Exception as exc:
        print(f'  [WARN] Cannot parse {path}: {exc}')
    return rt, mem, cands


def collect_results(output_dir):
    results = defaultdict(lambda: defaultdict(dict))
    files = sorted(glob.glob(os.path.join(output_dir, '*.txt')))
    if not files:
        print(f'\n[ERROR] No .txt files found in "{output_dir}".')
        return results

    parsed = 0
    for fpath in files:
        fname = os.path.basename(fpath)
        algo = next((k for k in ALGO_KEYS if fname.startswith(k + '_')), None)
        if algo is None:
            continue
        tail = fname[len(algo) + 1:]
        m = re.search(r'_supp([0-9Ee+.\-]+)\.txt$', tail)
        if not m:
            continue
        supp_str = m.group(1)
        supp     = float(supp_str)
        suffix   = f'_supp{supp_str}.txt'
        dataset  = tail[: -len(suffix)]

        rt, mem, cands = _parse_file(fpath)
        results[dataset][algo][supp] = {'runtime': rt, 'memory': mem, 'candidates': cands}
        parsed += 1

    print(f'  Total files successfully parsed: {parsed}')
    return results


def _ordered_datasets(results):
    present = set(results.keys())
    real_present = {d for d in present if not d.startswith('synthetic')}
    return ([d for d in DATASET_ORDER if d in real_present] +
            sorted(d for d in real_present if d not in DATASET_ORDER))


# ═══════════════════════════  Table Export Helpers  ═════════════════════════

def _make_metric_csv(results, metric, out_path):
    """Generates standard tabular wide-format CSVs for real datasets."""
    datasets = _ordered_datasets(results)
    if not datasets:
        return

    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)

    # Header row using algorithm labels
    headers = ['Dataset', 'minSupp'] + [ALGO_STYLE[a]['label'] for a in ALGO_KEYS]

    with open(out_path, mode='w', newline='', encoding='utf-8-sig') as f:
        writer = csv.writer(f)
        writer.writerow(headers)

        for dataset in datasets:
            display_dataset = DATASET_LABEL.get(dataset, dataset)

            # Find all unique minSupp values for this dataset
            all_supps = sorted({
                s for algo in ALGO_KEYS if algo in results[dataset]
                for s in results[dataset][algo]
            })

            for supp in all_supps:
                # Format minSupp scientific display if tiny
                supp_lbl = f'{supp:.0e}' if supp < 0.01 else f'{supp:g}'
                row = [display_dataset, supp_lbl]

                for algo in ALGO_KEYS:
                    val = results[dataset].get(algo, {}).get(supp, {}).get(metric)
                    row.append(val if val is not None else 'N/A')

                writer.writerow(row)

    print(f'  Saved Table  →  {out_path}')


def _make_scale_csv(results, out_path):
    """Generates combined scale test multi-metric CSV for synthetic datasets."""
    synth_ds = [ds for ds in results.keys() if ds.startswith('synthetic')]
    if not synth_ds:
        print(f'  [WARN] No synthetic datasets found — skipping {out_path}.')
        return

    # Sort logic matching the plotting scale
    def parse_size(name):
        m = re.search(r'_n(\d+)(k?)_', name)
        if m:
            v = int(m.group(1))
            return v * 1000 if m.group(2) == 'k' else v
        return 0

    synth_ds.sort(key=parse_size)
    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)

    headers = ['Size', 'Metric'] + [ALGO_STYLE[a]['label'] for a in ALGO_KEYS]
    metrics_meta = [
        ('runtime', 'Runtime (s)'),
        ('candidates', 'Candidates'),
        ('memory', 'Memory (MB)')
    ]

    with open(out_path, mode='w', newline='', encoding='utf-8-sig') as f:
        writer = csv.writer(f)
        writer.writerow(headers)

        for ds in synth_ds:
            # Extract size label (e.g., 500, 1k, 2k)
            m = re.search(r'_n(\d+k?)_', ds)
            size_lbl = m.group(1) if m else ds

            for metric_key, metric_lbl in metrics_meta:
                row = [size_lbl, metric_lbl]

                for algo in ALGO_KEYS:
                    val = 'N/A'
                    if algo in results[ds]:
                        supps = list(results[ds][algo].keys())
                        if supps:
                            v = results[ds][algo][supps[0]].get(metric_key)
                            if v is not None:
                                val = v
                    row.append(val)

                writer.writerow(row)

    print(f'  Saved Table  →  {out_path}')


# ═══════════════════════════  Entry Point  ══════════════════════════════════

def main():
    print('=' * 65)
    print(f'  Scanning "{OUTPUT_DIR}/" for experiment result data …')
    print('=' * 65)

    results = collect_results(OUTPUT_DIR)

    if not results:
        print('\nNo results found to export. Exiting.')
        sys.exit(1)

    print('\n' + '=' * 65)
    print('  Generating Excel-friendly CSV Data Tables …')
    print('=' * 65)

    # 1. Runtime Table
    _make_metric_csv(
        results, 'runtime',
        os.path.join(PLOTS_DIR, 'time_comparison.csv')
    )
    # 2. Memory Table
    _make_metric_csv(
        results, 'memory',
        os.path.join(PLOTS_DIR, 'memory_comparison.csv')
    )
    # 3. Candidates Table
    _make_metric_csv(
        results, 'candidates',
        os.path.join(PLOTS_DIR, 'candidates_comparison.csv')
    )
    # 4. Scale Test Combined Table
    _make_scale_csv(
        results,
        os.path.join(PLOTS_DIR, 'scale_comparison.csv')
    )

    print('\n  All done. Tables are successfully generated in "' + PLOTS_DIR + '/".')
    print('=' * 65)


if __name__ == '__main__':
    main()