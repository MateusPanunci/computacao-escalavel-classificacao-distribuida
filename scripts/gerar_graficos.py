#!/usr/bin/env python3
"""
Script de geração dos gráficos de escalabilidade a partir dos CSVs produzidos
pelo RunnerBenchmark.scala.

Codigo de visualizacao/plots gerado com apoio de IA conforme permitido pela
Secao 5.1 das instrucoes da disciplina (Computacao Escalavel - UEL).

Uso:
    python3 scripts/gerar_graficos.py
    python3 scripts/gerar_graficos.py --entrada regressao-logistica/saida --saida regressao-logistica/saida/graficos
    python3 scripts/gerar_graficos.py --entrada naive-bayes/saida --saida naive-bayes/saida/graficos

Comportamento:
  - Detecta automaticamente todos os arquivos `tempos_*_normal.csv` e
    `tempos_*_exponencial.csv` na(s) pasta(s) de entrada.
  - Sem argumentos, lê os CSVs de `naive-bayes/saida` e `regressao-logistica/saida`
    e gera os gráficos comparativos e individuais em `saida/graficos`.
  - Quando apenas um algoritmo está presente na entrada, gera seus gráficos
    de escalabilidade, decomposição (fit vs. predict) e comparação entre distribuições.
  - Usa `matplotlib` se disponivel; caso contrario, utiliza `pycairo` como fallback
    nativo em alta resolucao (sem exigir instalacao de pacotes extras).
"""

from __future__ import annotations

import argparse
import csv
import math
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, List, Sequence, Tuple

try:
    import matplotlib

    matplotlib.use("Agg")
    import matplotlib.pyplot as plt

    TEM_MATPLOTLIB = True
except ImportError:
    TEM_MATPLOTLIB = False

if not TEM_MATPLOTLIB:
    try:
        import cairo  # type: ignore
    except ImportError as exc:
        raise SystemExit(
            "Erro: instale 'matplotlib' (pip install matplotlib) ou 'pycairo' para gerar os graficos."
        ) from exc


NOMES_ALGORITMOS: Dict[str, str] = {
    "naive_bayes": "Naive Bayes",
    "regressao_logistica": "Regressão Logística",
    "logistic_regression": "Regressão Logística",
}

NOMES_DATASETS: Dict[str, str] = {
    "normal": "Dataset Normal (Gaussiano)",
    "exponencial": "Dataset Exponencial",
}

# Paleta sobria com alto contraste para relatorio academico e slides
CORES_ALGORITMOS: Dict[str, Tuple[float, float, float]] = {
    "naive_bayes": (0.12, 0.40, 0.72),          # azul
    "regressao_logistica": (0.80, 0.24, 0.18),  # vermelho
    "logistic_regression": (0.80, 0.24, 0.18),
}

CORES_PADRAO: List[Tuple[float, float, float]] = [
    (0.12, 0.40, 0.72),  # azul
    (0.80, 0.24, 0.18),  # vermelho
    (0.16, 0.58, 0.34),  # verde
    (0.56, 0.27, 0.68),  # roxo
]

MARCADORES = ["o", "s", "^", "D"]


@dataclass
class SerieBenchmark:
    algoritmo_id: str
    algoritmo_nome: str
    dataset: str
    nucleos: int
    repeticoes: int
    pontos: List[int]
    tempo_fit_ms: List[float]
    tempo_predict_ms: List[float]
    tempo_total_ms: List[float]


def formatar_algoritmo(algoritmo_id: str) -> str:
    chave = algoritmo_id.strip().lower()
    if chave in NOMES_ALGORITMOS:
        return NOMES_ALGORITMOS[chave]
    return chave.replace("_", " ").title()


def carregar_csv_benchmark(caminho: Path) -> SerieBenchmark:
    pontos: List[int] = []
    fit_ms: List[float] = []
    predict_ms: List[float] = []
    total_ms: List[float] = []
    algoritmo_id = ""
    dataset = ""
    nucleos = 0
    repeticoes = 0

    with caminho.open("r", encoding="utf-8", newline="") as f:
        leitor = csv.DictReader(f)
        for linha in leitor:
            algoritmo_id = linha["algoritmo"].strip()
            dataset = linha["dataset"].strip()
            nucleos = int(linha["nucleos"])
            repeticoes = int(linha["repeticoes"])
            pontos.append(int(linha["pontos"]))
            fit_ms.append(float(linha["tempo_fit_ms"]))
            predict_ms.append(float(linha["tempo_predict_ms"]))
            total_ms.append(float(linha["tempo_total_ms"]))

    if not pontos:
        raise ValueError(f"Arquivo CSV vazio: {caminho}")

    # Garante ordenacao crescente por quantidade de pontos
    ordem = sorted(range(len(pontos)), key=lambda i: pontos[i])
    return SerieBenchmark(
        algoritmo_id=algoritmo_id,
        algoritmo_nome=formatar_algoritmo(algoritmo_id),
        dataset=dataset,
        nucleos=nucleos,
        repeticoes=repeticoes,
        pontos=[pontos[i] for i in ordem],
        tempo_fit_ms=[fit_ms[i] for i in ordem],
        tempo_predict_ms=[predict_ms[i] for i in ordem],
        tempo_total_ms=[total_ms[i] for i in ordem],
    )


def descobrir_series(pastas_entrada: Sequence[Path]) -> Dict[str, List[SerieBenchmark]]:
    por_dataset: Dict[str, List[SerieBenchmark]] = {"normal": [], "exponencial": []}
    for pasta in pastas_entrada:
        if not pasta.exists():
            continue
        for caminho in sorted(pasta.glob("tempos_*.csv")):
            serie = carregar_csv_benchmark(caminho)
            por_dataset.setdefault(serie.dataset, []).append(serie)
    return por_dataset


def formatar_k(valor: int) -> str:
    if valor >= 1000 and valor % 1000 == 0:
        return f"{valor // 1000}k"
    return str(valor)


def calcular_limite_y(valores: Sequence[float]) -> Tuple[float, float]:
    max_val = max(valores) if valores else 10.0
    if max_val <= 0:
        return 10.0, 2.0
    alvo = max_val * 1.18
    potencia = 10 ** math.floor(math.log10(alvo))
    candidatos = [1, 2, 2.5, 5, 10]
    passo = potencia
    for mult in candidatos:
        p = mult * (potencia / 10.0)
        if alvo / p <= 7:
            passo = p
            break
    topo = math.ceil(alvo / passo) * passo
    return topo, passo


def rgb_hex(rgb: Tuple[float, float, float]) -> str:
    return "#{:02x}{:02x}{:02x}".format(
        int(round(rgb[0] * 255)),
        int(round(rgb[1] * 255)),
        int(round(rgb[2] * 255)),
    )


# ---------------------------------------------------------------------------
# Backend 1: Matplotlib (preferencial quando instalado)
# ---------------------------------------------------------------------------

def plotar_painel_matplotlib(
    ax,
    series_plot: Sequence[Tuple[str, Sequence[int], Sequence[float], Tuple[float, float, float], str, str]],
    titulo: str,
    xlabel: str,
    ylabel: str,
    anotar_extremos: bool = True,
) -> None:
    todos_y = [y for _, _, ys, _, _, _ in series_plot for y in ys]
    topo_y, _ = calcular_limite_y(todos_y)

    for rotulo, xs, ys, cor, marcador, estilo in series_plot:
        ax.plot(
            xs,
            ys,
            label=rotulo,
            color=rgb_hex(cor),
            marker=marcador,
            linestyle=estilo,
            linewidth=2.2,
            markersize=6.5,
        )

    if anotar_extremos:
        # Anotacao dos valores extremos (10k e 150k) com separacao automatica se pontos estiverem proximos
        for idx_pos in (0, -1):
            itens = []
            for s_idx, (rotulo, xs, ys, cor, _, _) in enumerate(series_plot):
                if not xs:
                    continue
                i_real = 0 if idx_pos == 0 else len(xs) - 1
                itens.append((ys[i_real], xs[i_real], cor, s_idx))
            itens.sort(key=lambda t: t[0], reverse=True)
            for pos, (yv, xv, cor, _) in enumerate(itens):
                embaixo = pos > 0 and abs(itens[pos - 1][0] - yv) < topo_y * 0.09
                desloc_y = -15 if embaixo else 9
                ax.annotate(
                    f"{yv:.1f} ms",
                    (xv, yv),
                    textcoords="offset points",
                    xytext=(0, desloc_y),
                    ha="center",
                    fontsize=8.5,
                    color=rgb_hex(cor),
                    fontweight="bold",
                )

    xs_ref = series_plot[0][1]
    ticks_x = xs_ref[::2] if len(xs_ref) > 10 else xs_ref
    if xs_ref[-1] not in ticks_x:
        ticks_x = list(ticks_x) + [xs_ref[-1]]
    ax.set_xticks(ticks_x)
    ax.set_xticklabels([formatar_k(x) for x in ticks_x])
    ax.set_ylim(0, topo_y)
    ax.set_title(titulo, fontsize=12, fontweight="bold", pad=10)
    ax.set_xlabel(xlabel, fontsize=10.5)
    ax.set_ylabel(ylabel, fontsize=10.5)
    ax.grid(True, linestyle="--", alpha=0.45)
    ax.legend(frameon=True, facecolor="white", edgecolor="#cccccc", loc="upper left")


def salvar_grafico_unico_matplotlib(
    series_plot: Sequence[Tuple[str, Sequence[int], Sequence[float], Tuple[float, float, float], str, str]],
    titulo: str,
    subtitulo: str,
    xlabel: str,
    ylabel: str,
    destino: Path,
) -> None:
    fig, ax = plt.subplots(figsize=(9.5, 5.5), dpi=180)
    plotar_painel_matplotlib(ax, series_plot, titulo, xlabel, ylabel)
    if subtitulo:
        fig.suptitle(subtitulo, y=0.02, fontsize=9, color="#555555")
    fig.tight_layout(rect=(0, 0.04, 1, 1))
    fig.savefig(destino, dpi=180)
    plt.close(fig)


def salvar_decomposicao_matplotlib(
    paineis: Sequence[Tuple[str, Sequence[Tuple[str, Sequence[int], Sequence[float], Tuple[float, float, float], str, str]]]],
    titulo_geral: str,
    subtitulo: str,
    destino: Path,
) -> None:
    fig, axes = plt.subplots(1, len(paineis), figsize=(13.5, 5.4), dpi=180, sharey=True)
    if len(paineis) == 1:
        axes = [axes]
    todos_y = [y for _, sp in paineis for _, _, ys, _, _, _ in sp for y in ys]
    topo_y, _ = calcular_limite_y(todos_y)
    for idx, (ax, (titulo_painel, sp)) in enumerate(zip(axes, paineis)):
        plotar_painel_matplotlib(
            ax,
            sp,
            titulo_painel,
            "Tamanho do Dataset (Número de Pontos)",
            "Tempo de Execução (ms)" if idx == 0 else "",
            anotar_extremos=True,
        )
        ax.set_ylim(0, topo_y)
    fig.suptitle(titulo_geral, fontsize=13.5, fontweight="bold", y=0.98)
    if subtitulo:
        fig.text(0.5, 0.015, subtitulo, ha="center", fontsize=9, color="#555555")
    fig.tight_layout(rect=(0, 0.04, 1, 0.93))
    fig.savefig(destino, dpi=180)
    plt.close(fig)


# ---------------------------------------------------------------------------
# Backend 2: PyCairo (fallback nativo de alta resolucao)
# ---------------------------------------------------------------------------

def _desenhar_marcador_cairo(ctx, x: float, y: float, marcador: str, raio: float = 5.5) -> None:
    ctx.new_path()
    if marcador == "s":
        ctx.rectangle(x - raio, y - raio, raio * 2, raio * 2)
    elif marcador == "^":
        ctx.move_to(x, y - raio * 1.2)
        ctx.line_to(x + raio * 1.1, y + raio)
        ctx.line_to(x - raio * 1.1, y + raio)
        ctx.close_path()
    elif marcador == "D":
        ctx.move_to(x, y - raio * 1.2)
        ctx.line_to(x + raio * 1.2, y)
        ctx.line_to(x, y + raio * 1.2)
        ctx.line_to(x - raio * 1.2, y)
        ctx.close_path()
    else:
        ctx.arc(x, y, raio, 0, 2 * math.pi)
    ctx.fill()


def _desenhar_texto_centralizado(ctx, texto: str, cx: float, y: float) -> None:
    ext = ctx.text_extents(texto)
    ctx.move_to(cx - ext.width / 2.0 - ext.x_bearing, y)
    ctx.show_text(texto)


def _desenhar_texto_direita(ctx, texto: str, xr: float, cy: float) -> None:
    ext = ctx.text_extents(texto)
    ctx.move_to(xr - ext.width - ext.x_bearing, cy + ext.height / 2.0)
    ctx.show_text(texto)


def _desenhar_painel_cairo(
    ctx,
    area: Tuple[float, float, float, float],
    series_plot: Sequence[Tuple[str, Sequence[int], Sequence[float], Tuple[float, float, float], str, str]],
    titulo: str,
    xlabel: str,
    ylabel: str,
    topo_y: float,
    passo_y: float,
) -> None:
    x0, y0, w, h = area
    ml, mr, mt, mb = 88.0, 34.0, 52.0, 74.0
    px = x0 + ml
    py = y0 + mt
    pw = w - ml - mr
    ph = h - mt - mb

    # Titulo do painel
    ctx.select_font_face("DejaVu Sans", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_BOLD)
    ctx.set_font_size(21)
    ctx.set_source_rgb(0.12, 0.14, 0.18)
    _desenhar_texto_centralizado(ctx, titulo, px + pw / 2.0, y0 + 28)

    # Fundo leve da area de plotagem
    ctx.set_source_rgb(0.988, 0.99, 0.995)
    ctx.rectangle(px, py, pw, ph)
    ctx.fill()

    xs_todos = sorted({x for _, xs, _, _, _, _ in series_plot for x in xs})
    min_x, max_x = xs_todos[0], xs_todos[-1]
    span_x = max(1, max_x - min_x)

    def map_x(xv: float) -> float:
        margem = pw * 0.04
        return px + margem + ((xv - min_x) / span_x) * (pw - 2 * margem)

    def map_y(yv: float) -> float:
        return py + ph - (yv / topo_y) * ph

    # Grade horizontal e ticks Y
    ctx.select_font_face("DejaVu Sans", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_NORMAL)
    ctx.set_font_size(15)
    num_passos = int(round(topo_y / passo_y))
    for k in range(num_passos + 1):
        yv = k * passo_y
        yy = map_y(yv)
        ctx.set_source_rgb(0.84, 0.86, 0.90)
        ctx.set_line_width(1.0)
        ctx.set_dash([5.0, 5.0])
        ctx.move_to(px, yy)
        ctx.line_to(px + pw, yy)
        ctx.stroke()
        ctx.set_dash([])

        ctx.set_source_rgb(0.25, 0.27, 0.32)
        rotulo_y = f"{yv:.0f}" if abs(yv - round(yv)) < 1e-6 else f"{yv:.1f}"
        _desenhar_texto_direita(ctx, rotulo_y, px - 12, yy)

    # Grade vertical e ticks X (mostra todos os pontos de 20k em 20k ou todos se <= 10)
    ticks_x = xs_todos[::2] if len(xs_todos) > 10 else xs_todos
    if xs_todos[-1] not in ticks_x:
        ticks_x = list(ticks_x) + [xs_todos[-1]]
    for xv in ticks_x:
        xx = map_x(xv)
        ctx.set_source_rgb(0.88, 0.90, 0.93)
        ctx.set_line_width(1.0)
        ctx.set_dash([4.0, 5.0])
        ctx.move_to(xx, py)
        ctx.line_to(xx, py + ph)
        ctx.stroke()
        ctx.set_dash([])

        ctx.set_source_rgb(0.25, 0.27, 0.32)
        _desenhar_texto_centralizado(ctx, formatar_k(xv), xx, py + ph + 24)

    # Moldura dos eixos
    ctx.set_source_rgb(0.32, 0.35, 0.40)
    ctx.set_line_width(1.5)
    ctx.rectangle(px, py, pw, ph)
    ctx.stroke()

    # Rotulo do eixo X
    ctx.select_font_face("DejaVu Sans", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_BOLD)
    ctx.set_font_size(16.5)
    ctx.set_source_rgb(0.16, 0.18, 0.22)
    _desenhar_texto_centralizado(ctx, xlabel, px + pw / 2.0, py + ph + 58)

    # Rotulo do eixo Y (vertical)
    if ylabel:
        ctx.save()
        ctx.translate(x0 + 26, py + ph / 2.0)
        ctx.rotate(-math.pi / 2.0)
        _desenhar_texto_centralizado(ctx, ylabel, 0, 0)
        ctx.restore()

    # Series de dados
    for rotulo, xs, ys, cor, marcador, estilo in series_plot:
        ctx.set_source_rgb(*cor)
        ctx.set_line_width(3.0)
        if estilo == "--":
            ctx.set_dash([10.0, 6.0])
        elif estilo == ":":
            ctx.set_dash([3.0, 5.0])
        else:
            ctx.set_dash([])

        for idx, (xv, yv) in enumerate(zip(xs, ys)):
            xx, yy = map_x(xv), map_y(yv)
            if idx == 0:
                ctx.move_to(xx, yy)
            else:
                ctx.line_to(xx, yy)
        ctx.stroke()
        ctx.set_dash([])

        for xv, yv in zip(xs, ys):
            xx, yy = map_x(xv), map_y(yv)
            ctx.set_source_rgb(1, 1, 1)
            _desenhar_marcador_cairo(ctx, xx, yy, marcador, raio=7.0)
            ctx.set_source_rgb(*cor)
            _desenhar_marcador_cairo(ctx, xx, yy, marcador, raio=5.2)

    # Anotacao dos valores extremos (10k e 150k) sem sobreposicao
    ctx.select_font_face("DejaVu Sans", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_BOLD)
    ctx.set_font_size(13.5)
    for idx_pos in (0, -1):
        itens = []
        for _, xs, ys, cor, _, _ in series_plot:
            if not xs:
                continue
            i_real = 0 if idx_pos == 0 else len(xs) - 1
            itens.append((ys[i_real], xs[i_real], cor))
        # Ordena do maior Y (mais alto no grafico) para o menor Y
        itens.sort(key=lambda t: t[0], reverse=True)
        for pos, (yv, xv, cor) in enumerate(itens):
            xx, yy = map_x(xv), map_y(yv)
            embaixo = pos > 0 and abs(map_y(itens[pos - 1][0]) - yy) < 34.0
            desloc_x = 8 if idx_pos == 0 else -10
            desloc_y = 24 if embaixo else -16
            ctx.set_source_rgb(*cor)
            _desenhar_texto_centralizado(ctx, f"{yv:.1f} ms", xx + desloc_x, yy + desloc_y)

    # Caixa de legenda no canto superior esquerdo
    ctx.select_font_face("DejaVu Sans", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_NORMAL)
    ctx.set_font_size(15.5)
    larguras = [ctx.text_extents(r).width for r, *_ in series_plot]
    leg_w = max(larguras) + 66.0
    leg_h = len(series_plot) * 28.0 + 18.0
    lx = px + 16.0
    ly = py + 14.0

    ctx.set_source_rgba(1.0, 1.0, 1.0, 0.94)
    ctx.rectangle(lx, ly, leg_w, leg_h)
    ctx.fill()
    ctx.set_source_rgb(0.75, 0.78, 0.82)
    ctx.set_line_width(1.1)
    ctx.rectangle(lx, ly, leg_w, leg_h)
    ctx.stroke()

    for idx, (rotulo, _, _, cor, marcador, estilo) in enumerate(series_plot):
        ry = ly + 22.0 + idx * 28.0
        ctx.set_source_rgb(*cor)
        ctx.set_line_width(2.8)
        if estilo == "--":
            ctx.set_dash([8.0, 4.0])
        elif estilo == ":":
            ctx.set_dash([2.5, 4.0])
        else:
            ctx.set_dash([])
        ctx.move_to(lx + 12.0, ry)
        ctx.line_to(lx + 42.0, ry)
        ctx.stroke()
        ctx.set_dash([])
        _desenhar_marcador_cairo(ctx, lx + 27.0, ry, marcador, raio=4.5)

        ctx.set_source_rgb(0.15, 0.17, 0.20)
        ext = ctx.text_extents(rotulo)
        ctx.move_to(lx + 52.0, ry + ext.height / 2.0 - 1.0)
        ctx.show_text(rotulo)


def salvar_grafico_unico_cairo(
    series_plot: Sequence[Tuple[str, Sequence[int], Sequence[float], Tuple[float, float, float], str, str]],
    titulo: str,
    subtitulo: str,
    xlabel: str,
    ylabel: str,
    destino: Path,
) -> None:
    largura, altura = 1440, 840
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, largura, altura)
    ctx = cairo.Context(surf)
    ctx.set_source_rgb(1, 1, 1)
    ctx.paint()

    todos_y = [y for _, _, ys, _, _, _ in series_plot for y in ys]
    topo_y, passo_y = calcular_limite_y(todos_y)
    _desenhar_painel_cairo(
        ctx,
        (20, 22, largura - 40, altura - 68),
        series_plot,
        titulo,
        xlabel,
        ylabel,
        topo_y,
        passo_y,
    )

    if subtitulo:
        ctx.select_font_face("DejaVu Sans", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_NORMAL)
        ctx.set_font_size(14.5)
        ctx.set_source_rgb(0.38, 0.40, 0.45)
        _desenhar_texto_centralizado(ctx, subtitulo, largura / 2.0, altura - 18)

    surf.write_to_png(str(destino))


def salvar_decomposicao_cairo(
    paineis: Sequence[Tuple[str, Sequence[Tuple[str, Sequence[int], Sequence[float], Tuple[float, float, float], str, str]]]],
    titulo_geral: str,
    subtitulo: str,
    destino: Path,
) -> None:
    largura, altura = 1960, 880
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, largura, altura)
    ctx = cairo.Context(surf)
    ctx.set_source_rgb(1, 1, 1)
    ctx.paint()

    ctx.select_font_face("DejaVu Sans", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_BOLD)
    ctx.set_font_size(25)
    ctx.set_source_rgb(0.10, 0.12, 0.16)
    _desenhar_texto_centralizado(ctx, titulo_geral, largura / 2.0, 42)

    todos_y = [y for _, sp in paineis for _, _, ys, _, _, _ in sp for y in ys]
    topo_y, passo_y = calcular_limite_y(todos_y)

    n = len(paineis)
    margem_ext = 24.0
    largura_painel = (largura - 2 * margem_ext) / n
    for idx, (titulo_painel, sp) in enumerate(paineis):
        _desenhar_painel_cairo(
            ctx,
            (margem_ext + idx * largura_painel, 64, largura_painel, altura - 116),
            sp,
            titulo_painel,
            "Tamanho do Dataset (Número de Pontos)",
            "Tempo de Execução (ms)" if idx == 0 else "",
            topo_y,
            passo_y,
        )

    if subtitulo:
        ctx.select_font_face("DejaVu Sans", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_NORMAL)
        ctx.set_font_size(15)
        ctx.set_source_rgb(0.38, 0.40, 0.45)
        _desenhar_texto_centralizado(ctx, subtitulo, largura / 2.0, altura - 18)

    surf.write_to_png(str(destino))


# ---------------------------------------------------------------------------
# Orquestracao dos graficos do trabalho
# ---------------------------------------------------------------------------

def salvar_grafico_unico(series_plot, titulo, subtitulo, xlabel, ylabel, destino: Path) -> None:
    if TEM_MATPLOTLIB:
        salvar_grafico_unico_matplotlib(series_plot, titulo, subtitulo, xlabel, ylabel, destino)
    else:
        salvar_grafico_unico_cairo(series_plot, titulo, subtitulo, xlabel, ylabel, destino)


def salvar_decomposicao(paineis, titulo_geral, subtitulo, destino: Path) -> None:
    if TEM_MATPLOTLIB:
        salvar_decomposicao_matplotlib(paineis, titulo_geral, subtitulo, destino)
    else:
        salvar_decomposicao_cairo(paineis, titulo_geral, subtitulo, destino)


def gerar_todos_graficos(pastas_entrada: Sequence[Path], pasta_saida: Path) -> List[Path]:
    pasta_saida.mkdir(parents=True, exist_ok=True)
    por_dataset = descobrir_series(pastas_entrada)
    gerados: List[Path] = []

    # 1 e 2. Graficos oficiais por dataset (Tempo Total x Tamanho — apenas versoes paralelas)
    for ds in ("normal", "exponencial"):
        series = [s for s in por_dataset.get(ds, []) if not s.algoritmo_id.endswith("_sequencial")]
        if not series:
            continue

        series_plot = []
        for idx, s in enumerate(series):
            cor = CORES_ALGORITMOS.get(s.algoritmo_id, CORES_PADRAO[idx % len(CORES_PADRAO)])
            marcador = MARCADORES[idx % len(MARCADORES)]
            series_plot.append((s.algoritmo_nome, s.pontos, s.tempo_total_ms, cor, marcador, "-"))

        nome_ds = NOMES_DATASETS.get(ds, ds.title())
        prefixo = "Análise de Escalabilidade" if len(series) > 1 else "Escalabilidade (Preliminar)"
        titulo = f"{prefixo} — {nome_ds}"
        ref = series[0]
        subtitulo = (
            f"Spark local[{ref.nucleos}] | JVM 2 GB | Mediana de {ref.repeticoes} repetições "
            f"(após aquecimento JIT) | Tempo total = fit (80%) + predict (20%)"
        )
        destino = pasta_saida / f"escalabilidade_{ds}.png"
        salvar_grafico_unico(
            series_plot,
            titulo,
            subtitulo,
            "Tamanho do Dataset (Número de Pontos)",
            "Tempo de Execução Total (ms)",
            destino,
        )
        gerados.append(destino)

    # 3. Decomposicao fit (shuffle) vs predict (broadcast) do Naive Bayes nos dois datasets
    nb_por_ds: Dict[str, SerieBenchmark] = {}
    for ds in ("normal", "exponencial"):
        for s in por_dataset.get(ds, []):
            if s.algoritmo_id == "naive_bayes":
                nb_por_ds[ds] = s

    if nb_por_ds:
        paineis = []
        for ds in ("normal", "exponencial"):
            if ds not in nb_por_ds:
                continue
            s = nb_por_ds[ds]
            sp = [
                ("Total (fit + predict)", s.pontos, s.tempo_total_ms, (0.12, 0.40, 0.72), "o", "-"),
                ("Treinamento — fit (reduceByKey)", s.pontos, s.tempo_fit_ms, (0.85, 0.44, 0.10), "s", "--"),
                ("Predição — predict (broadcast)", s.pontos, s.tempo_predict_ms, (0.16, 0.58, 0.34), "^", ":"),
            ]
            paineis.append((NOMES_DATASETS[ds], sp))

        ref = next(iter(nb_por_ds.values()))
        destino_decomp = pasta_saida / "decomposicao_fit_predict_naive_bayes.png"
        salvar_decomposicao(
            paineis,
            "Naive Bayes Paralelo — Decomposição do Tempo (Fit vs. Predict)",
            f"Spark local[{ref.nucleos}] | JVM 2 GB | Mediana de {ref.repeticoes} repetições | "
            f"fit utiliza shuffle (reduceByKey) e predict opera sem shuffle (broadcast + mapPartitions)",
            destino_decomp,
        )
        gerados.append(destino_decomp)

    # 4. Comparativo direto do Naive Bayes entre os 2 datasets
    if "normal" in nb_por_ds and "exponencial" in nb_por_ds:
        sn = nb_por_ds["normal"]
        se = nb_por_ds["exponencial"]
        series_comp = [
            ("Dataset Normal (acurácia 99,34%)", sn.pontos, sn.tempo_total_ms, (0.12, 0.40, 0.72), "o", "-"),
            ("Dataset Exponencial (acurácia 88,50%)", se.pontos, se.tempo_total_ms, (0.56, 0.27, 0.68), "s", "--"),
        ]
        destino_comp = pasta_saida / "comparativo_datasets_naive_bayes.png"
        salvar_grafico_unico(
            series_comp,
            "Naive Bayes Paralelo — Comparação entre Distribuições",
            f"Spark local[{sn.nucleos}] | JVM 2 GB | Mediana de {sn.repeticoes} repetições | "
            f"Custo computacional equivalente apesar da mudança de distribuição",
            "Tamanho do Dataset (Número de Pontos)",
            "Tempo de Execução Total (ms)",
            destino_comp,
        )
        gerados.append(destino_comp)

    # 5. Decomposicao fit (100 iteracoes MapReduce) vs predict (broadcast) da Regressao Logistica
    rl_por_ds: Dict[str, SerieBenchmark] = {}
    for ds in ("normal", "exponencial"):
        for s in por_dataset.get(ds, []):
            if s.algoritmo_id in ("regressao_logistica", "logistic_regression"):
                rl_por_ds[ds] = s

    if rl_por_ds:
        paineis = []
        for ds in ("normal", "exponencial"):
            if ds not in rl_por_ds:
                continue
            s = rl_por_ds[ds]
            sp = [
                ("Total (fit + predict)", s.pontos, s.tempo_total_ms, (0.12, 0.40, 0.72), "o", "-"),
                ("Treinamento — fit (100 iter. MapReduce)", s.pontos, s.tempo_fit_ms, (0.85, 0.44, 0.10), "s", "--"),
                ("Predição — predict (broadcast)", s.pontos, s.tempo_predict_ms, (0.16, 0.58, 0.34), "^", ":"),
            ]
            paineis.append((NOMES_DATASETS[ds], sp))

        ref = next(iter(rl_por_ds.values()))
        destino_decomp = pasta_saida / "decomposicao_fit_predict_regressao_logistica.png"
        salvar_decomposicao(
            paineis,
            "Regressão Logística Paralela — Decomposição do Tempo (Fit vs. Predict)",
            f"Spark local[{ref.nucleos}] | JVM 2 GB | Mediana de {ref.repeticoes} repetições | "
            f"fit iterativo (100 rodadas broadcast + mapPartitions + reduce) e predict sem shuffle (broadcast)",
            destino_decomp,
        )
        gerados.append(destino_decomp)

    # 6. Comparativo direto da Regressao Logistica entre os 2 datasets
    if "normal" in rl_por_ds and "exponencial" in rl_por_ds:
        sn = rl_por_ds["normal"]
        se = rl_por_ds["exponencial"]
        series_comp = [
            ("Dataset Normal (acurácia 99,34%)", sn.pontos, sn.tempo_total_ms, (0.85, 0.44, 0.10), "o", "-"),
            ("Dataset Exponencial (acurácia 88,45%)", se.pontos, se.tempo_total_ms, (0.56, 0.27, 0.68), "s", "--"),
        ]
        destino_comp = pasta_saida / "comparativo_datasets_regressao_logistica.png"
        salvar_grafico_unico(
            series_comp,
            "Regressão Logística Paralela — Comparação entre Distribuições",
            f"Spark local[{sn.nucleos}] | JVM 2 GB | Mediana de {sn.repeticoes} repetições | "
            f"Custo computacional equivalente apesar da mudança de distribuição",
            "Tamanho do Dataset (Número de Pontos)",
            "Tempo de Execução Total (ms)",
            destino_comp,
        )
        gerados.append(destino_comp)

    # 7. Comparativo Sequencial vs. Paralelo — Naive Bayes
    nb_seq_por_ds: Dict[str, SerieBenchmark] = {}
    for ds in ("normal", "exponencial"):
        for s in por_dataset.get(ds, []):
            if s.algoritmo_id == "naive_bayes_sequencial":
                nb_seq_por_ds[ds] = s

    if nb_por_ds and nb_seq_por_ds:
        paineis = []
        for ds in ("normal", "exponencial"):
            if ds not in nb_por_ds or ds not in nb_seq_por_ds:
                continue
            sp_par = nb_por_ds[ds]
            sp_seq = nb_seq_por_ds[ds]
            sp = [
                (f"Paralelo (Spark local[{sp_par.nucleos}])", sp_par.pontos, sp_par.tempo_total_ms, (0.12, 0.40, 0.72), "o", "-"),
                ("Sequencial (Scala, 1 thread)", sp_seq.pontos, sp_seq.tempo_total_ms, (0.85, 0.44, 0.10), "s", "--"),
            ]
            paineis.append((NOMES_DATASETS[ds], sp))

        if paineis:
            ref = next(iter(nb_por_ds.values()))
            destino_sp = pasta_saida / "comparativo_sequencial_paralelo_naive_bayes.png"
            salvar_decomposicao(
                paineis,
                "Naive Bayes — Comparação Sequencial vs. Paralelo (Tempo Total)",
                f"Mesma máquina física | JVM 2 GB | Mediana de {ref.repeticoes} repetições (após aquecimento JIT) | "
                f"Paralelo Spark local[{ref.nucleos}] vs. Sequencial em Scala (1 thread)",
                destino_sp,
            )
            gerados.append(destino_sp)

    # 8. Comparativo Sequencial vs. Paralelo — Regressao Logistica
    rl_seq_por_ds: Dict[str, SerieBenchmark] = {}
    for ds in ("normal", "exponencial"):
        for s in por_dataset.get(ds, []):
            if s.algoritmo_id == "regressao_logistica_sequencial":
                rl_seq_por_ds[ds] = s

    if rl_por_ds and rl_seq_por_ds:
        paineis = []
        for ds in ("normal", "exponencial"):
            if ds not in rl_por_ds or ds not in rl_seq_por_ds:
                continue
            sp_par = rl_por_ds[ds]
            sp_seq = rl_seq_por_ds[ds]
            sp = [
                (f"Paralelo (Spark local[{sp_par.nucleos}])", sp_par.pontos, sp_par.tempo_total_ms, (0.80, 0.24, 0.18), "o", "-"),
                ("Sequencial (Scala, 1 thread)", sp_seq.pontos, sp_seq.tempo_total_ms, (0.28, 0.36, 0.44), "s", "--"),
            ]
            paineis.append((NOMES_DATASETS[ds], sp))

        if paineis:
            ref = next(iter(rl_por_ds.values()))
            destino_sp = pasta_saida / "comparativo_sequencial_paralelo_regressao_logistica.png"
            salvar_decomposicao(
                paineis,
                "Regressão Logística — Comparação Sequencial vs. Paralelo (Tempo Total)",
                f"Mesma máquina física | JVM 2 GB | Mediana de {ref.repeticoes} repetições (após aquecimento JIT) | "
                f"Paralelo Spark local[{ref.nucleos}] vs. Sequencial em Scala (1 thread)",
                destino_sp,
            )
            gerados.append(destino_sp)

    return gerados


def main() -> None:
    raiz_repo = Path(__file__).resolve().parent.parent
    parser = argparse.ArgumentParser(description="Gera gráficos de escalabilidade dos benchmarks.")
    parser.add_argument(
        "--entrada",
        type=Path,
        nargs="+",
        default=[raiz_repo / "naive-bayes" / "saida", raiz_repo / "regressao-logistica" / "saida"],
        help="Diretório(s) contendo os CSVs tempos_*.csv (padrão: naive-bayes/saida e regressao-logistica/saida)",
    )
    parser.add_argument(
        "--saida",
        type=Path,
        default=raiz_repo / "saida" / "graficos",
        help="Diretório onde os PNGs serão salvos (padrão: saida/graficos)",
    )
    args = parser.parse_args()

    backend = "matplotlib" if TEM_MATPLOTLIB else "pycairo (fallback nativo)"
    print(f"Backend gráfico: {backend}")
    gerados = gerar_todos_graficos(args.entrada, args.saida)
    if not gerados:
        entradas_fmt = ", ".join(str(p) for p in args.entrada)
        raise SystemExit(f"Nenhum arquivo tempos_*.csv encontrado em: {entradas_fmt}")
    for arq in gerados:
        print(f"Gráfico gerado: {arq}")


if __name__ == "__main__":
    main()
