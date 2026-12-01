"""ia-service do GameEducator (AF).

Um unico servico Python para a parte de IA que nao e geracao de texto:
  - /classificar        Pacote A (RF02): nivel de competencia por ML
  - /rag/search         Pacote C (RF03): recuperacao nos documentos institucionais
  - /recomendacoes/{id} Desafio 3 do B1 (ADR-003): recomendacao por regras, contrato mantido

Fica fora do Core (RNF04): pode ser reconstruido e reiniciado sem afetar cadastro e consulta.
O Core nunca chama este servico direto do navegador: so pelo Gateway ou pela rede interna.
"""

import os
import time

from fastapi import FastAPI, Query

from app.classificacao.router import router as router_classificacao
from app.rag.router import router as router_rag
from app.recomendacao import recomendar

MODELO = "regras-v1"

app = FastAPI(
    title="GameEducator IA",
    version="1.0.0",
    description="Classificacao de competencia (ML), busca RAG e recomendacao por regras.",
)

app.include_router(router_classificacao)
app.include_router(router_rag)


def _simular_atraso() -> None:
    segundos = float(os.getenv("IA_ATRASO_SEGUNDOS", "0"))
    if segundos > 0:
        time.sleep(segundos)


@app.get("/health")
def health() -> dict:
    return {"status": "ok", "modelo": MODELO}


@app.get("/recomendacoes/{aluno_id}")
def recomendacoes(aluno_id: int, limite: int = Query(default=3, ge=1, le=10)) -> dict:
    _simular_atraso()
    return {"alunoId": aluno_id, "modelo": MODELO, "cursos": recomendar(aluno_id, limite)}
