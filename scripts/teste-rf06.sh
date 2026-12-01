#!/usr/bin/env bash
# RF06: avaliacao da qualidade do RAG com RAGAS. Requer curl e jq.
# Provas: a execucao fica registrada, a avaliacao responde 202, sem chave o sistema DIZ que nao mediu
# (em vez de mostrar zero) e a execucao de outro usuario responde 404 (RNF03).
# Rodar na raiz do projeto com o compose no ar:  bash scripts/teste-rf06.sh
set -euo pipefail
BASE=http://localhost:8080
passo() { printf '\n=== %s\n' "$1"; }

passo "1) Login da Ana (colaboradora)"
LOGIN=$(curl -sf -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"ana@empresa.com","senha":"ana123"}')
AUTH="Authorization: Bearer $(echo "$LOGIN" | jq -r .token)"

passo "2) Gerando uma recomendacao (e ela que sera avaliada)"
curl -sf -X POST "$BASE/api/v1/recomendacoes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"objetivo":"Quero aprender DevOps e automatizar entregas"}' | jq '{origem, fontes: (.fontes|length)}'

passo "3) A execucao foi registrada com a evidencia"
EXEC=$(curl -sf "$BASE/api/v1/avaliacoes/execucoes" -H "$AUTH")
echo "$EXEC" | jq '.[0] | {id, pergunta, contextos: (.contextos|length), avaliavel}'
EXEC_ID=$(echo "$EXEC" | jq -r '.[0].id')
[ "$EXEC_ID" != null ] || { echo "esperava pelo menos uma execucao"; exit 1; }

passo "4) Pedindo a avaliacao (esperado: HTTP 202)"
RESP=$(curl -sf -w '\n%{http_code}' -X POST "$BASE/api/v1/avaliacoes" -H "$AUTH" \
  -H 'Content-Type: application/json' -d "{\"execucaoId\":\"$EXEC_ID\",\"referencia\":\"\"}")
CODIGO=$(echo "$RESP" | tail -1)
AVAL_ID=$(echo "$RESP" | head -n -1 | jq -r .avaliacaoId)
echo "HTTP $CODIGO | avaliacao: $AVAL_ID"
[ "$CODIGO" = 202 ] || { echo "esperava 202, veio $CODIGO"; exit 1; }

passo "5) Acompanhando o resultado (ate 90 s)"
for _ in $(seq 1 18); do
  sleep 5
  RESULTADO=$(curl -sf "$BASE/api/v1/avaliacoes/$AVAL_ID" -H "$AUTH")
  STATUS=$(echo "$RESULTADO" | jq -r .status)
  echo "  status: $STATUS"
  [ "$STATUS" = EXECUTANDO ] || break
done

passo "6) Leitura honesta do resultado"
if [ "$(echo "$RESULTADO" | jq -r .motivo)" = SEM_CHAVE ]; then
  echo "Sem OPENAI_API_KEY: nenhuma metrica foi calculada, e o sistema DIZ isso."
  [ "$(echo "$RESULTADO" | jq '.notas | length')" -eq 0 ] || { echo "nao deveria haver nota"; exit 1; }
  echo "ok: nenhuma nota inventada. Preencha OPENAI_API_KEY no .env para medir de verdade."
else
  echo "$RESULTADO" | jq '{status, metricasPedidas, notas, referenciaInformada, erro}'
fi

passo "7) RNF03: o Bruno nao enxerga nem avalia a execucao da Ana"
AUTH_B="Authorization: Bearer $(curl -sf -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"bruno@empresa.com","senha":"bruno123"}' | jq -r .token)"
echo "execucoes que o Bruno ve: $(curl -sf "$BASE/api/v1/avaliacoes/execucoes" -H "$AUTH_B" | jq 'length')"
CODIGO=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/api/v1/avaliacoes/$AVAL_ID" -H "$AUTH_B")
echo "Bruno consultando a avaliacao da Ana: HTTP $CODIGO (esperado 404, e nao 403)"
[ "$CODIGO" = 404 ] || { echo "esperava 404, veio $CODIGO"; exit 1; }

printf '\nRF06 demonstrado.\n'
