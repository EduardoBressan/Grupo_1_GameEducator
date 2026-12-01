"""Testes do avaliacao-service.

Rodam sem ragas, langchain e OpenAI: a execucao das metricas e substituida.
O que se verifica aqui e o contrato e a honestidade do servico, nao a nota que o LLM daria.
"""

import os
import time

import pytest
from fastapi.testclient import TestClient


@pytest.fixture()
def cliente(tmp_path, monkeypatch):
    monkeypatch.setenv("AVALIACAO_DIR", str(tmp_path / "experimentos"))
    from app.main import app

    return TestClient(app)


def _esperar(cliente, avaliacao_id, status_final, tentativas=50):
    for _ in range(tentativas):
        corpo = cliente.get(f"/experiments/{avaliacao_id}").json()
        if corpo["status"] == status_final:
            return corpo
        time.sleep(0.02)
    pytest.fail(f"a avaliacao nao chegou em {status_final}: {corpo}")


PEDIDO = {
    "trace_id": "7",
    "question": "Quero evoluir em DevOps, por onde comeco?",
    "answer": "Comece pela trilha de DevOps, modulo de containers.",
    "contexts": ["Trilha DevOps / Containers: Docker e Compose do basico ao avancado."],
}


def test_health_responde_ok(cliente):
    assert cliente.get("/health").json()["status"] == "ok"


def test_inicia_avaliacao_e_devolve_202_com_id(cliente, monkeypatch):
    monkeypatch.setattr("app.ragas_runner.executar",
                        lambda **_: {"faithfulness": 0.9, "answer_relevancy": 0.8})
    resposta = cliente.post("/experiments/run", json=PEDIDO)

    assert resposta.status_code == 202
    assert resposta.json()["status"] == "executando"
    assert resposta.json()["id"]


def test_sem_referencia_pede_so_as_duas_metricas_basicas(cliente, monkeypatch):
    monkeypatch.setattr("app.ragas_runner.executar",
                        lambda **_: {"faithfulness": 0.9, "answer_relevancy": 0.8})
    identificador = cliente.post("/experiments/run", json=PEDIDO).json()["id"]

    corpo = _esperar(cliente, identificador, "concluida")
    assert corpo["metricas_pedidas"] == ["faithfulness", "answer_relevancy"]
    assert corpo["referencia_informada"] is False
    assert corpo["notas"] == {"faithfulness": 0.9, "answer_relevancy": 0.8}


def test_com_referencia_pede_as_quatro_metricas(cliente, monkeypatch):
    monkeypatch.setattr("app.ragas_runner.executar", lambda **_: {
        "faithfulness": 1.0, "answer_relevancy": 0.7,
        "context_precision": 0.95, "context_recall": 0.6})
    pedido = dict(PEDIDO, reference="A trilha de DevOps comeca pelo modulo de containers.")

    identificador = cliente.post("/experiments/run", json=pedido).json()["id"]

    corpo = _esperar(cliente, identificador, "concluida")
    assert corpo["metricas_pedidas"] == [
        "faithfulness", "answer_relevancy", "context_precision", "context_recall"]
    assert corpo["referencia_informada"] is True


def test_referencia_em_branco_nao_conta_como_referencia(cliente, monkeypatch):
    monkeypatch.setattr("app.ragas_runner.executar", lambda **_: {"faithfulness": 0.5})
    identificador = cliente.post("/experiments/run", json=dict(PEDIDO, reference="   ")).json()["id"]

    corpo = _esperar(cliente, identificador, "concluida")
    assert corpo["referencia_informada"] is False
    assert len(corpo["metricas_pedidas"]) == 2


def test_sem_chave_a_avaliacao_falha_dizendo_o_motivo(cliente, monkeypatch):
    from app import ragas_runner

    monkeypatch.delenv("OPENAI_API_KEY", raising=False)
    identificador = cliente.post("/experiments/run", json=PEDIDO).json()["id"]

    corpo = _esperar(cliente, identificador, "falhou")
    assert corpo["motivo"] == "SEM_CHAVE"
    assert "OPENAI_API_KEY" in corpo["erro"]
    assert corpo["notas"] == {}  # nao inventa nota nenhuma
    assert ragas_runner.METRICAS_BASICAS  # o modulo importa sem o ragas instalado


def test_falha_do_ragas_vira_status_falhou_com_a_causa(cliente, monkeypatch):
    def explode(**_):
        raise ValueError("insufficient_quota")

    monkeypatch.setattr("app.ragas_runner.executar", explode)
    identificador = cliente.post("/experiments/run", json=PEDIDO).json()["id"]

    corpo = _esperar(cliente, identificador, "falhou")
    assert corpo["motivo"] == "ERRO"
    assert "insufficient_quota" in corpo["erro"]


def test_identificador_invalido_devolve_400(cliente):
    assert cliente.get("/experiments/nao-e-uuid").status_code == 400


def test_avaliacao_inexistente_devolve_404(cliente):
    assert cliente.get("/experiments/3f1d0c5e-0000-4000-8000-000000000000").status_code == 404


def test_pedido_sem_contexto_e_recusado(cliente):
    assert cliente.post("/experiments/run", json=dict(PEDIDO, contexts=[])).status_code == 422


def test_pedido_com_resposta_vazia_e_recusado(cliente):
    assert cliente.post("/experiments/run", json=dict(PEDIDO, answer="")).status_code == 422


def test_listagem_traz_a_mais_recente_primeiro(cliente, monkeypatch):
    monkeypatch.setattr("app.ragas_runner.executar", lambda **_: {"faithfulness": 1.0})
    primeiro = cliente.post("/experiments/run", json=PEDIDO).json()["id"]
    time.sleep(0.01)
    segundo = cliente.post("/experiments/run", json=dict(PEDIDO, trace_id="8")).json()["id"]
    _esperar(cliente, segundo, "concluida")

    lista = cliente.get("/experiments").json()
    identificadores = [a["id"] for a in lista]
    assert identificadores.index(segundo) < identificadores.index(primeiro)


def test_metricas_pedidas_segue_a_presenca_de_referencia():
    from app import ragas_runner

    assert ragas_runner.metricas_pedidas(False) == ["faithfulness", "answer_relevancy"]
    assert ragas_runner.metricas_pedidas(True) == [
        "faithfulness", "answer_relevancy", "context_precision", "context_recall"]


@pytest.mark.parametrize("valor,esperado", [
    (0.75, 0.75), (0, 0.0), (1, 1.0),
    (None, None), ("", None), ("texto", None),
    (1.5, None), (-0.1, None), (float("nan"), None),
])
def test_nota_so_aceita_numero_entre_zero_e_um(valor, esperado):
    from app.ragas_runner import _nota

    assert _nota(valor) == esperado


def test_sem_chave_nao_importa_o_ragas(monkeypatch):
    """A verificacao da chave vem ANTES do import pesado: falha rapido e sem baixar modelo."""
    from app import ragas_runner

    monkeypatch.setenv("OPENAI_API_KEY", "   ")
    with pytest.raises(ragas_runner.SemChaveError):
        ragas_runner.executar(pergunta="p", resposta="r", contextos=["c"])


def test_avaliacao_fica_salva_em_disco(cliente, monkeypatch, tmp_path):
    monkeypatch.setattr("app.ragas_runner.executar", lambda **_: {"faithfulness": 1.0})
    identificador = cliente.post("/experiments/run", json=PEDIDO).json()["id"]
    _esperar(cliente, identificador, "concluida")

    arquivo = tmp_path / "experimentos" / f"{identificador}.json"
    assert arquivo.exists()
    assert os.path.getsize(arquivo) > 0
