#!/usr/bin/env bash
# RNF04: os componentes de IA evoluem de forma independente. Requer curl e jq.
# Rodar na raiz do projeto com o compose no ar:  bash scripts/teste-rnf04.sh
set -euo pipefail
BASE=http://localhost:8080
CORPO='{"objetivo":"Quero aprender DevOps e automatizar entregas"}'
passo() { printf '\n=== %s\n' "$1"; }

passo "1) Login (colaborador)"
LOGIN=$(curl -sf -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"ana@empresa.com","senha":"ana123"}')
TOKEN=$(echo "$LOGIN" | jq -r .token); ALUNO=$(echo "$LOGIN" | jq -r .alunoId)
AUTH="Authorization: Bearer $TOKEN"

passo "2) Recomendacao com tudo no ar (esperado: RAG_LLM)"
R=$(curl -sf -X POST "$BASE/api/v1/recomendacoes" -H "$AUTH" -H 'Content-Type: application/json' -d "$CORPO")
echo "$R" | jq '{origem, modoLlm, fontes: [.fontes[] | {documento, secao, score}]}'
[ "$(echo "$R" | jq -r .origem)" = RAG_LLM ] || { echo "esperava RAG_LLM"; exit 1; }

passo "3) O Core nao depende de biblioteca de IA"
! grep -q spring-ai pom.xml || { echo 'o Core nao deveria depender de spring-ai'; exit 1; }
grep spring-ai-starter agent-service/pom.xml

passo "4) Derrubando so o ia-service"
docker compose stop ia
D=$(curl -sf -X POST "$BASE/api/v1/recomendacoes" -H "$AUTH" -H 'Content-Type: application/json' -d "$CORPO")
echo "origem agora: $(echo "$D" | jq -r .origem)"
[ "$(echo "$D" | jq -r .origem)" = INDISPONIVEL ] || { echo "esperava INDISPONIVEL"; exit 1; }

passo "5) Cadastro e catalogo continuam respondendo"
curl -sf "$BASE/api/alunos/$ALUNO" -H "$AUTH" | jq -r .nome
curl -sf "$BASE/api/cursos" -H "$AUTH" | jq 'length'

passo "6) Reconstruindo e subindo so o ia-service"
docker compose up -d --build ia
sleep 8
V=$(curl -sf -X POST "$BASE/api/v1/recomendacoes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"objetivo":"Quero aprender testes automatizados"}')
echo "origem depois de voltar: $(echo "$V" | jq -r .origem)"
[ "$(echo "$V" | jq -r .origem)" = RAG_LLM ] || { echo "esperava RAG_LLM"; exit 1; }

passo "7) Trocar o gerador reinicia so o agent-service"
cat <<'TXT'
Edite o .env (LLM_MODE=openai, OPENAI_API_KEY=...) e rode:
    docker compose up -d --force-recreate agent-service
Repita o passo 2: "modoLlm" muda de stub para openai, sem tocar no Core nem no ia-service.
TXT
echo "RNF04 OK"
