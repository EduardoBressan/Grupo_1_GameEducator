# Checklist de entrega da AF

## 1. Antes de tudo: rodar e conferir

```powershell
copy .env.example .env
docker compose up --build
```

Conferir: front em http://localhost:3000, login com `admin@empresa.com` / `admin123`, e as 6 abas respondendo
(a última é "Qualidade do RAG (RAGAS)"). São **9 contêineres**; o `avaliacao-service` é o que mais demora
para construir na primeira vez, por causa das dependências do RAGAS.

```powershell
.\mvnw test
.\mvnw -f gateway/pom.xml test
.\mvnw -f agent-service/pom.xml test
cd ia-service ; pytest ; cd ..
cd avaliacao-service ; pip install -r requirements-dev.txt ; pytest ; cd ..
```

> Se algum teste falhar, anote a mensagem completa — ela diz exatamente o que corrigir.

## 2. Evidências para o vídeo e para o repositório

| Evidência | Comando | Onde guardar |
|---|---|---|
| Carga do RNF01 | `docker compose --profile loadtest run --rm k6` | `docs/arquitetura/evidencias/af-rnf01/` (o k6 já salva o resumo lá) |
| RNF02 (fila) | `powershell -ExecutionPolicy Bypass -File scripts\teste-rnf02.ps1` | print do terminal + print do painel do RabbitMQ |
| RNF03 (acesso) | `powershell -ExecutionPolicy Bypass -File scripts\teste-rnf03.ps1` | print dos 9 passos |
| RNF04 (independência) | `powershell -ExecutionPolicy Bypass -File scripts\teste-rnf04.ps1` | print do terminal |
| RNF05 (custo) | `docker stats --no-stream` | print do consumo de memória |
| RF06 (RAGAS) sem chave | `powershell -ExecutionPolicy Bypass -File scripts\teste-rf06.ps1` | print dos 7 passos (inclui o aviso de chave ausente e o 404 do Bruno) |
| RF06 (RAGAS) com chave | `.env` com `OPENAI_API_KEY`, avaliar de novo | print das barras das métricas, com e sem resposta de referência |
| Testes verdes | saída do `mvnw test` e do `pytest` | print |

## 3. Branches, PRs e merge (fluxo da AF)

A ordem importa: cada branch foi feita sobre a anterior.

| Ordem | Branch | Autor do commit | Requisitos |
|---|---|---|---|
| 1 | `feature/af-fundacao` | Luiza Bottesi | base: compose, gateway, login/JWT, front |
| 2 | `feature/af-a-ml-classificacao` | Eduardo Bressan | RF02 + RNF01 |
| 3 | `feature/af-b-treinamento-async` | Luiza Bottesi | RF05 + RNF02 |
| 4 | `feature/af-c-rag-evolucao` | Felipe Rondello | RF03 + RNF04 |
| 5 | `feature/af-d-agente-seguranca` | João Guilherme | RF04 + RNF03 |
| 6 | `feature/af-readme-c4` | Luiza Bottesi | README com C4, ADRs e roteiro |
| 7 | `feature/af-f-ragas` | Luiza Bottesi | RF06: avaliação do RAG com RAGAS |

Para cada uma: abrir PR para `main`, pedir revisão e **a tech lead faz o merge**. O histórico do PR é o que
comprova o fluxo exigido pela AF (branch → PR → merge pela tech lead).

## 4. Vídeo

- 20 minutos, YouTube **não listado**, ordem a → i do [roteiro](roteiro-video.md).
- **Todos de câmera ligada** — quem não aparecer fica com zero.
- Cada integrante apresenta os requisitos que fez.

## 5. Confirmar com a professora

- RF01 (cadastro) já existia desde a AC1 e RNF05 (custo) é transversal: confirmar que podem contar como
  requisitos do grupo, já que cada integrante assina 2 requisitos inéditos.
- **RF06 (RAGAS)** entrou porque a professora pediu o uso do RAGAS. Ele está atribuído à tech lead para não
  desequilibrar a divisão de 2 requisitos por integrante — se a professora preferir que conte para quem fez o
  RAG (Felipe), é só trocar o nome na tabela do README e combinar quem apresenta esse trecho no vídeo.

## 6. Cuidados

- O `.env` com a chave da OpenAI **não** vai para o Git (já está no `.gitignore`). Nunca colar a chave em
  mensagem, print ou commit. Se ela aparecer em algum print, revogar a chave no painel da OpenAI.
- Antes de gravar, rodar uma vez com `LLM_MODE=openai` para mostrar o LLM de verdade; depois pode voltar para `stub`.
- O RAGAS **só funciona com `OPENAI_API_KEY` válida e com crédito**, porque ele usa um LLM como juiz. Teste a
  avaliação com antecedência: se a chave estiver sem crédito, a tela mostra o erro do provedor
  (`insufficient_quota`), e aí não dá para gravar a parte das métricas.
- Uma avaliação leva dezenas de segundos e gasta tokens. No vídeo, inicie a avaliação e siga falando: a tela
  atualiza sozinha a cada 5 segundos.
