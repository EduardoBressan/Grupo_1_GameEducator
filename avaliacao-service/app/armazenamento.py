"""Guarda as avaliacoes em disco (um JSON por avaliacao), no volume do container.

Escrita atomica (grava em .tmp e renomeia) pelo mesmo motivo do modelo de ML do ia-service:
se o container cair no meio da escrita, nenhum arquivo fica pela metade.
"""

import json
import os
import threading
import uuid
from pathlib import Path
from typing import Optional

_trava = threading.Lock()


def diretorio() -> Path:
    # Lido a cada chamada (e nao uma vez no import) para os testes poderem trocar o diretorio.
    destino = Path(os.getenv("AVALIACAO_DIR", "/dados/experimentos"))
    destino.mkdir(parents=True, exist_ok=True)
    return destino


def id_valido(identificador: str) -> bool:
    try:
        uuid.UUID(identificador)
        return True
    except (ValueError, AttributeError, TypeError):
        return False


def salvar(avaliacao: dict) -> None:
    with _trava:
        alvo = diretorio() / (avaliacao["id"] + ".json")
        temporario = alvo.with_suffix(".tmp")
        temporario.write_text(json.dumps(avaliacao, ensure_ascii=False, indent=2), encoding="utf-8")
        temporario.replace(alvo)


def ler(identificador: str) -> Optional[dict]:
    caminho = diretorio() / (identificador + ".json")
    if not caminho.exists():
        return None
    return json.loads(caminho.read_text(encoding="utf-8"))


def listar(limite: int = 50) -> list:
    avaliacoes = []
    for caminho in diretorio().glob("*.json"):
        try:
            avaliacoes.append(json.loads(caminho.read_text(encoding="utf-8")))
        except json.JSONDecodeError:
            continue  # arquivo sendo escrito agora; aparece na proxima consulta
    avaliacoes.sort(key=lambda a: a.get("criada_em", ""), reverse=True)
    return avaliacoes[:limite]
