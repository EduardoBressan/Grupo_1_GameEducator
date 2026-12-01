"""Pacote A (RF02/RNF01): testes do classificador de competencia."""

import time

import pytest
from fastapi.testclient import TestClient

from app.classificacao import dataset, modelo, treino
from app.main import app

cliente = TestClient(app)

INICIANTE = {
    "meses_experiencia": 1, "cursos_concluidos": 0, "media_avaliacoes": 3.0,
    "horas_estudo_semana": 1, "conhece_rest": False, "conhece_bd": False,
}
AVANCADO = {
    "meses_experiencia": 48, "cursos_concluidos": 14, "media_avaliacoes": 9.5,
    "horas_estudo_semana": 25, "conhece_rest": True, "conhece_bd": True,
}


@pytest.fixture(autouse=True)
def modelo_em_pasta_temporaria(tmp_path, monkeypatch):
    """Cada teste treina e usa o proprio modelo numa pasta temporaria (nunca toca em /models)."""
    monkeypatch.setenv("MODEL_DIR", str(tmp_path))
    modelo._cache.update(mtime=None, modelo=None, meta=None)
    treino.treinar()
    yield
    modelo._cache.update(mtime=None, modelo=None, meta=None)


def test_dataset_e_deterministico():
    x1, y1 = dataset.gerar()
    x2, y2 = dataset.gerar()

    assert (x1 == x2).all() and (y1 == y2).all()
    assert set(y1) == set(dataset.NIVEIS)


def test_treino_atinge_acuracia_minima_no_conjunto_de_teste():
    meta = treino.treinar()

    assert meta["acuracia_teste"] >= 0.85
    assert meta["f1_macro_teste"] >= 0.85
    assert meta["dados"] == "sinteticos"
    assert sum(meta["amostras"].values()) == 2000


def test_classifica_perfil_iniciante_e_avancado():
    assert cliente.post("/classificar", json=INICIANTE).json()["nivel"] == "INICIANTE"
    assert cliente.post("/classificar", json=AVANCADO).json()["nivel"] == "AVANCADO"


def test_contrato_da_resposta_que_o_core_espera():
    corpo = cliente.post("/classificar", json=AVANCADO).json()

    assert set(corpo) == {"nivel", "probabilidades", "modelo"}
    assert set(corpo["probabilidades"]) == set(dataset.NIVEIS)
    assert abs(sum(corpo["probabilidades"].values()) - 1.0) < 0.01
    assert corpo["modelo"]["algoritmo"] == "LogisticRegression"
    assert corpo["modelo"]["versao"]


def test_rejeita_entrada_invalida():
    assert cliente.post("/classificar", json={**AVANCADO, "media_avaliacoes": 11}).status_code == 422
    assert cliente.post("/classificar", json={**AVANCADO, "meses_experiencia": -1}).status_code == 422
    assert cliente.post("/classificar", json={"meses_experiencia": 3}).status_code == 422


def test_sem_modelo_responde_503_e_nao_cai(tmp_path, monkeypatch):
    monkeypatch.setenv("MODEL_DIR", str(tmp_path / "vazio"))
    modelo._cache.update(mtime=None, modelo=None, meta=None)

    assert cliente.post("/classificar", json=AVANCADO).status_code == 503
    assert cliente.get("/modelo").status_code == 404


def test_api_recarrega_o_modelo_quando_o_worker_grava_um_novo():
    versao_antiga = cliente.get("/modelo").json()["versao"]
    time.sleep(1.1)  # a versao e o horario em segundos

    treino.treinar(semente=7)  # o que o ml-worker faz ao concluir um treinamento

    assert cliente.get("/modelo").json()["versao"] != versao_antiga
    assert cliente.get("/modelo").json()["semente"] == 7


def test_rotas_antigas_continuam_funcionando():
    assert cliente.get("/health").json()["status"] == "ok"
    assert len(cliente.get("/recomendacoes/3").json()["cursos"]) == 3
