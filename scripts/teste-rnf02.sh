#!/usr/bin/env bash
# RNF02: aceita pedidos de treinamento com o ML parado e processa quando ele volta. Requer curl e jq.
# Rodar na raiz do projeto com o compose no ar:   bash scripts/teste-rnf02.sh
set -euo pipefail
BASE=http://localhost:8080
passo() { printf '\n=== %s\n' "$1"; }

passo "1) Login como admin"
TOKEN=$(curl -sf -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"admin@empresa.com","senha":"admin123"}' | jq -r .token)
AUTH="Authorization: Bearer $TOKEN"

passo "2) Parando ml-worker e ia-service (ML fora do ar)"
docker compose stop ml-worker ia

passo "3) Solicitando treinamento com o ML parado (esperado: 202 + PENDENTE)"
RESP=$(curl -s -o /tmp/pedido.json -w '%{http_code}' -X POST "$BASE/api/v1/treinamentos" -H "$AUTH" -H 'Content-Type: application/json' -d '{}')
echo "HTTP $RESP"; jq '{id,status,enviadaAoBroker,mensagem}' /tmp/pedido.json
[ "$RESP" = 202 ] || { echo "esperava 202"; exit 1; }
ID=$(jq -r .id /tmp/pedido.json)

passo "4) Mensagem na fila duravel"
docker compose exec rabbitmq rabbitmqctl list_queues name messages consumers

passo "5) Cadastro (RF01) segue funcionando"
curl -sf "$BASE/api/alunos" -H "$AUTH" | jq 'length'

passo "6) Religando ia e ml-worker"
docker compose start ia ml-worker

passo "7) Aguardando o worker (ate 90 s)"
for _ in $(seq 1 30); do
  sleep 3
  STATUS=$(curl -sf "$BASE/api/v1/treinamentos/$ID" -H "$AUTH" | jq -r .status)
  echo "status: $STATUS"
  [ "$STATUS" = CONCLUIDO ] && { echo "RNF02 OK"; exit 0; }
  [ "$STATUS" = FALHOU ] && { echo "falhou"; exit 1; }
done
echo "tempo esgotado"; exit 1
