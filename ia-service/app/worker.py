"""ml-worker: consome os pedidos de treinamento do RabbitMQ (RF05/RNF02).

Fluxo de cada mensagem em ml.training.requests:
  1. avisa EM_EXECUCAO em ml.training.results
  2. treina e grava o modelo de forma atomica (a API recarrega sozinha)
  3. avisa CONCLUIDO (ou FALHOU) em ml.training.results e confirma (ack) a mensagem

Garantias: filas duraveis, mensagens persistentes, ack manual (so confirma depois de terminar), prefetch 1
(um treinamento por vez por worker). Em caso de erro ha ate MAX_TENTATIVAS; esgotadas, a mensagem vai
para a DLQ (ml.training.requests.dlq) e o Core e avisado com FALHOU.
"""

import json
import logging
import os
import time

import pika

from app.classificacao import treino

FILA_PEDIDOS = "ml.training.requests"
FILA_DLQ = "ml.training.requests.dlq"
FILA_RESULTADOS = "ml.training.results"
MAX_TENTATIVAS = int(os.getenv("WORKER_MAX_TENTATIVAS", "3"))
PERMITE_SIMULACAO = os.getenv("WORKER_PERMITE_SIMULACAO", "false").lower() == "true"

log = logging.getLogger("ml-worker")


class SimulacaoDeFalha(Exception):
    """Falha provocada de proposito para demonstrar retentativas e DLQ (so com WORKER_PERMITE_SIMULACAO=true)."""


def declarar_filas(canal) -> None:
    """Mesma topologia que o Core declara (argumentos identicos, senao o RabbitMQ recusa)."""
    canal.queue_declare(queue=FILA_DLQ, durable=True)
    canal.queue_declare(
        queue=FILA_PEDIDOS,
        durable=True,
        arguments={"x-dead-letter-exchange": "", "x-dead-letter-routing-key": FILA_DLQ},
    )
    canal.queue_declare(queue=FILA_RESULTADOS, durable=True)


def _publicar(canal, fila: str, corpo: dict, headers: dict | None = None) -> None:
    canal.basic_publish(
        exchange="",
        routing_key=fila,
        body=json.dumps(corpo, ensure_ascii=False).encode("utf-8"),
        properties=pika.BasicProperties(
            content_type="application/json",
            delivery_mode=pika.DeliveryMode.Persistent,
            headers=headers or {},
        ),
    )


def processar(canal, metodo, propriedades, corpo: bytes, treinar=None) -> None:
    """Trata UMA mensagem. Recebe o canal e a funcao de treino por parametro para ser testavel sem broker."""
    treinar = treinar or treino.treinar
    tag = metodo.delivery_tag

    try:
        pedido = json.loads(corpo)
        pedido_id = str(pedido["id"])
    except (ValueError, KeyError, TypeError):
        log.error("mensagem invalida, enviada para a DLQ: %r", corpo[:200])
        canal.basic_nack(delivery_tag=tag, requeue=False)  # DLX leva para a DLQ
        return

    tentativa = int((propriedades.headers or {}).get("x-tentativa", 1)) if propriedades else 1
    _publicar(canal, FILA_RESULTADOS, {"id": pedido_id, "status": "EM_EXECUCAO", "tentativa": tentativa})

    try:
        if PERMITE_SIMULACAO and pedido.get("simularFalha"):
            raise SimulacaoDeFalha("falha simulada a pedido")
        meta = treinar(semente=int(pedido.get("semente") or 42))
    except Exception as erro:  # noqa: BLE001 - qualquer falha de treino entra na politica de retentativa
        log.exception("falha ao treinar (pedido %s, tentativa %s)", pedido_id, tentativa)
        if tentativa < MAX_TENTATIVAS:
            _publicar(canal, FILA_PEDIDOS, pedido, headers={"x-tentativa": tentativa + 1})
            canal.basic_ack(delivery_tag=tag)
        else:
            _publicar(canal, FILA_RESULTADOS, {"id": pedido_id, "status": "FALHOU", "erro": str(erro)[:300]})
            canal.basic_nack(delivery_tag=tag, requeue=False)  # esgotou: vai para a DLQ
        return

    _publicar(
        canal,
        FILA_RESULTADOS,
        {
            "id": pedido_id,
            "status": "CONCLUIDO",
            "versaoModelo": meta["versao"],
            "acuraciaTeste": meta["acuracia_teste"],
            "f1MacroTeste": meta["f1_macro_teste"],
        },
    )
    canal.basic_ack(delivery_tag=tag)


def _conectar():
    parametros = pika.ConnectionParameters(
        host=os.getenv("RABBIT_HOST", "localhost"),
        port=int(os.getenv("RABBIT_PORT", "5672")),
        credentials=pika.PlainCredentials(os.getenv("RABBIT_USER", "guest"), os.getenv("RABBIT_PASSWORD", "guest")),
        heartbeat=0,  # treino pode demorar; sem heartbeat para o broker nao derrubar a conexao
    )
    while True:  # o broker pode demorar a subir; nunca desiste
        try:
            return pika.BlockingConnection(parametros)
        except pika.exceptions.AMQPConnectionError:
            log.warning("RabbitMQ indisponivel, tentando de novo em 3 s")
            time.sleep(3)


def main() -> None:
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(name)s %(levelname)s %(message)s")
    while True:
        try:
            conexao = _conectar()
            canal = conexao.channel()
            declarar_filas(canal)
            canal.basic_qos(prefetch_count=1)
            canal.basic_consume(
                queue=FILA_PEDIDOS,
                on_message_callback=lambda c, m, p, b: processar(c, m, p, b),
                auto_ack=False,
            )
            log.info("ml-worker pronto, aguardando pedidos em %s", FILA_PEDIDOS)
            canal.start_consuming()
        except pika.exceptions.AMQPError:
            log.exception("conexao perdida, reconectando")
            time.sleep(3)


if __name__ == "__main__":
    main()
