#!/usr/bin/env bash
# RNF03: protecao de dados e controle de acesso dos agentes. Requer curl e jq.
# Rodar na raiz do projeto com o compose no ar: bash scripts/teste-rnf03.sh
set -euo pipefail
BASE=http://localhost:8080
passo() { printf '\n=== %s\n' "$1"; }
entrar() { curl -sf -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' -d "{\"email\":\"$1\",\"senha\":\"$2\"}"; }
codigo() { curl -s -o /dev/null -w '%{http_code}' "$@"; }

passo "1) Sem token o Gateway recusa (esperado 401)"
SEM=$(codigo "$BASE/api/alunos"); echo "GET /api/alunos sem token -> $SEM"
[ "$SEM" = 401 ] || { echo "esperava 401"; exit 1; }

passo "2) Login de dois colaboradores e um admin"
ANA=$(entrar ana@empresa.com ana123); BRUNO=$(entrar bruno@empresa.com bruno123); ADMIN=$(entrar admin@empresa.com admin123)
TA=$(echo "$ANA" | jq -r .token); IDA=$(echo "$ANA" | jq -r .alunoId)
TB=$(echo "$BRUNO" | jq -r .token); IDB=$(echo "$BRUNO" | jq -r .alunoId)
TADM=$(echo "$ADMIN" | jq -r .token)
HA="Authorization: Bearer $TA"; HB="Authorization: Bearer $TB"; HADM="Authorization: Bearer $TADM"
echo "ana=$IDA bruno=$IDB admin=$(echo "$ADMIN" | jq -r .papel)"

passo "3) Ana ve o proprio cadastro, nao o do Bruno (200 e 403)"
echo "ana ve ana   -> $(codigo -H "$HA" "$BASE/api/alunos/$IDA")"
CRUZ=$(codigo -H "$HA" "$BASE/api/alunos/$IDB"); echo "ana ve bruno -> $CRUZ"
[ "$CRUZ" = 403 ] || { echo "esperava 403"; exit 1; }

passo "4) Ana nao lista todos nem treina o modelo; admin lista"
echo "ana GET /api/alunos           -> $(codigo -H "$HA" "$BASE/api/alunos")"
echo "ana POST /api/v1/treinamentos -> $(codigo -X POST -H "$HA" -H 'Content-Type: application/json' -d '{}' "$BASE/api/v1/treinamentos")"
echo "admin GET /api/alunos         -> $(codigo -H "$HADM" "$BASE/api/alunos")"

passo "5) O agente PROPOE a matricula, nao executa"
R=$(curl -sf -X POST "$BASE/api/v1/agente/conversas" -H "$HA" -H 'Content-Type: application/json' \
  -d '{"pergunta":"quero me matricular no curso 2"}')
echo "$R" | jq -r .texto
ID=$(echo "$R" | jq -r '.propostas[0].id'); STATUS=$(echo "$R" | jq -r '.propostas[0].status')
echo "proposta $ID status $STATUS"
[ "$STATUS" = AGUARDANDO_AUTORIZACAO ] || { echo "a acao nao deveria ter sido executada"; exit 1; }
ANTES=$(curl -sf -H "$HA" "$BASE/api/matriculas/aluno/$IDA" | jq 'length'); echo "matriculas antes: $ANTES"

passo "6) Bruno nao aprova a proposta da Ana (404)"
ALHEIO=$(codigo -X POST -H "$HB" "$BASE/api/v1/agente/propostas/$ID/aprovar"); echo "bruno aprovando -> $ALHEIO"
[ "$ALHEIO" = 404 ] || { echo "esperava 404"; exit 1; }

passo "7) Ana autoriza: so agora a matricula acontece"
curl -sf -X POST -H "$HA" "$BASE/api/v1/agente/propostas/$ID/aprovar" | jq '{status, resultado}'
DEPOIS=$(curl -sf -H "$HA" "$BASE/api/matriculas/aluno/$IDA" | jq 'length'); echo "matriculas depois: $DEPOIS"
[ "$DEPOIS" -gt "$ANTES" ] || { echo "a matricula nao foi criada"; exit 1; }

passo "8) Aprovar de novo nao executa de novo (409)"
REP=$(codigo -X POST -H "$HA" "$BASE/api/v1/agente/propostas/$ID/aprovar"); echo "segunda aprovacao -> $REP"
[ "$REP" = 409 ] || { echo "esperava 409"; exit 1; }

passo "9) Auditoria: so admin, e com e-mail mascarado"
AUD=$(codigo -H "$HA" "$BASE/api/v1/agente/auditoria"); echo "ana vendo auditoria -> $AUD"
[ "$AUD" = 403 ] || { echo "esperava 403"; exit 1; }
curl -sf -H "$HADM" "$BASE/api/v1/agente/auditoria?quantidade=10" | jq -r '.[] | "\(.usuario) \(.papel) \(.acao) \(.detalhe) permitido=\(.permitido)"'
curl -sf -H "$HADM" "$BASE/api/v1/agente/auditoria?quantidade=50" | grep -q 'ana@empresa.com' && { echo 'e-mail cru na auditoria'; exit 1; }
echo "RNF03 OK"
