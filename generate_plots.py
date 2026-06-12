#!/usr/bin/env python3
"""
generate_plots.py  —  One-click result aggregation & figure generation
=======================================================================
Scans every .txt result file from the `output/` folder and writes:
  • time_comparison.pdf       — line chart  (Runtime)
  • memory_comparison.pdf     — grouped bar chart  (Peak Memory)
  • candidates_comparison.pdf — grouped bar chart  (Candidates)
  • scale_comparison.pdf      — 1x3 line charts (Scale Test on Synthetic Data)
"""

import os, re, glob, sys
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
import matplotlib.ticker as mticker
import matplotlib.patches as mpatches
import numpy as np
from collections import defaultdict

# ═══════════════════════════  User Configuration  ═══════════════════════════

OUTPUT_DIR = 'output'
PLOTS_DIR  = 'plots'

# Must match AlgoChoice enum names in Main.java (used as filename prefix)
ALGO_KEYS = ['SGRITE', 'FGPMINER_1', 'FGPMINER_2', 'FGPMiner']

ALGO_STYLE = {
    'SGRITE':     {'label': 'SGrite',      'color': '#1f77b4', 'marker': 'o',  'hatch': ''},
    'FGPMINER_1': {'label': 'FGPM-lcse',   'color': '#ff7f0e', 'marker': 's',  'hatch': '//'},
    'FGPMINER_2': {'label': 'FGPM-csal',   'color': '#2ca02c', 'marker': '^',  'hatch': '..'},
    'FGPMiner':   {'label': 'FGPM',        'color': '#d62728', 'marker': 'D',  'hatch': 'xx'},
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
            print(f'  [SKIP] No matching algo prefix: {fname}')
            continue
        tail = fname[len(algo) + 1:]
        m = re.search(r'_supp([0-9Ee+.\-]+)\.txt$', tail)
        if not m:
            print(f'  [SKIP] Cannot locate _suppXXX.txt in: {fname}')
            continue
        supp_str = m.group(1)
        supp     = float(supp_str)
        suffix   = f'_supp{supp_str}.txt'
        dataset  = tail[: -len(suffix)]

        rt, mem, cands = _parse_file(fpath)
        results[dataset][algo][supp] = {'runtime': rt, 'memory': mem, 'candidates': cands}

        rt_s   = f'{rt:.3f} s'   if rt    is not None else 'N/A'
        mem_s  = f'{mem:.2f} MB' if mem   is not None else 'N/A'
        cand_s = str(cands)       if cands is not None else 'N/A'
        print(f'  {algo:12s}  {dataset:32s}  supp={supp:<10}'
              f'  t={rt_s:>12}  mem={mem_s:>12}  cand={cand_s}')
        parsed += 1

    print(f'\n  Total files parsed: {parsed}')
    return results


# ═══════════════════════════  Common helpers  ════════════════════════════════

def _ordered_datasets(results):
    present = set(results.keys())
    # 在通用画图中排除合成数据集，使得前三个 PDF 仅展示真实数据集
    real_present = {d for d in present if not d.startswith('synthetic')}
    return ([d for d in DATASET_ORDER if d in real_present] +
            sorted(d for d in real_present if d not in DATASET_ORDER))


def _apply_rc():
    plt.rcParams.update({
        'font.family':    'DejaVu Sans',
        'font.size':       15,      # 基准字号 ≈1.5×原10pt
        'axes.titlesize':  17,      # 子图标题
        'axes.labelsize':  14,      # 轴标签
        'xtick.labelsize': 12,      # 横坐标刻度
        'ytick.labelsize': 12,      # 纵坐标刻度
        'axes.linewidth':   0.8,
        'grid.linewidth':   0.45,
        'grid.linestyle':  '--',
        'grid.alpha':       0.55,
    })


# ═══════════════════════════  Line chart (Runtime)  ══════════════════════════

def _make_line_pdf(results, metric, y_label, out_path, log_y=False):
    _apply_rc()
    datasets = _ordered_datasets(results)
    n = len(datasets)
    if n == 0:
        return

    NCOLS = 2
    nrows = (n + NCOLS - 1) // NCOLS
    fig, raw_axes = plt.subplots(
        nrows, NCOLS,
        figsize=(7.5 * NCOLS, 6.2 * nrows + 1.0),
        gridspec_kw={'hspace': 0.22, 'wspace': 0.18}
    )
    axes = np.array(raw_axes).reshape(nrows, NCOLS)

    for idx, dataset in enumerate(datasets):
        row, col = divmod(idx, NCOLS)
        ax = axes[row, col]
        title = DATASET_LABEL.get(dataset, dataset)
        ax.set_title(f'({chr(ord("a") + idx)}) {title}')
        ax.set_xlabel('minSupp')
        ax.set_ylabel(y_label)
        if log_y: ax.set_yscale('log')
        ax.grid(True)

        all_x = []
        for algo in ALGO_KEYS:
            if algo not in results[dataset]: continue
            st   = ALGO_STYLE[algo]
            data = results[dataset][algo]
            xs   = sorted(data.keys())
            ys   = [data[s].get(metric) for s in xs]
            pts  = [(x, y) for x, y in zip(xs, ys) if y is not None]
            if not pts: continue
            px, py = zip(*pts)
            all_x.extend(px)
            ax.plot(px, py, label=st['label'], color=st['color'],
                    marker=st['marker'], linestyle='-', linewidth=1.8, markersize=6)

        if all_x:
            if max(all_x) < 0.01:
                ax.xaxis.set_major_formatter(mticker.FuncFormatter(lambda v, _: f'{v:.0e}'))
            else:
                ax.xaxis.set_major_formatter(mticker.FuncFormatter(lambda v, _: f'{v:g}'))
            for lbl in ax.get_xticklabels():
                lbl.set_rotation(0)
                lbl.set_ha('center')

    for idx in range(n, nrows * NCOLS):
        axes[divmod(idx, NCOLS)].set_visible(False)

    legend_handles = [
        plt.Line2D([0], [0], color=ALGO_STYLE[a]['color'], marker=ALGO_STYLE[a]['marker'],
                   linestyle='-', linewidth=1.8, markersize=6, label=ALGO_STYLE[a]['label'])
        for a in ALGO_KEYS
    ]
    fig.legend(handles=legend_handles, loc='lower center', ncol=len(ALGO_KEYS),
               bbox_to_anchor=(0.5, 0.05), fontsize=14, frameon=True,
               edgecolor='#aaaaaa', handlelength=2.0)
    plt.tight_layout(rect=[0, 0.05, 1, 1])
    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    fig.savefig(out_path, format='pdf', bbox_inches='tight')
    plt.close(fig)
    print(f'  Saved  →  {out_path}')


# ═══════════════════════════  Bar chart (Memory / Candidates)  ═══════════════

def _make_bar_pdf(results, metric, y_label, out_path, log_y=False):
    _apply_rc()
    datasets = _ordered_datasets(results)
    n = len(datasets)
    if n == 0:
        return

    NCOLS = 2
    nrows = (n + NCOLS - 1) // NCOLS
    fig, raw_axes = plt.subplots(
        nrows, NCOLS,
        figsize=(7.8 * NCOLS, 6.2 * nrows + 1.0),
        gridspec_kw={'hspace': 0.22, 'wspace': 0.18}
    )
    axes = np.array(raw_axes).reshape(nrows, NCOLS)

    n_algos   = len(ALGO_KEYS)
    bar_w     = 0.8 / n_algos
    offsets   = np.linspace(-(n_algos - 1) / 2, (n_algos - 1) / 2, n_algos) * bar_w

    for idx, dataset in enumerate(datasets):
        row, col = divmod(idx, NCOLS)
        ax = axes[row, col]
        title = DATASET_LABEL.get(dataset, dataset)
        ax.set_title(f'({chr(ord("a") + idx)}) {title}')
        ax.set_ylabel(y_label)
        if log_y: ax.set_yscale('log')
        ax.grid(True, axis='y')
        ax.set_axisbelow(True)

        all_supps = sorted({
            s for algo in ALGO_KEYS if algo in results[dataset]
            for s in results[dataset][algo]
        })
        if not all_supps:
            ax.set_visible(False)
            continue

        x_pos = np.arange(len(all_supps))

        for ai, algo in enumerate(ALGO_KEYS):
            if algo not in results[dataset]: continue
            st   = ALGO_STYLE[algo]
            data = results[dataset][algo]
            vals = [data.get(s, {}).get(metric) for s in all_supps]
            bar_heights = [v if v is not None else 0.0 for v in vals]
            ax.bar(x_pos + offsets[ai], bar_heights, width=bar_w * 0.92,
                   color=st['color'], hatch=st['hatch'], label=st['label'], linewidth=0.5)

        if max(all_supps) < 0.01:
            tick_labels = [f'{s:.0e}' for s in all_supps]
        else:
            tick_labels = [f'{s:g}' for s in all_supps]
        ax.set_xticks(x_pos)
        ax.set_xticklabels(tick_labels, rotation=0, ha='center', fontsize=11)
        ax.set_xlabel('minSupp')
        ax.margins(x=0.04)

    for idx in range(n, nrows * NCOLS):
        row, col = divmod(idx, NCOLS)
        axes[row, col].set_visible(False)

    legend_handles = [
        mpatches.Patch(color=ALGO_STYLE[a]['color'], hatch=ALGO_STYLE[a]['hatch'], label=ALGO_STYLE[a]['label'])
        for a in ALGO_KEYS
    ]
    fig.legend(handles=legend_handles, loc='lower center', ncol=len(ALGO_KEYS),
               bbox_to_anchor=(0.5, 0.05), fontsize=14, frameon=True,
               edgecolor='#aaaaaa', handlelength=1.8)
    plt.tight_layout(rect=[0, 0.05, 1, 1])
    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    fig.savefig(out_path, format='pdf', bbox_inches='tight')
    plt.close(fig)
    print(f'  Saved  →  {out_path}')


# ═══════════════════════════  Scale Test (1x3 Line Chart)  ═══════════════════

def _make_scale_pdf(results, out_path):
    _apply_rc()

    # 筛选合成数据集
    synth_ds = [ds for ds in results.keys() if ds.startswith('synthetic')]
    if not synth_ds:
        print(f'  [WARN] No synthetic datasets found — skipping {out_path}.')
        return

    # 提取数据集中的规模大小进行排序，例如 synthetic_n500_m20 提取出 500
    def parse_size(name):
        m = re.search(r'_n(\d+)(k?)_', name)
        if m:
            v = int(m.group(1))
            return v * 1000 if m.group(2) == 'k' else v
        return 0

    synth_ds.sort(key=parse_size)

    # 提取并格式化横轴标签，例如：'500', '1k', '2k' 等
    x_labels = []
    for ds in synth_ds:
        m = re.search(r'_n(\d+k?)_', ds)
        x_labels.append(m.group(1) if m else ds)

    # 1行3列水平排布（高度略增至 5.4，给下沉的图例留一点呼吸空间）
    fig, axes = plt.subplots(1, 3, figsize=(16, 4.4), gridspec_kw={'wspace': 0.28})

    metrics = [
        ('runtime', '(a) RunTime', 'Runtime (s)', False),
        ('candidates', '(b) GeneratedCandidates', 'Candidates', True),
        ('memory', '(c) MemoryUsage', 'Memory (MB)', False)
    ]

    for ax_idx, (metric_key, title, ylabel, is_log) in enumerate(metrics):
        ax = axes[ax_idx]
        ax.set_title(title)
        ax.set_xlabel('size')
        ax.set_ylabel(ylabel)
        if is_log:
            ax.set_yscale('log')
        ax.grid(True)

        x_pos = np.arange(len(synth_ds))

        for algo in ALGO_KEYS:
            st = ALGO_STYLE[algo]
            ys = []
            valid_plot = False

            for ds in synth_ds:
                if algo in results[ds]:
                    # 规模测试通常固定 support (例如 0.03)，我们直接取解析出的第一个 supp 的值
                    supps = list(results[ds][algo].keys())
                    if supps:
                        val = results[ds][algo][supps[0]].get(metric_key)
                        ys.append(val)
                        if val is not None:
                            valid_plot = True
                        continue
                ys.append(None)

            if valid_plot:
                # 填充 np.nan 以防有断点也能被 matplotlib 妥善处理
                ys_clean = [y if y is not None else np.nan for y in ys]
                ax.plot(x_pos, ys_clean, label=st['label'], color=st['color'],
                        marker=st['marker'], linestyle='-', linewidth=1.8, markersize=7)

        ax.set_xticks(x_pos)
        ax.set_xticklabels(x_labels)

    # 底部图例 —— 锚点 y 设为 -0.06，整体下沉避开横坐标数字
    legend_handles = [
        plt.Line2D([0], [0], color=ALGO_STYLE[a]['color'], marker=ALGO_STYLE[a]['marker'],
                   linestyle='-', linewidth=1.8, markersize=7, label=ALGO_STYLE[a]['label'])
        for a in ALGO_KEYS
    ]
    fig.legend(handles=legend_handles, loc='lower center', ncol=len(ALGO_KEYS),
               bbox_to_anchor=(0.5, -0.11), fontsize=14, frameon=True,
               edgecolor='#aaaaaa', handlelength=2.0)

    # 底部留白收小到 0.06（图例已沉到画面外，不需要在 figure 内部留 0.1 的大缝）
    plt.tight_layout(rect=[0, 0.06, 1, 1])
    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    fig.savefig(out_path, format='pdf', bbox_inches='tight')
    plt.close(fig)
    print(f'  Saved  →  {out_path}')



# ═══════════════════════════  Entry Point  ══════════════════════════════════

def main():
    print('=' * 65)
    print(f'  Scanning "{OUTPUT_DIR}/" for experiment result files …')
    print('=' * 65)

    results = collect_results(OUTPUT_DIR)

    if not results:
        print('\nNo results to plot. Exiting.')
        sys.exit(1)

    print(f'\n  Datasets found: {sorted(results.keys())}')
    print('\n' + '=' * 65)
    print('  Generating figures …')
    print('=' * 65)

    _make_line_pdf(
        results, 'runtime', 'Runtime (s)',
        os.path.join(PLOTS_DIR, 'time_comparison.pdf'),
    )
    _make_bar_pdf(
        results, 'memory', 'Memory (MB)',
        os.path.join(PLOTS_DIR, 'memory_comparison.pdf'),
    )
    _make_bar_pdf(
        results, 'candidates', 'Candidates',
        os.path.join(PLOTS_DIR, 'candidates_comparison.pdf'),
        log_y=True,
    )

    # === 新增：规模测试合成数据三连图 ===
    _make_scale_pdf(
        results,
        os.path.join(PLOTS_DIR, 'scale_comparison.pdf')
    )

    print('\n  All done.  PDFs are in the "' + PLOTS_DIR + '/" folder.')
    print('=' * 65)


if __name__ == '__main__':
    main()