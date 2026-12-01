"""Armazenamento e uso do modelo treinado.

O modelo fica em MODEL_DIR (volume compartilhado entre a API e o ml-worker). Quando o worker grava um modelo
novo, a API percebe pela data do arquivo e recarrega, sem reiniciar (RF05/RNF02).
"""

import json
import os
from pathlib import Path
from threading import Lock

import joblib
import numpy as np

from app.classificacao.dataset import COLUNAS

_trava = Lock()
_cache: dict = {"mtime": None, "modelo": None, "meta": None}


def diretorio() -> Path:
    return Path(os.getenv("MODEL_DIR", "/models"))


def caminho_modelo() -> Path:
    return diretorio() / "competencia.joblib"


def caminho_meta() -> Path:
    return diretorio() / "competencia.json"


def _carregar() -> None:
    """Recarrega do disco quando o arquivo do modelo mudou. Barato: so compara a data do arquivo."""
    arquivo = caminho_modelo()
    if not arquivo.exists():
        _cache.update(mtime=None, modelo=None, meta=None)
        return
    mtime = arquivo.stat().st_mtime_ns
    if _cache["mtime"] == mtime and _cache["modelo"] is not None:
        return
    with _trava:
        if _cache["mtime"] == mtime and _cache["modelo"] is not None:
            return
        meta = json.loads(caminho_meta().read_text(encoding="utf-8")) if caminho_meta().exists() else {}
        _cache.update(mtime=mtime, modelo=joblib.load(arquivo), meta=meta)


def metadados() -> dict | None:
    _carregar()
    return _cache["meta"] if _cache["modelo"] is not None else None


def classificar(valores: dict) -> dict | None:
    """Devolve {nivel, probabilidades, modelo} ou None se ainda nao ha modelo treinado."""
    _carregar()
    modelo = _cache["modelo"]
    if modelo is None:
        return None
    linha = np.array([[float(valores[c]) for c in COLUNAS]])
    probabilidades = modelo.predict_proba(linha)[0]
    classes = [str(c) for c in modelo.classes_]
    indice = int(np.argmax(probabilidades))
    return {
        "nivel": classes[indice],
        "probabilidades": {c: round(float(p), 4) for c, p in zip(classes, probabilidades)},
        "modelo": _cache["meta"],
    }
