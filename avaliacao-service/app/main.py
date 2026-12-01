"""avaliacao-service do GameEducator (AF).

Avalia a qualidade das respostas do RAG com RAGAS, no mesmo contrato da V5.3.2 da disciplina:
  - POST /experiments/run      inicia uma avaliacao (202, assincrona) e devolve o id
  - GET  /experiments/{id}     consulta o resultado
  - GET  /experiments          ultimas avaliacoes
  - GET  /health

O servico e offline em relacao ao fluxo do usuario: ninguem espera a avaliacao para receber a
recomendacao. Quem chama e o agent-service, pela rede interna; nao fica exposto no Gateway.

Nada e inventado: sem OPENAI_API_KEY a avaliacao termina como `falhou` dizendo o porque, e
metrica sem nota numerica fica como null em vez de virar zero.
"""

import threading
import uuid
from datetime import datetime, timezone

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

from app import armazenamento, ragas_runner

app = FastAPI(
    title="GameEducator Avaliacao (RAGAS)",
    version="1.0.0",
    description="Avaliacao da qualidade do RAG: fidelidade, relevancia e, com referencia, "
                "precisao e recall de contexto.",
)

LIMITE_DE_CONTEXTOS = 20
LIMITE_DE_TEXTO = 20_000


class PedidoDeAvaliacao(BaseModel):
    execucao_id: str = Field(min_length=1, max_length=64, alias="trace_id")
    question: str = Field(min_length=1, max_length=LIMITE_DE_TEXTO)
    answer: str = Field(min_length=1, max_length=LIMITE_DE_TEXTO)
    contexts: list[str] = Field(min_length=1, max_length=LIMITE_DE_CONTEXTOS)
    reference: str = Field(default="", max_length=LIMITE_DE_TEXTO)

    model_config = {"populate_by_name": True}


def _agora() -> str:
    return datetime.now(timezone.utc).isoformat()


def _avaliar_em_segundo_plano(avaliacao: dict, pedido: PedidoDeAvaliacao) -> None:
    try:
        notas = ragas_runner.executar(
            pergunta=pedido.question,
            resposta=pedido.answer,
            contextos=pedido.contexts,
            referencia=pedido.reference,
        )
        avaliacao.update(status="concluida", notas=notas)
    except ragas_runner.SemChaveError as erro:
        avaliacao.update(status="falhou", motivo="SEM_CHAVE", erro=str(erro))
    except Exception as erro:  # qualquer falha do ragas/OpenAI: registra, nao mascara
        avaliacao.update(status="falhou", motivo="ERRO", erro=f"{type(erro).__name__}: {erro}")
    finally:
        avaliacao["terminada_em"] = _agora()
        armazenamento.salvar(avaliacao)


@app.get("/health")
def health() -> dict:
    return {"status": "ok", "servico": "avaliacao-ragas"}


@app.post("/experiments/run", status_code=202)
def iniciar(pedido: PedidoDeAvaliacao) -> dict:
    tem_referencia = bool(pedido.reference.strip())
    avaliacao = {
        "id": str(uuid.uuid4()),
        "execucao_id": pedido.execucao_id,
        "status": "executando",
        "criada_em": _agora(),
        "metricas_pedidas": ragas_runner.metricas_pedidas(tem_referencia),
        "referencia_informada": tem_referencia,
        "notas": {},
    }
    armazenamento.salvar(avaliacao)
    # A thread recebe uma COPIA: se ela terminar antes da resposta sair, o 202 continua
    # dizendo "executando" e ninguem escreve no dicionario que esta sendo serializado aqui.
    threading.Thread(target=_avaliar_em_segundo_plano, args=(dict(avaliacao), pedido),
                     daemon=True).start()
    return {"id": avaliacao["id"], "status": avaliacao["status"]}


@app.get("/experiments/{avaliacao_id}")
def consultar(avaliacao_id: str) -> dict:
    if not armazenamento.id_valido(avaliacao_id):
        raise HTTPException(status_code=400, detail="Identificador de avaliacao invalido.")
    avaliacao = armazenamento.ler(avaliacao_id)
    if avaliacao is None:
        raise HTTPException(status_code=404, detail="Avaliacao nao encontrada.")
    return avaliacao


@app.get("/experiments")
def listar() -> list:
    return armazenamento.listar()
