"""Tkinter + Matplotlib 中文答辩界面；算法仅在用户主动操作时运行。"""
from __future__ import annotations

from pathlib import Path
import threading
import tkinter as tk
from tkinter import messagebox, ttk
from tkinter import font as tkfont

from matplotlib.backends.backend_tkagg import FigureCanvasTkAgg, NavigationToolbar2Tk

from .benchmark import comparison_rows, export_bundle, export_scale_bundle, result_to_dict, run_scale_experiment, write_csv, write_json
from .datasets import get_dataset
from .runner import ALGORITHMS, ALGORITHM_LABELS, HARDCODED_PARAMETERS, matrix_text, prepare_scenario, run_algorithm, run_comparison, search_shortest_path
from .visualization import make_comparison_figure, make_convergence_figure, make_network_figure, make_scale_figure

OUTPUT_DIR = Path(__file__).resolve().parent / "output"


class DemoApp:
    def __init__(self, root: tk.Tk):
        self.root = root
        self.root.title("快递配送算法设计与分析 · 独立答辩演示")
        self.root.geometry("1420x900")
        self.root.minsize(1120, 720)
        self.results = {}
        self.compare_scenario = None
        self.prepared = None
        self.search_scenario = get_dataset("A")
        self.search_result = None
        self.scale_experiment = None
        self._scale_running = False
        self._configure_style()
        self._build_variables()
        self._build_header()
        self.notebook = ttk.Notebook(root)
        self.notebook.pack(fill="both", expand=True, padx=10, pady=(0, 6))
        self._build_search_tab()
        self._build_optimize_tab()
        self._build_compare_tab()
        self._build_analysis_tab()
        self._build_statusbar()
        self._load_search_dataset()

    def _configure_style(self):
        families = set(tkfont.families())
        selected = next((x for x in ["Noto Sans CJK SC", "Microsoft YaHei UI", "WenQuanYi Micro Hei", "SimHei"] if x in families), "DejaVu Sans")
        self.ui_font = (selected, 10)
        self.title_font = (selected, 17, "bold")
        self.mono_font = ("Noto Sans Mono CJK SC" if "Noto Sans Mono CJK SC" in families else "DejaVu Sans Mono", 9)
        self.root.option_add("*Font", self.ui_font)
        style = ttk.Style(self.root)
        if "clam" in style.theme_names():
            style.theme_use("clam")
        style.configure("TFrame", background="#f8fafc")
        style.configure("TLabel", background="#f8fafc", foreground="#0f172a")
        style.configure("Title.TLabel", font=self.title_font, foreground="#1e3a8a")
        style.configure("Hint.TLabel", foreground="#475569")
        style.configure("TButton", padding=(10, 5))
        style.configure("Primary.TButton", foreground="#1d4ed8", font=(selected, 10, "bold"))
        style.configure("TNotebook.Tab", padding=(14, 8))
        style.configure("Treeview", rowheight=26, fieldbackground="white", background="white")
        style.configure("Treeview.Heading", font=(selected, 9, "bold"))

    def _build_variables(self):
        self.search_dataset_var = tk.StringVar(value="A")
        self.start_var = tk.StringVar(); self.end_var = tk.StringVar()
        self.search_algorithm_var = tk.StringVar(value="dijkstra")
        self.search_speed_var = tk.StringVar(value="0.5")
        self.edge_var = tk.StringVar()
        self.algorithm_var = tk.StringVar(value="GA")
        self.capacity_var = tk.StringVar(value="70")
        self.speed_var = tk.StringVar(value="0.5")
        self.generations_var = tk.StringVar(value="60")
        self.iterations_var = tk.StringVar(value="200")
        self.prediction_var = tk.BooleanVar(value=False)
        self.compare_dataset_var = tk.StringVar(value="B")
        self.compare_n_var = tk.StringVar(value="20")
        self.repeats_var = tk.StringVar(value="3")
        self.scale_vars = {n: tk.BooleanVar(value=n in (10, 20)) for n in (10, 20, 30, 50)}
        self.status_var = tk.StringVar(value="就绪：无需启动任何外部服务")

    def _build_header(self):
        frame = ttk.Frame(self.root, padding=(14, 10, 14, 6)); frame.pack(fill="x")
        ttk.Label(frame, text="快递配送路径规划：算法过程与实验分析", style="Title.TLabel").pack(side="left")
        ttk.Label(frame, text="直接复用 app 现有算法 · 无 FastAPI / 数据库 / 网络服务", style="Hint.TLabel").pack(side="right", pady=(7, 0))

    def _build_statusbar(self):
        ttk.Label(self.root, textvariable=self.status_var, style="Hint.TLabel", padding=(14, 4)).pack(fill="x", side="bottom")

    def _new_tab(self, text):
        tab = ttk.Frame(self.notebook); self.notebook.add(tab, text=text)
        return tab

    def _controls(self, parent):
        frame = ttk.Frame(parent, padding=(8, 6)); frame.pack(fill="x")
        return frame

    def _paned(self, parent, left_weight=3, right_weight=2):
        paned = ttk.PanedWindow(parent, orient="horizontal"); paned.pack(fill="both", expand=True, padx=8, pady=(0, 8))
        left = ttk.Frame(paned); right = ttk.Frame(paned, width=390)
        paned.add(left, weight=left_weight); paned.add(right, weight=right_weight)
        return left, right

    def _make_canvas(self, parent, figure=None):
        figure = figure or make_network_figure(self.search_scenario)
        canvas = FigureCanvasTkAgg(figure, master=parent)
        widget = canvas.get_tk_widget(); widget.configure(background="white"); widget.pack(fill="both", expand=True)
        toolbar = NavigationToolbar2Tk(canvas, parent, pack_toolbar=False); toolbar.update(); toolbar.pack(fill="x")
        return canvas

    def _set_figure(self, canvas, figure):
        canvas.figure = figure; canvas.draw(); canvas.get_tk_widget().update_idletasks()

    def _make_text(self, parent, width=46):
        text = tk.Text(parent, wrap="word", width=width, font=self.ui_font, background="white", foreground="#0f172a",
                       relief="solid", bd=1, padx=10, pady=10, spacing1=2, spacing3=2)
        text.pack(fill="both", expand=True); text.configure(state="disabled")
        return text

    def _set_text(self, widget, content):
        widget.configure(state="normal"); widget.delete("1.0", "end"); widget.insert("1.0", content); widget.configure(state="disabled")

    def _build_search_tab(self):
        tab = self._new_tab("1  路网与最短路径")
        c = self._controls(tab)
        ttk.Label(c, text="数据集").grid(row=0, column=0, sticky="w")
        combo = ttk.Combobox(c, textvariable=self.search_dataset_var, values=["A", "B"], state="readonly", width=4)
        combo.grid(row=0, column=1, padx=(4, 8)); combo.bind("<<ComboboxSelected>>", lambda _e: self._load_search_dataset())
        ttk.Label(c, text="A=课堂手算，B=多趟配送", style="Hint.TLabel").grid(row=0, column=2, padx=(0, 12))
        ttk.Label(c, text="起点").grid(row=0, column=3)
        self.start_combo = ttk.Combobox(c, textvariable=self.start_var, state="readonly", width=7); self.start_combo.grid(row=0, column=4, padx=4)
        ttk.Label(c, text="终点").grid(row=0, column=5)
        self.end_combo = ttk.Combobox(c, textvariable=self.end_var, state="readonly", width=7); self.end_combo.grid(row=0, column=6, padx=4)
        ttk.Label(c, text="算法").grid(row=0, column=7)
        ttk.Combobox(c, textvariable=self.search_algorithm_var, values=["dijkstra", "astar"], state="readonly", width=9).grid(row=0, column=8, padx=4)
        ttk.Label(c, text="车速km/min").grid(row=0, column=9)
        ttk.Entry(c, textvariable=self.search_speed_var, width=6).grid(row=0, column=10, padx=4)
        ttk.Button(c, text="执行最短路径", style="Primary.TButton", command=self._run_search).grid(row=0, column=11, padx=5)
        ttk.Button(c, text="显示原图", command=self._show_raw_graph).grid(row=0, column=12, padx=5)
        c2 = self._controls(tab)
        ttk.Label(c2, text="内存封路（不写数据库）").pack(side="left")
        self.edge_combo = ttk.Combobox(c2, textvariable=self.edge_var, state="readonly", width=18); self.edge_combo.pack(side="left", padx=5)
        ttk.Button(c2, text="封闭/恢复所选道路", command=self._toggle_edge).pack(side="left", padx=5)
        for label, kind in [("距离矩阵", "distance"), ("时间矩阵", "time"), ("路径矩阵", "path")]:
            ttk.Button(c2, text=label, command=lambda k=kind: self._show_matrix(k)).pack(side="left", padx=4)
        left, right = self._paned(tab)
        self.search_canvas = self._make_canvas(left); self.search_text = self._make_text(right)

    def _build_optimize_tab(self):
        tab = self._new_tab("2  配送任务优化")
        c = self._controls(tab)
        ttk.Label(c, text="固定数据集B：8个卸货任务+1个零需求中转站", style="Hint.TLabel").grid(row=0, column=0, columnspan=4, sticky="w", padx=(0, 12))
        ttk.Label(c, text="算法").grid(row=0, column=4)
        ttk.Combobox(c, textvariable=self.algorithm_var, values=list(ALGORITHMS), state="readonly", width=9).grid(row=0, column=5, padx=4)
        ttk.Label(c, text="载重kg").grid(row=0, column=6)
        ttk.Entry(c, textvariable=self.capacity_var, width=6).grid(row=0, column=7, padx=4)
        ttk.Label(c, text="车速").grid(row=0, column=8)
        ttk.Entry(c, textvariable=self.speed_var, width=6).grid(row=0, column=9, padx=4)
        ttk.Label(c, text="GA代数").grid(row=0, column=10)
        ttk.Entry(c, textvariable=self.generations_var, width=6).grid(row=0, column=11, padx=4)
        ttk.Label(c, text="SA次数").grid(row=0, column=12)
        ttk.Entry(c, textvariable=self.iterations_var, width=6).grid(row=0, column=13, padx=4)
        ttk.Checkbutton(c, text="开启路况预测", variable=self.prediction_var).grid(row=0, column=14, padx=4)
        ttk.Button(c, text="运行所选算法", style="Primary.TButton", command=self._run_selected).grid(row=0, column=15, padx=4)
        ttk.Button(c, text="一键运行全部算法", command=self._run_all).grid(row=0, column=16, padx=4)
        ttk.Button(c, text="导出答辩材料", command=self._export_all).grid(row=0, column=17, padx=4)
        c2 = self._controls(tab)
        fixed = "；".join(f"{k}={v}" for k, v in HARDCODED_PARAMETERS.items())
        ttk.Label(c2, text="原算法固定参数：" + fixed, style="Hint.TLabel").pack(side="left")
        left, right = self._paned(tab)
        self.optimize_canvas = self._make_canvas(left, make_network_figure(get_dataset("B")))
        self.optimize_text = self._make_text(right)

    def _build_compare_tab(self):
        tab = self._new_tab("3  算法对比实验")
        c = self._controls(tab)
        ttk.Label(c, text="数据集").pack(side="left")
        ttk.Combobox(c, textvariable=self.compare_dataset_var, values=["B", "C"], state="readonly", width=4).pack(side="left", padx=4)
        ttk.Label(c, text="C规模").pack(side="left")
        ttk.Combobox(c, textvariable=self.compare_n_var, values=[10, 20, 30, 50], state="readonly", width=5).pack(side="left", padx=4)
        ttk.Label(c, text="与第2页共用载重、车速、GA/SA参数；预测默认关闭，公共矩阵只计算一次", style="Hint.TLabel").pack(side="left", padx=12)
        ttk.Button(c, text="按当前参数运行三种算法", style="Primary.TButton", command=self._run_compare).pack(side="left", padx=5)
        ttk.Button(c, text="导出当前对比CSV", command=self._export_comparison_csv).pack(side="left", padx=5)
        left, right = self._paned(tab)
        self.compare_canvas = self._make_canvas(left, make_network_figure(get_dataset("B")))
        columns = ("algorithm", "distance", "time", "penalty", "cost", "solve", "trips", "improvement")
        self.compare_tree = ttk.Treeview(right, columns=columns, show="headings", height=10)
        headings = ["算法", "距离km", "时间min", "惩罚", "综合代价", "求解ms", "趟次", "改善率%"]
        for col, heading in zip(columns, headings):
            self.compare_tree.heading(col, text=heading); self.compare_tree.column(col, width=76, anchor="center", stretch=True)
        self.compare_tree.pack(fill="x", expand=False)
        self.compare_text = self._make_text(right, width=42)

    def _build_analysis_tab(self):
        tab = self._new_tab("4  收敛曲线与性能分析")
        nested = ttk.Notebook(tab); nested.pack(fill="both", expand=True)
        convergence = ttk.Frame(nested); scale = ttk.Frame(nested)
        nested.add(convergence, text="GA / SA 历史最优收敛曲线"); nested.add(scale, text="10 / 20 / 30 / 50 规模实验")
        c = self._controls(convergence)
        ttk.Label(c, text="曲线直接来自 convergence_history；GA与SA分别绘制，横坐标计算预算不同", style="Hint.TLabel").pack(side="left")
        ttk.Button(c, text="生成/更新收敛曲线", command=self._show_convergence).pack(side="left", padx=8)
        self.convergence_canvas = self._make_canvas(convergence, make_network_figure(get_dataset("B")))
        sc = self._controls(scale)
        ttk.Label(sc, text="规模").pack(side="left")
        for n, var in self.scale_vars.items():
            ttk.Checkbutton(sc, text=str(n), variable=var).pack(side="left", padx=3)
        ttk.Label(sc, text="每组次数").pack(side="left", padx=(12, 2))
        ttk.Spinbox(sc, textvariable=self.repeats_var, from_=1, to=5, width=4).pack(side="left")
        ttk.Label(sc, text="固定seed，重复仅测时间波动", style="Hint.TLabel").pack(side="left", padx=10)
        self.scale_button = ttk.Button(sc, text="运行规模实验", style="Primary.TButton", command=self._run_scale); self.scale_button.pack(side="left", padx=5)
        ttk.Button(sc, text="导出规模实验", command=self._export_scale).pack(side="left", padx=5)
        left, right = self._paned(scale)
        self.scale_canvas = self._make_canvas(left, make_network_figure(get_dataset("C", 10)))
        self.scale_text = self._make_text(right); self._set_text(self.scale_text, self._complexity_text())

    def _load_search_dataset(self):
        self.search_scenario = get_dataset(self.search_dataset_var.get())
        names = [n.site_no for n in self.search_scenario.nodes]
        self.start_combo.configure(values=names); self.end_combo.configure(values=names)
        self.start_var.set(self.search_scenario.center_no); self.end_var.set("D" if self.search_scenario.key == "A" else "B2")
        edges = [f"{e.from_no} ↔ {e.to_no}" for e in self.search_scenario.edges]
        self.edge_combo.configure(values=edges)
        if edges: self.edge_var.set(edges[0])
        self.search_result = None
        self._set_figure(self.search_canvas, make_network_figure(self.search_scenario, title=self.search_scenario.title))
        self._set_text(self.search_text, self.search_scenario.description + "\n\n" + self._scenario_summary(self.search_scenario))
        self.status_var.set("已加载路网；点击“执行最短路径”开始计算")

    def _scenario_summary(self, scenario):
        return (f"顶点数：{len(scenario.nodes)}\n道路数：{len(scenario.edges)}\n有效配送任务：{len(scenario.delivery_nos)}\n"
                f"默认容量：{scenario.default_capacity}kg\n数据类型：{'固定种子模拟数据' if scenario.seed else '固定内置数据'}")

    def _run_search(self):
        try:
            self.search_result = search_shortest_path(self.search_scenario, self.start_var.get(), self.end_var.get(), float(self.search_speed_var.get()), self.search_algorithm_var.get())
        except Exception as exc:
            messagebox.showerror("最短路径无法执行", str(exc), parent=self.root); return
        r = self.search_result
        title = f"{self.search_algorithm_var.get()}：{' → '.join(r['path']) if r['reachable'] else '不可达'}"
        self._set_figure(self.search_canvas, make_network_figure(self.search_scenario, path=r["path"], title=title))
        if r["reachable"]:
            lines = ["✅ 搜索完成", f"算法：{r['algorithm']}", f"路径：{' → '.join(r['path'])}", f"总距离：{r['distance']:.3f} km",
                     f"预计耗时：{r['time_min']:.2f} min", f"求解耗时：{r['elapsed_ms']:.4f} ms（不含建图与绘图）", "", "分段道路："]
            lines.extend(f"{s.from_no} → {s.to_no}：{s.distance:g}km / {s.time_min:g}min" for s in r["segments"])
        else:
            lines = ["⚠ 起点与终点在当前通车路网中不可达", "请恢复道路或选择其他起终点。"]
        summary = r["summary"]
        lines.extend(["", f"图连通：{summary.connected}；通车：{summary.open_edge_count}；封路：{summary.closed_edge_count}",
                      f"不可达站点：{'、'.join(summary.unreachable_sites) or '无'}"])
        self._set_text(self.search_text, "\n".join(lines)); self.status_var.set("最短路径计算完成")

    def _show_raw_graph(self):
        self._set_figure(self.search_canvas, make_network_figure(self.search_scenario, title=self.search_scenario.title))

    def _toggle_edge(self):
        selected = self.edge_var.get()
        for edge in self.search_scenario.edges:
            if f"{edge.from_no} ↔ {edge.to_no}" == selected:
                edge.status = 0 if edge.status == 1 else 1
                self.status_var.set(f"{selected} 已{'封闭' if edge.status == 0 else '恢复'}；仅修改内存副本")
                break
        self._run_search()

    def _show_matrix(self, kind):
        try:
            prepared = prepare_scenario(self.search_scenario, speed=float(self.search_speed_var.get()), enable_prediction=False)
            content = matrix_text(prepared, kind)
        except Exception as exc:
            messagebox.showerror("矩阵生成失败", str(exc), parent=self.root); return
        window = tk.Toplevel(self.root); window.title({"distance": "距离矩阵", "time": "时间矩阵", "path": "路径矩阵"}[kind]); window.geometry("1000x720")
        text = tk.Text(window, wrap="none", font=self.mono_font, background="white", foreground="black")
        yscroll = ttk.Scrollbar(window, orient="vertical", command=text.yview); xscroll = ttk.Scrollbar(window, orient="horizontal", command=text.xview)
        text.configure(yscrollcommand=yscroll.set, xscrollcommand=xscroll.set)
        text.pack(side="left", fill="both", expand=True); yscroll.pack(side="right", fill="y"); xscroll.pack(side="bottom", fill="x")
        text.insert("1.0", content); text.configure(state="disabled")

    def _params(self):
        return {"capacity": float(self.capacity_var.get()), "speed": float(self.speed_var.get()),
                "generations": int(self.generations_var.get()), "iterations": int(self.iterations_var.get())}

    def _run_selected(self):
        try:
            scenario = get_dataset("B")
            prepared = prepare_scenario(scenario, speed=float(self.speed_var.get()), enable_prediction=self.prediction_var.get())
            result = run_algorithm(prepared, self.algorithm_var.get(), **self._params())
        except Exception as exc:
            messagebox.showerror("配送优化无法执行", str(exc), parent=self.root); return
        self.results[self.algorithm_var.get()] = result; self.compare_scenario = scenario; self.prepared = prepared; self._show_result(result)

    def _run_all(self):
        try:
            scenario = get_dataset("B")
            prepared = prepare_scenario(scenario, speed=float(self.speed_var.get()), enable_prediction=self.prediction_var.get())
            self.results = run_comparison(prepared, **self._params()); self.compare_scenario, self.prepared = scenario, prepared
        except Exception as exc:
            messagebox.showerror("算法对比无法执行", str(exc), parent=self.root); return
        self._show_result(self.results[self.algorithm_var.get()]); self._update_comparison_views(); self.status_var.set("三种算法已按相同输入完成计算")

    def _show_result(self, result):
        self._set_figure(self.optimize_canvas, make_network_figure(self.compare_scenario, result=result, title=f"{ALGORITHM_LABELS[result.algorithm]} 配送路线"))
        self._set_text(self.optimize_text, self._format_result(result))

    def _format_result(self, r):
        improvement = f"{r.improvement_vs_greedy:.2f}%" if r.improvement_vs_greedy is not None else "—"
        lines = [f"算法：{ALGORITHM_LABELS[r.algorithm]}", f"访问顺序：{' → '.join(r.best_order)}", "",
                 f"总距离：{r.total_distance:.3f} km", f"配送时间：{r.total_time_min:.2f} min", f"规则惩罚：{r.penalty:.2f}",
                 f"综合代价：{r.fitness_cost:.2f}", f"硬约束可行：{r.feasible}", f"相对贪心改善率：{improvement}",
                 f"求解耗时：{r.solve_time_ms:.3f} ms", f"求解+最终解码：{r.full_time_ms:.3f} ms",
                 f"公共矩阵预计算：{r.prepare_ms:.3f} ms", f"路况系数：{r.traffic_factor}", ""]
        for route in r.routes:
            lines.extend([f"{route.vehicle_id}｜载重 {route.total_load:g}/{r.capacity:g}kg｜{route.total_distance:.3f}km｜{route.total_time_min:.2f}min",
                          "  卸货顺序：" + " → ".join(route.stop_sequence), "  完整路径：" + " → ".join(route.full_path)])
            transit = [x for x in route.full_path if x not in route.stop_sequence]
            lines.append("  仅途经：" + ("、".join(transit) if transit else "无"))
        if r.violations:
            lines.extend(["", "规则明细："] + [f"- {v['severity']}｜{v['message']}｜罚{v['penalty']:g}" for v in r.violations])
        return "\n".join(lines)

    def _run_compare(self):
        try:
            scenario = get_dataset(self.compare_dataset_var.get(), int(self.compare_n_var.get()))
            prepared = prepare_scenario(scenario, speed=float(self.speed_var.get()), enable_prediction=self.prediction_var.get())
            self.results = run_comparison(prepared, **self._params()); self.compare_scenario, self.prepared = scenario, prepared
        except Exception as exc:
            messagebox.showerror("算法对比无法执行", str(exc), parent=self.root); return
        self._update_comparison_views(); self._show_result(self.results[self.algorithm_var.get()]); self.status_var.set("对比实验完成：计时不含绘图与界面渲染")

    def _update_comparison_views(self):
        if not self.results: return
        for item in self.compare_tree.get_children(): self.compare_tree.delete(item)
        for alg, r in self.results.items():
            self.compare_tree.insert("", "end", values=(alg, f"{r.total_distance:.3f}", f"{r.total_time_min:.2f}", f"{r.penalty:.2f}",
                                                         f"{r.fitness_cost:.2f}", f"{r.solve_time_ms:.3f}", r.trip_count,
                                                         "—" if r.improvement_vs_greedy is None else f"{r.improvement_vs_greedy:.2f}"))
        self._set_figure(self.compare_canvas, make_comparison_figure(self.results))
        note = (f"公共矩阵预计算：{self.prepared.prepare_ms:.3f} ms（三算法共享，不计入各自求解耗时）\n"
                "求解耗时：直接solve_*调用；完整求解与解码另加最终decode_and_evaluate和规则复算。\n"
                "改善率=(GreedyCost-当前Cost)/GreedyCost×100%；基准为0时显示—。\n所有结果来自真实算法运行，结果相同也会原样保留。")
        self._set_text(self.compare_text, note)

    def _show_convergence(self):
        if len(self.results) < len(ALGORITHMS): self._run_all()
        if self.results:
            self._set_figure(self.convergence_canvas, make_convergence_figure(self.results)); self.status_var.set("收敛曲线已更新：使用算法返回的原始history")

    def _run_scale(self):
        sizes = [n for n, var in self.scale_vars.items() if var.get()]
        if not sizes:
            messagebox.showwarning("未选择规模", "请至少选择一个任务规模", parent=self.root); return
        if self._scale_running: return
        self._scale_running = True; self.scale_button.state(["disabled"]); self.status_var.set("规模实验运行中；完成前不会刷新界面或重复启动任务")
        params = self._params(); repeats = int(self.repeats_var.get())
        def worker():
            try:
                experiment = run_scale_experiment(sizes, repeats, params["generations"], params["iterations"], params["capacity"], params["speed"])
            except Exception as exc:
                self.root.after(0, lambda e=exc: self._scale_failed(e))
            else:
                self.root.after(0, lambda: self._scale_finished(experiment))
        threading.Thread(target=worker, name="demo-scale-benchmark", daemon=True).start()

    def _scale_failed(self, exc):
        self._scale_running = False; self.scale_button.state(["!disabled"]); messagebox.showerror("规模实验失败", str(exc), parent=self.root)

    def _scale_finished(self, experiment):
        self.scale_experiment = experiment; self._scale_running = False; self.scale_button.state(["!disabled"])
        self._set_figure(self.scale_canvas, make_scale_figure(experiment["rows"]))
        lines = [experiment["note"], "", "n｜算法｜平均求解ms｜综合代价｜改善率%"]
        for r in experiment["rows"]:
            improvement = "—" if r["improvement_vs_greedy_percent"] is None else f"{r['improvement_vs_greedy_percent']:.2f}"
            lines.append(f"{r['task_count']}｜{r['algorithm']}｜{r['mean_solve_ms']:.3f}｜{r['fitness_cost']:.2f}｜{improvement}")
        lines.extend(["", self._complexity_text()]); self._set_text(self.scale_text, "\n".join(lines)); self.status_var.set("规模实验已完成")

    def _complexity_text(self):
        return ("当前源码复杂度要点\n\nDijkstra：邻接矩阵整行扫描 + 最小堆，O(V²+ElogV)，不是单纯邻接表复杂度。\n\n"
                "全点对：逐对调用Dijkstra，O(K²(V²+ElogV))；路径矩阵最坏O(K²V)空间。\n\n"
                "一次评价：切分、链表输出、规则与路径展开，O(n+R+Z)，不是O(1)。\n\n"
                "GA：默认P=24、G=60；列表成员判断使单子代交叉O(n²)，总体含G·P次评价。\n\n"
                "SA：默认I=200，每次交换两个位置并完整评价候选，O(I·(n+C_eval))。")

    def _export_all(self):
        if len(self.results) < len(ALGORITHMS): self._run_all()
        if not self.results: return
        try:
            classroom = get_dataset("A"); search = search_shortest_path(classroom, "A", "D", 0.5, "dijkstra")
            files = export_bundle(OUTPUT_DIR, classroom, search, self.compare_scenario, self.results,
                                  {**self._params(), "enable_prediction": self.prediction_var.get(), "hardcoded": HARDCODED_PARAMETERS})
        except Exception as exc:
            messagebox.showerror("导出失败", str(exc), parent=self.root); return
        self.status_var.set(f"已导出{len(files)}个文件到 {OUTPUT_DIR}")
        messagebox.showinfo("导出完成", f"已生成{len(files)}个文件：\n" + "\n".join(p.name for p in files) + f"\n\n位置：{OUTPUT_DIR}", parent=self.root)

    def _export_comparison_csv(self):
        if not self.results:
            messagebox.showwarning("暂无结果", "请先运行三种算法", parent=self.root); return
        path = write_csv(OUTPUT_DIR / "当前算法对比.csv", comparison_rows(self.results))
        write_json(OUTPUT_DIR / "当前算法对比.json", {alg: result_to_dict(r) for alg, r in self.results.items()})
        self.status_var.set(f"对比结果已保存：{path}")

    def _export_scale(self):
        if not self.scale_experiment:
            messagebox.showwarning("暂无规模结果", "请先运行规模实验", parent=self.root); return
        files = export_scale_bundle(OUTPUT_DIR, self.scale_experiment); self.status_var.set(f"规模实验已导出{len(files)}个文件")

    def smoke_test(self):
        self._run_search(); self._run_all(); self._show_convergence(); self.notebook.select(0); self.root.update_idletasks()
        OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
        (OUTPUT_DIR / "gui_smoke.txt").write_text("GUI启动、最短路径、三算法、路线图和收敛图均执行成功。\n", encoding="utf-8")
        self.status_var.set("GUI_SMOKE_OK")


def run_gui(smoke: bool = False):
    root = tk.Tk(); app = DemoApp(root)
    if smoke:
        root.after(600, app.smoke_test); root.after(5000, root.destroy)
    root.mainloop()
    return 0
