"""Corpus e indice de busca do RAG (RF03).

Os documentos institucionais (data/docs/*.md) sao divididos em trechos por secao, indexados com TF-IDF
(scikit-learn) e consultados por similaridade de cosseno. O indice e montado uma vez, em memoria.

Por que TF-IDF e nao embeddings: nao precisa de chave nem de modelo pesado (RNF05, custo baixo), e o
corpus e pequeno e em portugues. Trocar por embeddings depois so muda este arquivo: o contrato de
/rag/search e o mesmo (RNF04).
"""

import os
import re
from dataclasses import dataclass
from pathlib import Path
from threading import Lock

from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity

TAMANHO_MAXIMO_TRECHO = 700

# O scikit-learn nao traz stopwords em portugues. Sem isto, "de", "com", "para" casam com tudo e uma
# pergunta sem relacao com o corpus (ex.: receita de bolo) ainda acharia "resultados". Sem acentos de proposito:
# o vetorizador remove os acentos antes de aplicar a lista.
STOPWORDS_PT = [
    "a", "o", "as", "os", "um", "uma", "uns", "umas", "de", "do", "da", "dos", "das", "em", "no", "na", "nos", "nas",
    "por", "para", "pra", "com", "sem", "sob", "sobre", "ate", "entre", "e", "ou", "mas", "que", "se", "como", "quando",
    "onde", "qual", "quais", "quanto", "quantas", "quantos", "quanta", "eu", "voce", "ele", "ela", "eles", "elas", "nos",
    "meu", "minha", "seu", "sua", "seus", "suas", "isto", "isso", "esse", "essa", "este", "esta", "esses", "essas",
    "ao", "aos", "pelo", "pela", "pelos", "pelas", "ser", "sao", "foi", "ter", "tem", "tenho", "ha", "mais", "menos",
    "muito", "muita", "ja", "tambem", "so", "ainda", "quero", "gostaria", "preciso", "pode", "podem", "deve", "devem",
    "cada", "todo", "toda", "todos", "todas", "outro", "outra", "outros", "outras", "mesmo", "mesma", "seu", "dele", "dela",
]
SCORE_MINIMO = float(os.getenv("RAG_SCORE_MINIMO", "0.08"))


@dataclass(frozen=True)
class Trecho:
    documento: str  # nome do arquivo, usado como fonte citavel
    titulo: str  # titulo do documento
    secao: str
    texto: str


def pasta_documentos() -> Path:
    return Path(os.getenv("DOCS_DIR", str(Path(__file__).resolve().parents[2] / "data" / "docs")))


def dividir(documento: str, conteudo: str) -> list[Trecho]:
    """Um trecho por secao (## ...); secoes longas sao partidas por paragrafo."""
    linhas = conteudo.splitlines()
    titulo = documento
    secao = "Introducao"
    blocos: list[tuple[str, list[str]]] = []
    atual: list[str] = []
    for linha in linhas:
        if linha.startswith("# "):
            titulo = linha[2:].strip()
        elif linha.startswith("## "):
            blocos.append((secao, atual))
            secao, atual = linha[3:].strip(), []
        else:
            atual.append(linha)
    blocos.append((secao, atual))

    trechos: list[Trecho] = []
    for nome_secao, texto_linhas in blocos:
        texto = re.sub(r"\n{2,}", "\n\n", "\n".join(texto_linhas)).strip()
        if not texto:
            continue
        acumulado = ""
        for paragrafo in texto.split("\n\n"):
            if acumulado and len(acumulado) + len(paragrafo) > TAMANHO_MAXIMO_TRECHO:
                trechos.append(Trecho(documento, titulo, nome_secao, acumulado.strip()))
                acumulado = ""
            acumulado += paragrafo + "\n\n"
        if acumulado.strip():
            trechos.append(Trecho(documento, titulo, nome_secao, acumulado.strip()))
    return trechos


class Indice:
    def __init__(self, trechos: list[Trecho]):
        self.trechos = trechos
        # titulo e secao entram no texto indexado: ajudam a achar o trecho certo ("DevOps", "pre-requisitos").
        textos = [f"{t.titulo}. {t.secao}. {t.texto}" for t in trechos]
        self._vetorizador = TfidfVectorizer(strip_accents="unicode", lowercase=True, sublinear_tf=True,
                                            ngram_range=(1, 2), stop_words=STOPWORDS_PT)
        self._matriz = self._vetorizador.fit_transform(textos) if textos else None

    def buscar(self, consulta: str, k: int) -> list[dict]:
        if self._matriz is None or not consulta.strip():
            return []
        pontuacao = cosine_similarity(self._vetorizador.transform([consulta]), self._matriz)[0]
        ordem = pontuacao.argsort()[::-1]
        resultados = []
        for indice in ordem:
            if len(resultados) >= k or pontuacao[indice] < SCORE_MINIMO:
                break
            t = self.trechos[indice]
            resultados.append(
                {
                    "documento": t.documento,
                    "titulo": t.titulo,
                    "secao": t.secao,
                    "trecho": t.texto,
                    "score": round(float(pontuacao[indice]), 4),
                }
            )
        return resultados


_trava = Lock()
_indice: Indice | None = None


def carregar(pasta: Path | None = None) -> Indice:
    trechos: list[Trecho] = []
    for arquivo in sorted((pasta or pasta_documentos()).glob("*.md")):
        trechos.extend(dividir(arquivo.name, arquivo.read_text(encoding="utf-8")))
    return Indice(trechos)


def indice() -> Indice:
    global _indice
    if _indice is None:
        with _trava:
            if _indice is None:
                _indice = carregar()
    return _indice


def reiniciar() -> None:
    """Descarta o indice (para testes ou para recarregar documentos novos)."""
    global _indice
    with _trava:
        _indice = None
