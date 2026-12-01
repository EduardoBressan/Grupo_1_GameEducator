# Pacote B — RF05 (acompanhar pedidos de treinamento) + RNF02 (aceitar pedidos com o ML fora do ar)

## Fluxo (assincrono, via RabbitMQ)
```
Admin --POST /api/v1/treinamentos--> Gateway --> Core
Core: 1) grava SolicitacaoTreinamento (PENDENTE)   2) publica em ml.training.requests   3) responde 202 Accepted
ml-worker: consome (ack manual, prefetch 1) -> publica EM_EXECUCAO -> treina -> grava modelo (atomico) -> publica CONCLUIDO
Core: @RabbitListener em ml.training.results atualiza o status; GET /api/v1/treinamentos/{id} mostra o andamento
ia-service: percebe o arquivo novo do modelo e recarrega sozinho (sem reiniciar)
```

## Por que o RNF02 e atendido
- **Grava antes de publicar.** O pedido nunca se perde: se o broker estiver fora, fica `PENDENTE` (nao publicado) e o job `ReenvioAgendado` o publica quando o broker voltar.
- **Fila duravel + mensagem persistente.** Se o worker/ML estiver fora, o pedido espera na fila; sobrevive ate a reinicio do RabbitMQ.
- **Ack manual so depois de treinar**, **prefetch 1**, ate 3 tentativas; esgotadas, a mensagem vai para `ml.training.requests.dlq` e o pedido fica `FALHOU` (o modelo anterior continua em uso).
- **Idempotente.** O RabbitMQ entrega "pelo menos uma vez": estado final nunca e sobrescrito e resultado de id desconhecido e ignorado.
- Evita duplicar: o reenvio so considera pedidos ainda nao aceitos pelo broker (`publicada=false`).

## Topologia
| Fila | Quem publica | Quem consome | Obs |
|---|---|---|---|
| `ml.training.requests` | Core | ml-worker | duravel, DLX -> DLQ |
| `ml.training.requests.dlq` | RabbitMQ (dead-letter) | (inspecao manual) | |
| `ml.training.results` | ml-worker | Core | EM_EXECUCAO / CONCLUIDO / FALHOU |

## Como demonstrar (video)
1. `powershell -ExecutionPolicy Bypass -File scripts\teste-rnf02.ps1` (para ml-worker e ia, pede treinamento -> 202 PENDENTE, mostra a fila, religa, espera CONCLUIDO). Em Linux/macOS: `bash scripts/teste-rnf02.sh`.
2. `scripts\teste-dlq.ps1` mostra retentativas e a DLQ.
3. Painel do RabbitMQ: http://localhost:15672 (guest/guest). Aba "Treinamento (ML)" no front.

## Testes
- Python: `cd ia-service && pytest` (`tests/test_worker.py`, 9 casos, sem broker)
- Java: `SolicitacaoTreinamentoTest`, `TreinamentoServiceTest` (broker fora, reenvio, idempotencia), `PublicadorDePedidosRabbitTest`, `ResultadosListenerTest`, `TreinamentoIntegracaoTest` (Spring + H2, sem broker), `FronteiraTreinamentoTest`, e a regra de acesso (so ADMIN) em `AcessoServiceTest`.

## Limitacoes (declarar no video)
- Sem *publisher confirms*: "publicada" significa que o `send` nao falhou, nao que o broker confirmou a persistencia.
- Sem outbox transacional completo: um crash entre gravar e publicar e coberto pelo reenvio, mas pode haver pedido duplicado raro (o worker e idempotente no resultado, nao no custo de treinar duas vezes).
- `simularFalha` existe so para demonstrar DLQ e so funciona com `WORKER_PERMITE_SIMULACAO=true`.
- A DLQ nao tem consumidor/reprocessamento automatico.
