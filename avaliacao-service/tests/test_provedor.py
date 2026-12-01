"""Testes da escolha do provedor do LLM juiz (OpenAI ou Gemini pelo endpoint compativel).

Precisam do ragas e do langchain instalados (vem do requirements.txt); sem eles, sao pulados.
Nenhum teste sai para a internet: um servidor HTTP local faz o papel da API e guarda os pedidos.
"""

import asyncio
import json
import threading
from http.server import BaseHTTPRequestHandler, HTTPServer

import pytest

pytest.importorskip("ragas")
pytest.importorskip("langchain_openai")

from langchain_core.prompt_values import StringPromptValue  # noqa: E402
from langchain_openai import ChatOpenAI, OpenAIEmbeddings  # noqa: E402

from app import ragas_runner  # noqa: E402

GEMINI = "https://generativelanguage.googleapis.com/v1beta/openai"


@pytest.fixture()
def api_falsa():
    """API compativel com a da OpenAI que responde o pedido e guarda o corpo recebido."""
    pedidos = []

    class Tratador(BaseHTTPRequestHandler):
        def do_POST(self):
            corpo = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
            pedidos.append({"caminho": self.path, "corpo": corpo})
            if self.path.endswith("/embeddings"):
                resposta = {"object": "list", "model": corpo["model"],
                            "data": [{"object": "embedding", "index": 0, "embedding": [0.1, 0.2]}],
                            "usage": {"prompt_tokens": 1, "total_tokens": 1}}
            else:
                n = corpo.get("n") or 1
                resposta = {"id": "x", "object": "chat.completion", "created": 0,
                            "model": corpo["model"],
                            "choices": [{"index": i, "finish_reason": "stop",
                                         "message": {"role": "assistant", "content": f"r{i}"}}
                                        for i in range(n)],
                            "usage": {"prompt_tokens": 1, "completion_tokens": 1, "total_tokens": 2}}
            dados = json.dumps(resposta).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(dados)))
            self.end_headers()
            self.wfile.write(dados)

        def log_message(self, *args):
            pass

    servidor = HTTPServer(("127.0.0.1", 0), Tratador)
    threading.Thread(target=servidor.serve_forever, daemon=True).start()
    yield f"http://127.0.0.1:{servidor.server_port}/v1beta/openai", pedidos
    servidor.shutdown()


def _llm(base_url):
    return ChatOpenAI(model="modelo-teste", api_key="chave-teste", base_url=base_url,
                      temperature=0, max_retries=0)


def test_sem_base_url_usa_a_openai(monkeypatch):
    monkeypatch.delenv("OPENAI_BASE_URL", raising=False)
    assert ragas_runner.endereco_da_api() is None
    monkeypatch.setenv("OPENAI_BASE_URL", "   ")
    assert ragas_runner.endereco_da_api() is None


def test_com_base_url_usa_o_endereco_informado(monkeypatch):
    monkeypatch.setenv("OPENAI_BASE_URL", f" {GEMINI} ")
    assert ragas_runner.endereco_da_api() == GEMINI


def test_na_openai_pede_as_tres_respostas_de_uma_vez(api_falsa):
    """Comportamento padrao do ragas, mantido para a OpenAI: uma chamada com n=3."""
    endereco, pedidos = api_falsa
    juiz = ragas_runner.criar_juiz(_llm(endereco), uma_resposta_por_chamada=False)

    resultado = juiz.generate_text(StringPromptValue(text="pergunta"), n=3)

    assert len(resultado.generations[0]) == 3
    assert [p["corpo"].get("n") for p in pedidos] == [3]


def test_fora_da_openai_nunca_pede_mais_de_uma_resposta(api_falsa):
    """O Gemini recusa n > 1 com erro 400: as 3 respostas viram 3 chamadas de uma."""
    endereco, pedidos = api_falsa
    juiz = ragas_runner.criar_juiz(_llm(endereco), uma_resposta_por_chamada=True)

    resultado = juiz.generate_text(StringPromptValue(text="pergunta"), n=3)

    assert len(resultado.generations[0]) == 3
    assert len(pedidos) == 3
    assert all((p["corpo"].get("n") or 1) == 1 for p in pedidos)
    # mesma temperatura que o ragas usaria pedindo as 3 de uma vez (respostas variadas)
    assert all(p["corpo"]["temperature"] == pytest.approx(0.3) for p in pedidos)


def test_fora_da_openai_tambem_no_modo_assincrono(api_falsa):
    endereco, pedidos = api_falsa
    juiz = ragas_runner.criar_juiz(_llm(endereco), uma_resposta_por_chamada=True)

    resultado = asyncio.run(juiz.agenerate_text(StringPromptValue(text="pergunta"), n=3))

    assert len(resultado.generations[0]) == 3
    assert len(pedidos) == 3
    assert all((p["corpo"].get("n") or 1) == 1 for p in pedidos)


def test_embeddings_fora_da_openai_mandam_texto_e_nao_tokens(api_falsa):
    """Com check_embedding_ctx_length=False o texto vai como texto, que e o que o Gemini aceita."""
    endereco, pedidos = api_falsa
    embeddings = OpenAIEmbeddings(model="emb-teste", api_key="chave-teste", base_url=endereco,
                                  check_embedding_ctx_length=False, max_retries=0)

    embeddings.embed_query("trilha de dados")

    assert pedidos[0]["caminho"] == "/v1beta/openai/embeddings"
    assert pedidos[0]["corpo"]["input"] in ("trilha de dados", ["trilha de dados"])
