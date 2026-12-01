# Pacote C — RF03 (recomendacao com RAG) + RNF04 (evolucao independente dos componentes de IA)

## Como o RAG foi dividido entre dois servicos
| Etapa | Onde | Por que ali |
|---|---|---|
| **R**ecuperacao | `ia-service` (FastAPI): `GET /rag/search` | o ecossistema de busca/ML e Python; TF-IDF do scikit-learn, sem chave e sem custo (RNF05) |
| **A**umento do prompt | `agent-service`, classe `PromptRecomendacao` | e regra de negocio: monta contexto, perfil e defesas; fica no dominio e e testavel sem LLM |
| **G**eracao | `agent-service` (Spring AI `ChatClient`) | e o servico de IA generativa da AF |

Corpus: `ia-service/data/docs/*.md` (6 documentos institucionais: 4 trilhas + 2 politicas), divididos por secao.
Cada resposta cita as fontes (`[1]`, `[2]`) com documento, secao e score; o front mostra o trecho ao clicar.

## Como o RNF04 e atendido
- O nucleo do modulo so conhece as portas `DocumentSearchPort`, `AiGenerationPort` e `PerfilPort`.
  `FronteiraRecomendacaoTest` falha se o nucleo importar Spring AI, HTTP ou **sequer mencionar o nome de um provedor**.
- Dois adapters de geracao mutuamente exclusivos por configuracao (`llm.mode`): `GeracaoStub` (padrao, sem custo)
  e `GeracaoSpringAi`. Trocar de provedor ou de modelo nao toca no caso de uso.
- O **Core nao tem nenhuma dependencia de IA** (nada de `spring-ai` no `pom.xml` da raiz): os componentes de IA
  sobem, caem e sao reconstruidos sozinhos.
- Degradacao em camadas, sem erro para o usuario:

| Situacao | Origem da resposta | O que o usuario ve |
|---|---|---|
| tudo no ar | `RAG_LLM` | texto gerado + fontes |
| gerador fora | `RAG_SEM_LLM` | os trechos recuperados, com aviso |
| busca fora | `INDISPONIVEL` | aviso; cadastro e matricula seguem |
| nada relevante | `SEM_RESULTADOS` | diz que nao encontrou (nao inventa) |

## Seguranca da geracao (reforca o RNF03)
- Instrucoes so no prompt de sistema; documentos e pedido do usuario entram como **dados delimitados**, e o
  sistema manda ignorar ordens escritas dentro deles.
- O texto do usuario e dos documentos passa por `neutralizar()`, que remove os delimitadores: nem o usuario
  nem um documento conseguem "fechar o bloco" e virar instrucao (testado em `defendeDePromptInjection`).
- Ao prompt vao **somente titulos de cursos**, nunca nome ou e-mail: minimizacao de dado pessoal.
- O perfil e lido no Core **com o token do proprio usuario**, entao a regra de dono do Core tambem vale aqui.

## Custo (RNF05)
`max-tokens` limitado no `application.yml`, prompt curto (4 trechos), resposta pedida com no maximo 120 palavras
e cache em memoria por 5 min (`cache.recomendacao-ttl-segundos`) para nao pagar duas vezes pelo mesmo pedido.

## Como demonstrar (video)
1. Aba "Recomendacao (RAG)": pedir uma trilha, abrir uma fonte e mostrar o trecho que embasou a resposta.
2. `powershell -ExecutionPolicy Bypass -File scripts\teste-rnf04.ps1` (ou `bash scripts/teste-rnf04.sh`).
3. Com a chave no `.env` e `LLM_MODE=openai`: `docker compose up -d --force-recreate agent-service` e repetir
   o pedido — muda so o campo `modoLlm`, de `stub` para `openai`.

## Testes
- Python: `cd ia-service && pytest` (`tests/test_rag.py`, 11 casos: documento certo por pergunta, acentos,
  ordenacao por score, assunto fora do corpus, divisao em secoes, validacao)
- Java: `RecomendacaoServiceTest` (14 casos: caminho feliz, prompt, injection, degradacoes, cache, acesso),
  `DocumentSearchHttpTest` (servidor falso: ok, codificacao da URL, fora do ar, lento, 500, lista vazia),
  `GeracaoStubTest`, `FronteiraRecomendacaoTest` (arquitetura/RNF04)

## Limitacoes (declarar no video)
- Recuperacao por TF-IDF, nao por embeddings: nao captura sinonimos ("entrega continua" x "CD"). Trocar e mexer
  so em `ia-service/app/rag/corpus.py`, porque o contrato de `/rag/search` nao muda.
- Cache em memoria e por instancia: com mais de uma replica do agent-service, o acerto de cache cai (usar Redis).
- Corpus pequeno e fixo na imagem; nao ha upload de documento pela interface.
- Sem reranking. A avaliacao de qualidade com RAGAS existe (RF06, `docs/af/pacote-f-ragas.md`),
  mas e sob demanda, uma execucao por vez, e nao automatica a cada resposta.
