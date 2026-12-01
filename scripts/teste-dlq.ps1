# Demonstra retentativas e DLQ: pedido com simularFalha=true falha 3 vezes e vai para ml.training.requests.dlq.
# Requer WORKER_PERMITE_SIMULACAO=true (ja esta no docker-compose). Rodar com o compose no ar.
$ErrorActionPreference = 'Stop'
$base = 'http://localhost:8080'
$login = Invoke-RestMethod -Method Post -Uri "$base/api/v1/auth/login" -ContentType 'application/json' -Body '{"email":"admin@empresa.com","senha":"admin123"}'
$h = @{ Authorization = "Bearer $($login.token)" }
$p = Invoke-RestMethod -Method Post -Uri "$base/api/v1/treinamentos" -Headers $h -ContentType 'application/json' -Body '{"simularFalha":true}'
Write-Host "pedido $($p.id) enviado; aguardando as 3 tentativas..."
Start-Sleep -Seconds 12
Invoke-RestMethod -Uri "$base/api/v1/treinamentos/$($p.id)" -Headers $h | Format-List id, status, erro
docker compose exec rabbitmq rabbitmqctl list_queues name messages
Write-Host "Esperado: status FALHOU e 1 mensagem em ml.training.requests.dlq."
