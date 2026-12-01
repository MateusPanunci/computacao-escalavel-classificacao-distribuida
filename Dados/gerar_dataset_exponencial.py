"""Gera um dataset sintético simples com distribuição Exponencial (assimétrica).

Adequado para Naive Bayes e Regressão Logística binária (label 0 ou 1).
Uso: python Dados/gerar_dataset_exponencial.py --n 150000 --out Dados/dataset_exponencial.csv
"""

import argparse
import csv
import random
from pathlib import Path


def gerar_dataset_exponencial(n: int, features: int, seed: int, out_path: Path) -> None:
    """Gera n amostras balanceadas seguindo distribuição Exponencial por classe."""
    rng = random.Random(seed)
    out_path.parent.mkdir(parents=True, exist_ok=True)

    header = [f"f{i + 1}" for i in range(features)] + ["label"]

    with out_path.open("w", newline="", encoding="utf-8") as f:
        writer = csv.writer(f)
        writer.writerow(header)

        for _ in range(n):
            label = rng.randint(0, 1)
            # lambda=1.5 (média ~0.67) para classe 0; lambda=0.4 (média 2.50) para classe 1
            taxa = 1.5 if label == 0 else 0.4
            row = [f"{rng.expovariate(taxa):.4f}" for _ in range(features)]
            row.append(str(label))
            writer.writerow(row)


def main() -> None:
    parser = argparse.ArgumentParser(description="Gerador de dataset Exponencial.")
    parser.add_argument("--n", type=int, default=150000, help="Número de pontos (padrão: 150000)")
    parser.add_argument("--features", type=int, default=4, help="Número de atributos (padrão: 4)")
    parser.add_argument("--seed", type=int, default=42, help="Semente aleatória (padrão: 42)")
    parser.add_argument(
        "--out",
        type=Path,
        default=Path(__file__).resolve().parent / "dataset_exponencial.csv",
        help="Caminho do CSV de saída",
    )
    args = parser.parse_args()

    gerar_dataset_exponencial(args.n, args.features, args.seed, args.out)
    print(f"Dataset Exponencial gerado: {args.out} ({args.n} linhas, {args.features} features)")


if __name__ == "__main__":
    main()
