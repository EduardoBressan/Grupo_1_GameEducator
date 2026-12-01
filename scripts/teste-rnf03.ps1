# RNF03: protecao de dados e controle de acesso dos agentes.
# Provas: (1) sem token nao passa; (2) colaborador nao ve dado de outro; (3) o agente nao executa acao sem
# autorizacao; (4) proposta de um usuario nao e aprovada por outro; (5) o log de auditoria sai mascarado.
# Rodar na raiz do projeto, com o compose no ar: powershell -ExecutionPolicy Bypass -File scripts\teste-rnf03.ps1
$ErrorActionPreference = 'Stop'
$base = 'http://localhost:8080'
function Passo($t) { Write-Host "`n=== $t" -ForegroundColor Cyan }
function Entrar($email, $senha) {
    Invoke-RestMethod -Method Post -Uri "$base/api/v1/auth/login" -ContentType 'application/json' `
        -Body (@{ email = $email; senha = $senha } | ConvertTo-Json)
}
function Status($bloco) {
    try { & $bloco | Out-Null; return 200 } catch { return [int]$_.Exception.Response.StatusCode }
}

Passo '1) Sem token, o Gateway recusa antes de chegar em qualquer servico (esperado 401)'
$semToken = Status { Invoke-RestMethod -Uri "$base/api/alunos" }
Write-Host "GET /api/alunos sem token -> $semToken"
if ($semToken -ne 401) { throw "esperava 401, veio $semToken" }

Passo '2) Login de dois colaboradores e de um admin'
$ana = Entrar 'ana@empresa.com' 'ana123'
$bruno = Entrar 'bruno@empresa.com' 'bruno123'
$admin = Entrar 'admin@empresa.com' 'admin123'
$hAna = @{ Authorization = "Bearer $($ana.token)" }
$hBruno = @{ Authorization = "Bearer $($bruno.token)" }
$hAdmin = @{ Authorization = "Bearer $($admin.token)" }
Write-Host "ana=colaborador $($ana.alunoId) | bruno=colaborador $($bruno.alunoId) | admin=$($admin.papel)"

Passo '3) Ana ve o proprio cadastro, mas nao o do Bruno (esperado 200 e 403)'
Write-Host "ana ve ana  -> $(Status { Invoke-RestMethod -Uri "$base/api/alunos/$($ana.alunoId)" -Headers $hAna })"
$cruzado = Status { Invoke-RestMethod -Uri "$base/api/alunos/$($bruno.alunoId)" -Headers $hAna }
Write-Host "ana ve bruno -> $cruzado"
if ($cruzado -ne 403) { throw "esperava 403, veio $cruzado" }

Passo '4) Ana nao lista todos os colaboradores nem treina o modelo (esperado 403); admin sim'
Write-Host "ana GET /api/alunos            -> $(Status { Invoke-RestMethod -Uri "$base/api/alunos" -Headers $hAna })"
Write-Host "ana POST /api/v1/treinamentos  -> $(Status { Invoke-RestMethod -Method Post -Uri "$base/api/v1/treinamentos" -Headers $hAna -ContentType 'application/json' -Body '{}' })"
Write-Host "admin GET /api/alunos          -> $(Status { Invoke-RestMethod -Uri "$base/api/alunos" -Headers $hAdmin })"

Passo '5) Ana pede ao agente para se matricular: ele PROPOE, nao executa'
$r = Invoke-RestMethod -Method Post -Uri "$base/api/v1/agente/conversas" -Headers $hAna -ContentType 'application/json' -Body '{"pergunta":"quero me matricular no curso 2"}'
Write-Host "resposta do agente: $($r.texto)"
if ($r.propostas.Count -lt 1) { throw 'esperava uma proposta de acao' }
$proposta = $r.propostas[0]
Write-Host "proposta $($proposta.id) status $($proposta.status)"
if ($proposta.status -ne 'AGUARDANDO_AUTORIZACAO') { throw 'a acao nao deveria ter sido executada' }
$antes = (Invoke-RestMethod -Uri "$base/api/matriculas/aluno/$($ana.alunoId)" -Headers $hAna).Count
Write-Host "matriculas da ana antes da autorizacao: $antes"

Passo '6) Bruno NAO consegue autorizar a proposta da Ana (esperado 404, nem revela que existe)'
$alheio = Status { Invoke-RestMethod -Method Post -Uri "$base/api/v1/agente/propostas/$($proposta.id)/aprovar" -Headers $hBruno }
Write-Host "bruno aprovando proposta da ana -> $alheio"
if ($alheio -ne 404) { throw "esperava 404, veio $alheio" }

Passo '7) Ana autoriza: SO AGORA a matricula acontece'
$aprovada = Invoke-RestMethod -Method Post -Uri "$base/api/v1/agente/propostas/$($proposta.id)/aprovar" -Headers $hAna
Write-Host "status: $($aprovada.status) | resultado: $($aprovada.resultado)"
$depois = (Invoke-RestMethod -Uri "$base/api/matriculas/aluno/$($ana.alunoId)" -Headers $hAna).Count
Write-Host "matriculas da ana depois: $depois"
if ($depois -le $antes) { throw 'a matricula nao foi criada' }

Passo '8) Aprovar a mesma proposta de novo nao executa de novo (esperado 409)'
$repetido = Status { Invoke-RestMethod -Method Post -Uri "$base/api/v1/agente/propostas/$($proposta.id)/aprovar" -Headers $hAna }
Write-Host "segunda aprovacao -> $repetido"
if ($repetido -ne 409) { throw "esperava 409, veio $repetido" }

Passo '9) Auditoria: so admin ve, e o e-mail sai mascarado'
$auditoriaDaAna = Status { Invoke-RestMethod -Uri "$base/api/v1/agente/auditoria" -Headers $hAna }
Write-Host "ana vendo auditoria -> $auditoriaDaAna"
if ($auditoriaDaAna -ne 403) { throw "esperava 403, veio $auditoriaDaAna" }
$log = Invoke-RestMethod -Uri "$base/api/v1/agente/auditoria?quantidade=10" -Headers $hAdmin
$log | Select-Object -First 8 | Format-Table quando, usuario, papel, acao, detalhe, permitido | Out-Host
if ($log.usuario -contains 'ana@empresa.com') { throw 'o e-mail nao deveria aparecer cru na auditoria' }

Write-Host "`nRNF03 OK: sem token nao passa, cada um ve so o seu, e nenhuma acao do agente roda sem autorizacao." -ForegroundColor Green
