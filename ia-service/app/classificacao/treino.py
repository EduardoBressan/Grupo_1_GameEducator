"""Treino do classificador (regressao logistica, como na V5.3.2 da professora).

Usado em tres lugares:
  - no build da imagem:  python -m app.classificacao.treino   (a API ja sobe com modelo pronto)
  - pelo ml-worker (Pacote B), quando chega um pedido de treinamento pelo RabbitMQ
  - nos testes
"""

import json
import os
import tempfile
from datetime import datetime, timezone
from pathlib import Path

import joblib
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, f1_score
from sklearn.model_selection import train_test_split
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler

from app.classificacao import modelo as armazenamento
from app.classificacao.dataset import carregar_csv


def treinar(semente: int = 42, destino: Path | None = None) -> dict:
    """Treina, avalia (70/15/15 estratificado) e grava o modelo de forma atomica. Devolve os metadados."""
    x, y = carregar_csv()
    x_treino, x_resto, y_treino, y_resto = train_test_split(
        x, y, test_size=0.30, stratify=y, random_state=semente
    )
    x_val, x_teste, y_val, y_teste = train_test_split(
        x_resto, y_resto, test_size=0.50, stratify=y_resto, random_state=semente
    )

    pipeline = make_pipeline(StandardScaler(), LogisticRegression(max_iter=1000, random_state=semente))
    pipeline.fit(x_treino, y_treino)

    previsto = pipeline.predict(x_teste)
    agora = datetime.now(timezone.utc)
    meta = {
        "versao": agora.strftime("%Y%m%d%H%M%S"),
        "algoritmo": "LogisticRegression",
        "semente": semente,
        "treinado_em": agora.isoformat(),
        "amostras": {"treino": len(y_treino), "validacao": len(y_val), "teste": len(y_teste)},
        "acuracia_validacao": round(float(accuracy_score(y_val, pipeline.predict(x_val))), 4),
        "acuracia_teste": round(float(accuracy_score(y_teste, previsto)), 4),
        "f1_macro_teste": round(float(f1_score(y_teste, previsto, average="macro")), 4),
        "dados": "sinteticos",
    }
    _gravar(pipeline, meta, destino or armazenamento.diretorio())
    return meta


def _gravar(pipeline, meta: dict, pasta: Path) -> None:
    """Escreve em arquivo temporario e troca (os.replace e atomico): a API nunca le um modelo pela metade."""
    pasta.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=pasta, delete=False, suffix=".tmp") as tmp_modelo:
        joblib.dump(pipeline, tmp_modelo.name)
    with tempfile.NamedTemporaryFile(dir=pasta, delete=False, suffix=".tmp", mode="w", encoding="utf-8") as tmp_meta:
        json.dump(meta, tmp_meta, ensure_ascii=False, indent=2)
    os.replace(tmp_meta.name, pasta / "competencia.json")
    os.replace(tmp_modelo.name, pasta / "competencia.joblib")  # o modelo por ultimo: e ele que a API vigia


if __name__ == "__main__":
    resultado = treinar()
    print("modelo treinado:", json.dumps(resultado, ensure_ascii=False))
