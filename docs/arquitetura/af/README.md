# Registro arquitetural da AF

A documentação principal da AF (requisitos, C4 renderizado, ADRs, comunicação síncrona × assíncrona,
limitações e considerações finais) está no [README do projeto](../../../README.md#avaliação-final-af--devops-e-qa).

## Diagramas C4 (fonte Mermaid)

| Nível | Arquivo | O que mostra |
|---|---|---|
| 1 — Contexto | [`c4-contexto.mmd`](c4-contexto.mmd) | colaborador, administrador de RH, o sistema e o provedor de LLM |
| 2 — Container | [`c4-container.mmd`](c4-container.mmd) | front, gateway, core, agent-service, ia-service, avaliacao-service, ml-worker, RabbitMQ, PostgreSQL e volumes |
| 3 — Componentes (Core) | [`c4-component-core.mmd`](c4-component-core.mmd) | módulos hexagonais do Core, portas e adapters |
| 3 — Componentes (IA) | [`c4-component-ia.mmd`](c4-component-ia.mmd) | módulos do agent-service (recomendação, agente, avaliação) e rotas do ia-service e do avaliacao-service |
| 4 — Implantação | [`c4-deployment.mmd`](c4-deployment.mmd) | containers do compose, portas publicadas, limites de memória e volumes |

O GitHub renderiza esses diagramas direto no README. Para gerar imagem:
`npx -y @mermaid-js/mermaid-cli -i c4-container.mmd -o c4-container.png`.

## Documentação por pacote de requisitos

| Pacote | Requisitos | Documento |
|---|---|---|
| A | RF02 + RNF01 | [`../../af/pacote-a.md`](../../af/pacote-a.md) |
| B | RF05 + RNF02 | [`../../af/pacote-b.md`](../../af/pacote-b.md) |
| C | RF03 + RNF04 | [`../../af/pacote-c.md`](../../af/pacote-c.md) |
| D | RF04 + RNF03 | [`../../af/pacote-d.md`](../../af/pacote-d.md) |
| F | RF06 (RAGAS) | [`../../af/pacote-f-ragas.md`](../../af/pacote-f-ragas.md) |

## Evidências

- RNF01 (carga k6): `docs/arquitetura/evidencias/af-rnf01/`
- RNF02, RNF03 e RNF04: prints da execução de `scripts/teste-rnf0{2,3,4}.ps1`
- RF06 (RAGAS): print da aba de qualidade sem chave (aviso) e com chave (barras das métricas)

O registro arquitetural do exercício B1 continua em [`../README.md`](../README.md).
