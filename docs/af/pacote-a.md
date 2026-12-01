# Pacote A — RF02 (classificacao por ML) + RNF01 (300 usuarios, p95 <= 2 s)

## O que foi feito
| Onde | O que |
|---|---|
| `ia-service/app/classificacao/` | dataset sintetico (semente fixa), treino (regressao logistica, 70/15/15), armazenamento atomico do modelo, `POST /classificar`, `GET /modelo` |
| `ia-service/Dockerfile` | `RUN python -m app.classificacao.treino`: a API ja sobe com modelo pronto |
| `src/.../competencias/` | modulo hexagonal: porta de entrada `CompetenciasApi`, portas de saida `ClassificadorDeCompetencia` e `LeitorDePerfil`, adapters HTTP e JPA |
| `controller/CompetenciaRestController` | `POST /api/v1/colaboradores/{id}/classificacao` |
| `loadtest/carga-classificacao.js` | k6, 300 usuarios virtuais, threshold p95 < 2000 ms |
| `frontend/js/tab-classificacao.js` | aba "Classificacao (ML)" |

## Como o RNF01 e atendido (e como provar)
- Timeout de 1,5 s na chamada ao ML (`ia.classificacao-timeout-ms`), dentro do orcamento de 2 s.
- ia-service com 2 workers; o modelo fica em memoria e so recarrega quando o arquivo muda.
- Teste: `docker compose up --build -d` e depois `docker compose --profile loadtest run --rm k6`.
  O resumo vai para `docs/arquitetura/evidencias/af-rnf01/resumo-k6.json` (tirar print do terminal tambem).

## Testes
- Python: `cd ia-service && pytest` (13 passam com a Fundacao)
- Java: `CompetenciasServiceTest` (fakes), `ClassificadorDeCompetenciaHttpTest` (servidor falso: ok, fora do ar, lento, 503),
  `MlForaDoArIntegracaoTest` (Spring + H2), `FronteiraMlTest` (arquitetura)

## Limitacoes (declarar no video)
- Dados de treino sinteticos: a acuracia mede o pipeline, nao o mundo real.
- Meses de experiencia, horas de estudo e conhecimentos sao informados na chamada; o cadastro (RF01) nao os guarda.
