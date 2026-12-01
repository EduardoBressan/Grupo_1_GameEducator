"""Pacote C (RF03): a recuperacao do RAG acha o documento certo e nao inventa resultado."""

import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.rag import corpus

cliente = TestClient(app)


def buscar(q, k=4):
    resposta = cliente.get("/rag/search", params={"q": q, "k": k})
    assert resposta.status_code == 200
    return resposta.json()["resultados"]


def test_corpus_carrega_todos_os_documentos():
    corpo = cliente.get("/rag/documentos").json()

    assert "trilha-devops.md" in corpo["documentos"]
    assert len(corpo["documentos"]) == 6
    assert corpo["trechos"] >= 15


@pytest.mark.parametrize(
    "pergunta, documento_esperado",
    [
        ("quero aprender CI/CD e pipelines com docker", "trilha-devops.md"),
        ("curso de design de interfaces e acessibilidade", "trilha-design.md"),
        ("como funciona SEO e marketing digital", "trilha-marketing.md"),
        ("arquitetura hexagonal e microsservicos", "trilha-desenvolvimento.md"),
        ("quantas horas de estudo por semana eu tenho direito", "politica-capacitacao.md"),
        ("o assistente acessa dados de outro colaborador", "politica-dados-ia.md"),
    ],
)
def test_o_melhor_resultado_vem_do_documento_certo(pergunta, documento_esperado):
    resultados = buscar(pergunta)

    assert resultados, "deveria achar algo"
    assert resultados[0]["documento"] == documento_esperado


def test_ignora_acentos_e_maiusculas():
    assert buscar("INTEGRAÇÃO CONTÍNUA")[0]["documento"] == buscar("integracao continua")[0]["documento"]


def test_contrato_dos_resultados_e_ordenacao_por_score():
    resultados = buscar("testes automatizados", k=3)

    assert len(resultados) <= 3
    assert set(resultados[0]) == {"documento", "titulo", "secao", "trecho", "score"}
    scores = [r["score"] for r in resultados]
    assert scores == sorted(scores, reverse=True)
    assert all(0 < s <= 1 for s in scores)


def test_assunto_fora_do_corpus_nao_devolve_resultado():
    assert buscar("receita de bolo de chocolate com cobertura") == []


def test_validacao_da_consulta():
    assert cliente.get("/rag/search", params={"q": "a"}).status_code == 422
    assert cliente.get("/rag/search", params={"q": "devops", "k": 99}).status_code == 422
    assert cliente.get("/rag/search").status_code == 422


def test_divisao_em_secoes_e_titulo_do_documento():
    trechos = corpus.dividir("x.md", "# Titulo X\n\n## Parte A\n\nTexto A.\n\n## Parte B\n\nTexto B.\n")

    assert [(t.titulo, t.secao) for t in trechos] == [("Titulo X", "Parte A"), ("Titulo X", "Parte B")]


def test_secao_longa_e_partida_em_trechos_menores():
    paragrafos = "\n\n".join(f"Paragrafo numero {i} com bastante texto para ocupar espaco. " * 4 for i in range(12))
    trechos = corpus.dividir("x.md", f"# T\n\n## Longa\n\n{paragrafos}\n")

    assert len(trechos) > 1
    assert all(len(t.texto) <= corpus.TAMANHO_MAXIMO_TRECHO + 400 for t in trechos)


def test_pasta_vazia_nao_quebra(tmp_path):
    indice = corpus.carregar(tmp_path)

    assert indice.buscar("qualquer coisa", 3) == []


def test_contrato_antigo_de_recomendacoes_continua():
    assert cliente.get("/health").json()["status"] == "ok"
    assert len(cliente.get("/recomendacoes/1").json()["cursos"]) == 3
