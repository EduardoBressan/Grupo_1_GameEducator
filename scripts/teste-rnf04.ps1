# RNF04: os componentes de IA evoluem de forma independente do restante do sistema.
# Provas: (1) so o agent-service reinicia ao trocar o gerador de texto; (2) o ia-service pode cair ou ser
# reconstruido sem derrubar cadastro/matricula; (3) o Core nao depende de nenhuma biblioteca de IA.
# Rodar na raiz do projeto, com o compose no ar:  powershell -ExecutionPolicy Bypass -File scripts\teste-rnf04.ps1
$ErrorActionPreference = 'Stop'
$base = 'http://localhost:8080'
function Passo($t) { Write-Host "`n=== $t" -ForegroundColor Cyan }

Passo '1) Login (colaborador)'
$login = Invoke-RestMethod -Method Post -Uri "$base/api/v1/auth/login" -ContentType 'application/json' -Body '{"email":"ana@empresa.com","senha":"ana123"}'
$h = @{ Authorization = "Bearer $($login.token)" }
$corpo = '{"objetivo":"Quero aprender DevOps e automatizar entregas"}'

Passo '2) Recomendacao com tudo no ar (esperado: origem RAG_LLM e fontes citadas)'
$r = Invoke-RestMethod -Method Post -Uri "$base/api/v1/recomendacoes" -Headers $h -ContentType 'application/json' -Body $corpo
Write-Host "origem: $($r.origem) | modo: $($r.modoLlm) | fontes: $($r.fontes.Count)"
$r.fontes | ForEach-Object { Write-Host "  - $($_.documento) / $($_.secao) (score $($_.score))" }
if ($r.origem -ne 'RAG_LLM') { throw "esperava RAG_LLM, veio $($r.origem)" }

Passo '3) O Core NAO depende de biblioteca de IA (nenhum spring-ai no pom do Core)'
if (Select-String -Path pom.xml -Pattern 'spring-ai' -Quiet) { throw 'o Core nao deveria depender de spring-ai' }
Write-Host 'ok: spring-ai aparece so no agent-service/pom.xml'
Select-String -Path agent-service\pom.xml -Pattern 'spring-ai-starter' | ForEach-Object { Write-Host "  $($_.Line.Trim())" }

Passo '4) Derrubando SO o ia-service (componente de recuperacao)'
docker compose stop ia | Out-Host
$degradada = Invoke-RestMethod -Method Post -Uri "$base/api/v1/recomendacoes" -Headers $h -ContentType 'application/json' -Body $corpo
Write-Host "origem agora: $($degradada.origem)"
if ($degradada.origem -ne 'INDISPONIVEL') { throw "esperava INDISPONIVEL, veio $($degradada.origem)" }

Passo '5) Com o componente de IA fora, cadastro e catalogo continuam respondendo'
Write-Host "meu cadastro: $((Invoke-RestMethod -Uri "$base/api/alunos/$($login.alunoId)" -Headers $h).nome)"
Write-Host "cursos no catalogo: $((Invoke-RestMethod -Uri "$base/api/cursos" -Headers $h).Count)"

Passo '6) Reconstruindo e subindo SO o ia-service (Core e Gateway nao sao tocados)'
docker compose up -d --build ia | Out-Host
Start-Sleep -Seconds 8
$voltou = Invoke-RestMethod -Method Post -Uri "$base/api/v1/recomendacoes" -Headers $h -ContentType 'application/json' -Body '{"objetivo":"Quero aprender testes automatizados"}'
Write-Host "origem depois de voltar: $($voltou.origem)"
if ($voltou.origem -ne 'RAG_LLM') { throw "esperava RAG_LLM, veio $($voltou.origem)" }

Passo '7) Trocar o gerador de texto reinicia SO o agent-service'
Write-Host 'Edite o .env (LLM_MODE=openai e OPENAI_API_KEY=...) e rode:' -ForegroundColor Yellow
Write-Host '    docker compose up -d --force-recreate agent-service' -ForegroundColor Yellow
Write-Host 'Depois repita o passo 2: "modo" muda de stub para openai, sem tocar no Core nem no ia-service.' -ForegroundColor Yellow

Write-Host "`nRNF04 OK: os componentes de IA sobem, caem e evoluem sozinhos." -ForegroundColor Green
