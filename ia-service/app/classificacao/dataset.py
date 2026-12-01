"""Dataset sintetico para o classificador de nivel de competencia (RF02).

Os dados sao SINTETICOS e deterministicos (semente fixa): servem para demonstrar o pipeline de ML,
nao para afirmar qualquer acuracia em dados reais. O rotulo vem de uma regra de pontuacao com ruido,
para o problema nao ser trivialmente separavel.

Gerar o CSV:  python -m app.classificacao.dataset
"""

import csv
from pathlib import Path

import numpy as np

COLUNAS = [
    "meses_experiencia",
    "cursos_concluidos",
    "media_avaliacoes",
    "horas_estudo_semana",
    "conhece_rest",
    "conhece_bd",
]
NIVEIS = ["INICIANTE", "INTERMEDIARIO", "AVANCADO"]
CSV_PADRAO = Path(__file__).resolve().parents[2] / "data" / "competencias.csv"


def gerar(n: int = 2000, semente: int = 42) -> tuple[np.ndarray, np.ndarray]:
    rng = np.random.default_rng(semente)
    x = np.column_stack(
        [
            rng.integers(0, 61, n),
            rng.integers(0, 16, n),
            np.round(rng.uniform(0, 10, n), 1),
            rng.integers(0, 31, n),
            rng.integers(0, 2, n),
            rng.integers(0, 2, n),
        ]
    ).astype(float)
    pontos = (
        x[:, 0] * 0.45
        + x[:, 1] * 1.8
        + x[:, 2] * 2.0
        + x[:, 3] * 0.35
        + x[:, 4] * 5
        + x[:, 5] * 5
        + rng.normal(0, 3.0, n)  # ruido: nem tudo e previsivel
    )
    y = np.where(pontos < 25, "INICIANTE", np.where(pontos < 48, "INTERMEDIARIO", "AVANCADO"))
    return x, y


def salvar_csv(caminho: Path = CSV_PADRAO, n: int = 2000, semente: int = 42) -> Path:
    x, y = gerar(n, semente)
    caminho.parent.mkdir(parents=True, exist_ok=True)
    with caminho.open("w", newline="", encoding="utf-8") as arquivo:
        # lineterminator explicito: o padrao do csv e \r\n, que sujaria o diff no Git
        escritor = csv.writer(arquivo, lineterminator="\n")
        escritor.writerow(COLUNAS + ["nivel"])
        for linha, nivel in zip(x, y):
            escritor.writerow([int(linha[0]), int(linha[1]), linha[2], int(linha[3]), int(linha[4]), int(linha[5]), nivel])
    return caminho


def carregar_csv(caminho: Path = CSV_PADRAO) -> tuple[np.ndarray, np.ndarray]:
    """Le o CSV versionado; se ele nao existir, gera em memoria com a mesma semente."""
    if not caminho.exists():
        return gerar()
    linhas = list(csv.DictReader(caminho.open(encoding="utf-8")))
    x = np.array([[float(l[c]) for c in COLUNAS] for l in linhas])
    y = np.array([l["nivel"] for l in linhas])
    return x, y


if __name__ == "__main__":
    print("CSV gerado em", salvar_csv())
