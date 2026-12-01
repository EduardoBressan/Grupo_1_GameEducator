# RNF02: o sistema aceita pedidos de treinamento mesmo com o ML parado, e processa quando ele volta.
# Rodar na raiz do projeto, com o compose no ar:   powershell -ExecutionPolicy Bypass -File scripts\teste-rnf02.ps1
$ErrorActionPreference = 'Stop'
$base = 'http://localhost:8080'

function Passo($t) { Write-Host "`n=== $t" -ForegroundColor Cyan }

Passo '1) Login como admin'
$login = Invoke-RestMethod -Method Post -Uri "$base/api/v1/auth/login" -ContentType 'application/json' -Body '{"email":"admin@empresa.com","senha":"admin123"}'
$h = @{ Authorization = "Bearer $($login.token)" }

Passo '2) Parando o ml-worker E o ia-service (o "ML fora do ar")'
docker compose stop ml-worker ia | Out-Host

Passo '3) Solicitando treinamento com o ML parado (esperado: 202 + PENDENTE)'
$r = Invoke-WebRequest -Method Post -Uri "$base/api/v1/treinamentos" -Headers $h -ContentType 'application/json' -Body '{}' -UseBasicParsing
Write-Host "HTTP $($r.StatusCode)"
$pedido = $r.Content | ConvertFrom-Json
$pedido | Format-List id, status, enviadaAoBroker, mensagem | Out-Host
if ($r.StatusCode -ne 202) { throw 'esperava 202' }

Passo '4) A mensagem esta na fila duravel do RabbitMQ (esperado: ml.training.requests com 1+ mensagem)'
docker compose exec rabbitmq rabbitmqctl list_queues name messages consumers | Out-Host

Passo '5) Cadastro (RF01) continua funcionando com o ML parado'
(Invoke-RestMethod -Uri "$base/api/alunos" -Headers $h).Count | ForEach-Object { Write-Host "$_ colaboradores listados" }

Passo '6) Religando ia e ml-worker'
docker compose start ia ml-worker | Out-Host

Passo '7) Aguardando o worker processar (ate 90 s)'
$fim = (Get-Date).AddSeconds(90)
do {
    Start-Sleep -Seconds 3
    $atual = Invoke-RestMethod -Uri "$base/api/v1/treinamentos/$($pedido.id)" -Headers $h
    Write-Host "status: $($atual.status)"
} while ($atual.status -notin @('CONCLUIDO', 'FALHOU') -and (Get-Date) -lt $fim)

$atual | Format-List id, status, versaoModelo, acuracia, erro | Out-Host
if ($atual.status -ne 'CONCLUIDO') { throw "o pedido nao foi concluido: $($atual.status)" }
Write-Host "`nRNF02 OK: pedido aceito com o ML parado e concluido depois." -ForegroundColor Green
