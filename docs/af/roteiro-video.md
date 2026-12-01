# Roteiro do vídeo da AF (20 minutos)

**Regras da AF:** vídeo no YouTube como *não listado*, **todos os integrantes com a câmera ligada**
(quem não aparecer fica com nota zero) e a apresentação **nesta ordem** (a → i).

Antes de gravar: `docker compose up --build` já rodando, front aberto em http://localhost:3000,
painel do RabbitMQ em http://localhost:15672 e o README aberto numa aba.

| # | Bloco (ordem obrigatória) | Quem fala | Tempo | O que mostrar na tela |
|---|---|---|---|---|
| a | Apresentação do grupo | Luiza (tech lead) | 1:00 | câmeras de todos; nome de cada integrante e quais requisitos fez |
| b | Problema e requisitos | Luiza | 2:00 | seção "Problema" do README: RF01–RF06 e RNF01–RNF05, e a tabela de divisão |
| c | C4 do README | Luiza | 3:00 | os 4 diagramas do README, nesta ordem: contexto → container → componentes → implantação |
| d | Serviços e módulos | Eduardo | 2:00 | tabela de serviços; `docker compose ps` com os 9 containers no ar |
| e | **Microsserviços e gateway** (obrigatório) | Felipe | 2:30 | o Gateway como única porta; `curl` sem token → 401; com token → 200; explicar a arquitetura híbrida |
| f | Hexagonal / clean architecture | João | 2:30 | a estrutura `ModuloApi` / `ModuloService` / portas / adapters e um teste de fronteira falhando de propósito (ou o código dele) |
| g | Comunicação síncrona × assíncrona, justificada | Eduardo e Luiza | 3:00 | tabela REST × RabbitMQ; demo: classificação (REST, resposta na hora), treinamento (202 + fila no painel) e avaliação RAGAS (202 + consulta depois) |
| h | Limitações | Felipe e João | 2:30 | seção "Limitações conhecidas" do README, falando as principais em voz alta |
| i | Considerações finais | todos | 1:30 | o que aprenderam: a arquitetura sai do RNF que dói |

**Sobra ~1 min de folga.** Se o tempo apertar, encurte o bloco (d).

> **RF06 (RAGAS)** entra dentro do bloco (g), junto com a demonstração 5 abaixo: é o terceiro estilo de
> comunicação do sistema (REST que devolve `202` e resultado consultado depois) e a resposta para
> "como vocês sabem que a resposta da IA presta?".

## Demonstrações ao vivo (encaixar nos blocos g e h)

1. **RF02 + RNF01** — aba "Classificação (ML)": classificar a Ana → nível e probabilidades.
   Depois `docker compose stop ia` e classificar de novo → `INDISPONIVEL`, **sem o sistema cair**.
   Mostrar o resumo do k6 (`docs/arquitetura/evidencias/af-rnf01/resumo-k6.json`) com o p95.
2. **RF05 + RNF02** — `scripts\teste-rnf02.ps1`: para o ML, pede treinamento → `202 PENDENTE`,
   mostra a mensagem na fila, religa, status vira `CONCLUIDO`.
3. **RF03 + RNF04** — aba "Recomendação (RAG)": pedir uma trilha, **abrir uma fonte citada**.
   `scripts\teste-rnf04.ps1` para mostrar que derrubar e reconstruir o `ia-service` não afeta o cadastro.
4. **RF04 + RNF03** — aba "Assistente": "quero me matricular no curso 2" → aparece o pedido de autorização.
   Mostrar que a matrícula **ainda não existe**, clicar em Autorizar, mostrar criada.
   Depois `scripts\teste-rnf03.ps1` (o Bruno tentando aprovar a proposta da Ana → 404) e a tela de auditoria com e-mails mascarados.

5. **RF06 (RAGAS)** — aba "Qualidade do RAG (RAGAS)": a execução da demonstração 3 aparece lá com a
   pergunta, os trechos e a resposta. Clicar em **Avaliar com RAGAS**:
   - **sem chave no `.env`**: a tela diz que falta a `OPENAI_API_KEY` — mostrar que **não aparece nota zero**;
   - **com chave**: mostrar as barras de fidelidade e relevância e o limiar de 70%;
   - escrever a **resposta de referência** e avaliar de novo: aparecem precisão e recall de contexto.

## Frases que não podem faltar

- "A arquitetura é **híbrida de propósito**: monólito modular para o negócio, microsserviços para a IA."
- "**REST quando alguém está esperando; fila quando o trabalho pode esperar, pode falhar e precisa ser retomado.**"
- "Todo caminho de IA **degrada em vez de falhar**: o cadastro nunca cai por causa do modelo."
- "O agente **propõe**; quem autoriza é o usuário. A execução usa o token dele, e o Core reavalia a permissão."
- "O sistema sobe **sem chave de API**, em modo `stub`, com o mesmo fluxo de RAG e de agentes."
- "A qualidade do RAG é **medida com RAGAS**, não achada: fidelidade, relevância e, com resposta de referência, precisão e recall de contexto."
- "Quando não dá para medir, o sistema **diz que não mediu** — nunca mostra zero no lugar de uma métrica que não foi calculada."
