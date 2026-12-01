"""Pacote B (RF05/RNF02): o worker sem broker, com canal falso."""

import json
from types import SimpleNamespace

import pytest

from app import worker


class CanalFalso:
    def __init__(self):
        self.publicadas = []  # (fila, corpo, headers)
        self.acks = []
        self.nacks = []

    def basic_publish(self, exchange, routing_key, body, properties):
        self.publicadas.append((routing_key, json.loads(body), properties.headers))

    def basic_ack(self, delivery_tag):
        self.acks.append(delivery_tag)

    def basic_nack(self, delivery_tag, requeue):
        self.nacks.append((delivery_tag, requeue))


METODO = SimpleNamespace(delivery_tag=7)


def props(tentativa=None):
    return SimpleNamespace(headers={"x-tentativa": tentativa} if tentativa else {})


def pedido(**extra):
    return json.dumps({"id": "abc", "semente": 5, **extra}).encode()


def status_publicados(canal):
    return [c["status"] for fila, c, _ in canal.publicadas if fila == worker.FILA_RESULTADOS]


def test_sucesso_avisa_em_execucao_depois_concluido_e_so_entao_confirma():
    canal = CanalFalso()
    chamadas = []

    def treinar_falso(semente):
        chamadas.append(semente)
        assert canal.acks == []  # o ack so acontece DEPOIS de treinar
        return {"versao": "v9", "acuracia_teste": 0.9, "f1_macro_teste": 0.88}

    worker.processar(canal, METODO, props(), pedido(), treinar=treinar_falso)

    assert chamadas == [5]
    assert status_publicados(canal) == ["EM_EXECUCAO", "CONCLUIDO"]
    concluido = canal.publicadas[-1][1]
    assert concluido["versaoModelo"] == "v9" and concluido["acuraciaTeste"] == 0.9
    assert canal.acks == [7] and canal.nacks == []


def test_falha_antes_do_limite_reenfileira_com_tentativa_incrementada():
    canal = CanalFalso()

    def quebra(semente):
        raise RuntimeError("boom")

    worker.processar(canal, METODO, props(tentativa=1), pedido(), treinar=quebra)

    reenvio = [p for p in canal.publicadas if p[0] == worker.FILA_PEDIDOS]
    assert len(reenvio) == 1 and reenvio[0][2] == {"x-tentativa": 2}
    assert "FALHOU" not in status_publicados(canal)
    assert canal.acks == [7] and canal.nacks == []


def test_esgotadas_as_tentativas_avisa_falhou_e_manda_para_a_dlq():
    canal = CanalFalso()

    def quebra(semente):
        raise RuntimeError("boom")

    worker.processar(canal, METODO, props(tentativa=worker.MAX_TENTATIVAS), pedido(), treinar=quebra)

    assert status_publicados(canal)[-1] == "FALHOU"
    assert "boom" in canal.publicadas[-1][1]["erro"]
    assert canal.nacks == [(7, False)]  # requeue=False + DLX = DLQ
    assert canal.acks == []
    assert not [p for p in canal.publicadas if p[0] == worker.FILA_PEDIDOS]


@pytest.mark.parametrize("lixo", [b"nao e json", b"{}", b"[1,2]", b'{"semente": 1}'])
def test_mensagem_invalida_vai_direto_para_a_dlq_sem_treinar(lixo):
    canal = CanalFalso()

    worker.processar(canal, METODO, props(), lixo, treinar=lambda semente: pytest.fail("nao deveria treinar"))

    assert canal.nacks == [(7, False)]
    assert canal.publicadas == []


def test_simulacao_de_falha_so_vale_quando_habilitada(monkeypatch):
    canal = CanalFalso()
    monkeypatch.setattr(worker, "PERMITE_SIMULACAO", False)
    worker.processar(canal, METODO, props(), pedido(simularFalha=True),
                     treinar=lambda semente: {"versao": "v", "acuracia_teste": 1, "f1_macro_teste": 1})
    assert status_publicados(canal)[-1] == "CONCLUIDO"  # ignorou a simulacao

    canal = CanalFalso()
    monkeypatch.setattr(worker, "PERMITE_SIMULACAO", True)
    worker.processar(canal, METODO, props(tentativa=worker.MAX_TENTATIVAS), pedido(simularFalha=True),
                     treinar=lambda semente: pytest.fail("nao deveria treinar"))
    assert status_publicados(canal)[-1] == "FALHOU"


def test_treino_real_pelo_worker_grava_modelo_novo(tmp_path, monkeypatch):
    """Sem fake: o worker chama o treino de verdade e o arquivo do modelo aparece."""
    monkeypatch.setenv("MODEL_DIR", str(tmp_path))
    canal = CanalFalso()

    worker.processar(canal, METODO, props(), pedido())

    assert status_publicados(canal) == ["EM_EXECUCAO", "CONCLUIDO"]
    assert (tmp_path / "competencia.joblib").exists()
    assert canal.acks == [7]
