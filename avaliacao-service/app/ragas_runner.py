"""Execucao das metricas do RAGAS.

Isolado em um modulo proprio por dois motivos:
  - o `import` do ragas e caro e so acontece quando uma avaliacao e pedida de verdade;
  - os testes substituem `executar` e rodam sem instalar ragas, langchain e datasets.

Honestidade das metricas (mesma regra da V5.3.2): nada e inventado. Sem chave da OpenAI
nenhuma metrica e calculada, e a avaliacao termina como falha explicando o motivo.
"""

import os

# Metricas que so fazem sentido quando o professor fornece a resposta de referencia:
# precisao e recall de contexto comparam o que foi recuperado com essa referencia.
METRICAS_BASICAS = ("faithfulness", "answer_relevancy")
METRICAS_COM_REFERENCIA = ("context_precision", "context_recall")

MODELO_JUIZ_PADRAO = "gpt-4o-mini"
MODELO_EMBEDDING_PADRAO = "text-embedding-3-small"


class SemChaveError(RuntimeError):
    """A OPENAI_API_KEY nao esta configurada: o RAGAS precisa de um LLM juiz."""


def metricas_pedidas(tem_referencia: bool) -> list:
    pedidas = list(METRICAS_BASICAS)
    if tem_referencia:
        pedidas.extend(METRICAS_COM_REFERENCIA)
    return pedidas


def executar(pergunta: str, resposta: str, contextos: list, referencia: str = "") -> dict:
    """Roda o RAGAS e devolve {nome_da_metrica: nota de 0 a 1 ou None}.

    Levanta SemChaveError quando nao ha chave e a excecao original do ragas em qualquer outra falha.
    """
    if not os.getenv("OPENAI_API_KEY", "").strip():
        raise SemChaveError(
            "OPENAI_API_KEY nao configurada. O RAGAS usa um LLM como juiz, entao a avaliacao "
            "so roda com a chave no .env. O restante do sistema continua funcionando sem ela."
        )

    from langchain_openai import ChatOpenAI, OpenAIEmbeddings
    from ragas import evaluate
    from ragas.dataset_schema import EvaluationDataset
    from ragas.embeddings import LangchainEmbeddingsWrapper
    from ragas.llms import LangchainLLMWrapper
    from ragas.metrics import answer_relevancy, context_precision, context_recall, faithfulness

    tem_referencia = bool(referencia and referencia.strip())
    metricas = [faithfulness, answer_relevancy]
    if tem_referencia:
        metricas.extend([context_precision, context_recall])

    # O contrato HTTP mantem os nomes da V5.3.2 (question/answer/contexts/reference) e a traducao
    # para os nomes do ragas 0.2.x acontece aqui. Passar um EvaluationDataset ja no formato novo
    # dispensa o convert_v1_to_v2_dataset que o `evaluate` aplicaria num Dataset do HuggingFace,
    # e deixa explicito no codigo o que cada campo significa para a metrica.
    registro = {
        "user_input": pergunta,
        "response": resposta,
        "retrieved_contexts": list(contextos),
    }
    if tem_referencia:
        registro["reference"] = referencia.strip()

    juiz = LangchainLLMWrapper(
        ChatOpenAI(model=os.getenv("RAGAS_JUDGE_MODEL", MODELO_JUIZ_PADRAO), temperature=0)
    )
    embeddings = LangchainEmbeddingsWrapper(
        OpenAIEmbeddings(model=os.getenv("RAGAS_EMBEDDING_MODEL", MODELO_EMBEDDING_PADRAO))
    )

    resultado = evaluate(
        dataset=EvaluationDataset.from_list([registro]),
        metrics=metricas,
        llm=juiz,
        embeddings=embeddings,
        raise_exceptions=True,
        show_progress=False,
    )

    notas = resultado.scores[0] if resultado.scores else {}
    return {metrica.name: _nota(notas.get(metrica.name)) for metrica in metricas}


def _nota(valor):
    """Converte a nota para float entre 0 e 1; qualquer coisa fora disso vira None (nao se inventa)."""
    if valor is None:
        return None
    try:
        numero = float(valor)
    except (TypeError, ValueError):
        return None
    if numero != numero or numero < 0 or numero > 1:  # numero != numero pega NaN
        return None
    return numero
