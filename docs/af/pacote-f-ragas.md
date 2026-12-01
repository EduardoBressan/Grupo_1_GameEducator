# Pacote F — RF06: avaliacao da qualidade do RAG com RAGAS

## Por que existe
O RF03 responde com texto gerado por IA. Sem medicao, dizer que "a resposta ficou boa" e opiniao.
O RAGAS mede isso com um LLM no papel de juiz, e e o mesmo caminho que a disciplina mostra na V5.3.2
(servico FastAPI de avaliacao, consultado pelo backend).

## As quatro metricas

| Metrica | O que responde | Precisa de referencia? |
|---|---|---|
| `faithfulness` (fidelidade) | a resposta se apoia nos trechos recuperados, ou o modelo inventou? | nao |
| `answer_relevancy` (relevancia) | a resposta responde a pergunta que foi feita? | nao |
| `context_precision` (precisao do contexto) | os trechos recuperados eram mesmo os uteis? | **sim** |
| `context_recall` (recall do contexto) | a recuperacao trouxe tudo que era preciso? | **sim** |

A resposta de referencia e escrita por uma pessoa (o professor, no material da disciplina) e e opcional:
sem ela, so as duas primeiras sao calculadas, e a tela diz que as outras duas nao foram pedidas.

## Como ficou dividido

| Parte | Onde | Papel |
|---|---|---|
| Evidencia da execucao | `agent-service`, `avaliacao/ExecucaoRag` | guarda pergunta, trechos recuperados e resposta de cada execucao do RAG |
| Caso de uso | `avaliacao/AvaliacaoService` | regra de dono, limpeza da referencia, inicia e consulta a avaliacao |
| Portas | `RegistroDeExecucoes`, `AvaliadorRagPort` | o nucleo nao sabe que o avaliador e HTTP, nem que o framework e o RAGAS |
| Adapters | `AvaliadorRagHttp`, `RegistroDeExecucoesEmMemoria` | unicos que conhecem infraestrutura |
| Calculo das metricas | `avaliacao-service` (FastAPI + RAGAS) | container proprio, com as dependencias pesadas |
| Tela | `frontend/js/tab-avaliacao.js` | lista as execucoes, pede a avaliacao e desenha as barras |

## Contrato (o mesmo da V5.3.2)

| Metodo | Rota | Resposta |
|---|---|---|
| POST | `/experiments/run` | `202` com `{id, status}` — o calculo roda em segundo plano |
| GET | `/experiments/{id}` | estado e notas da avaliacao |
| GET | `/experiments` | ultimas 50 avaliacoes |
| GET | `/health` | sonda do compose |

No corpo do POST os campos mantem os nomes da V5.3.2 (`question`, `answer`, `contexts`, `reference`).
A traducao para os nomes que o `ragas` 0.2.x usa por dentro (`user_input`, `response`,
`retrieved_contexts`, `reference`) acontece em `app/ragas_runner.py`, em um lugar so.

Pela borda do GameEducator (Gateway), o que o front usa e:

| Metodo | Rota | Quem pode |
|---|---|---|
| GET | `/api/v1/avaliacoes/execucoes` | o dono; ADMIN ve todas |
| POST | `/api/v1/avaliacoes` | o dono da execucao — devolve `202` |
| GET | `/api/v1/avaliacoes/{id}` | o dono da execucao |

## Honestidade das metricas (regra que vale nos dois lados)
- Sem `OPENAI_API_KEY`, nenhuma metrica e calculada: a avaliacao termina como `falhou` com motivo
  `SEM_CHAVE`, e a tela explica que falta a chave. **Nunca aparece zero no lugar de "nao medido".**
- Metrica sem nota numerica entre 0 e 1 (nula, texto, `NaN`, fora da faixa) e descartada e aparece como
  "nao calculada". Testado em `test_avaliacao.py` e em `AvaliadorRagHttpTest`.
- A tela separa tres coisas diferentes: metrica **nao pedida** (falta referencia), metrica **pedida sem
  nota** e **falha da avaliacao**.
- O limiar de 70% desenhado na barra e didatico, para leitura, e nao uma meta de negocio.

## Protecao de dados (reforca o RNF03)
- A execucao guarda a pergunta e a resposta do colaborador. Por isso o acesso e **so do dono**; execucao de
  outro usuario responde **404**, e nao 403, para nao confirmar que ela existe (mesma regra das propostas).
- O caso de uso **nao registra em log** a pergunta, a resposta nem os trechos; so identificadores.
  `FronteiraAvaliacaoTest` falha se algum `LOG.*` passar a imprimir esse conteudo.
- O registro fica **em memoria** (200 execucoes mais recentes), de proposito: dado sensivel com vida curta.
- O `avaliacao-service` nao e exposto pelo Gateway; so o `agent-service` fala com ele, pela rede interna.

## Custo (RNF05)
- A avaliacao e **sob demanda**: so roda quando alguem clica. Avaliar toda recomendacao multiplicaria o
  custo por usuario para medir sempre a mesma coisa.
- Uma avaliacao faz varias chamadas ao LLM juiz (uma ou mais por metrica), e por isso leva dezenas de
  segundos. Nada disso entra no caminho da resposta ao usuario (RNF01).
- O modelo juiz e configuravel (`RAGAS_JUDGE_MODEL`, padrao `gpt-4o-mini`).

## Testes

| Arquivo | Casos | O que garante |
|---|---|---|
| `avaliacao-service/tests/test_avaliacao.py` | 24 | contrato, metricas pedidas conforme a referencia, falha sem chave, nota invalida virando `None`, persistencia |
| `avaliacao-service/tests/test_provedor.py` | 6 | escolha do provedor (OpenAI ou Gemini), uma resposta por chamada fora da OpenAI, embeddings enviados como texto |
| `AvaliacaoServiceTest` | 16 | regra de dono (404 para os outros), limpeza da referencia, limite de tamanho, avaliador fora do ar |
| `AvaliadorRagHttpTest` | 9 | corpo enviado no contrato da V5.3.2, leitura do resultado, nota invalida descartada, timeout |
| `RegistroDeExecucoesEmMemoriaTest` | 7 | separacao por usuario, ordenacao, vinculo avaliacao-execucao, limite do historico |
| `FronteiraAvaliacaoTest` | 5 | nucleo sem HTTP/RAGAS, caso de uso nao publico, log sem conteudo sensivel |
| `RecomendacaoServiceTest` (5 casos novos) | 5 | a execucao e registrada, cache nao duplica, sem documento nao registra, falha no registro nao derruba a recomendacao |

Os testes do Python **nao precisam de chave nem de internet**: a execucao das metricas e substituida, e o
que se verifica e o contrato e a honestidade do servico, nao a nota que o LLM daria.

## Como demonstrar no video
1. Aba **Recomendacao (RAG)**: peca uma recomendacao (gera a execucao).
2. Aba **Qualidade do RAG (RAGAS)**: a execucao aparece com a pergunta, os trechos e a resposta.
3. Sem chave: clique em avaliar e mostre a tela dizendo que falta `OPENAI_API_KEY` — **nenhuma nota inventada**.
4. Com chave no `.env` (OpenAI ou Gemini, ver o fim do `.env.example`): repita e mostre as barras de fidelidade e relevancia.
5. Escreva uma resposta de referencia e avalie de novo: aparecem tambem precisao e recall de contexto.
6. Entre com outro usuario e tente consultar a avaliacao alheia: **404**.
