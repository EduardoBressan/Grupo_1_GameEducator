# RF06: avaliacao da qualidade do RAG com RAGAS.
# Provas: (1) a execucao do RAG fica registrada com a evidencia; (2) a avaliacao e assincrona (202);
# (3) sem OPENAI_API_KEY o servico DIZ que nao mediu, em vez de mostrar nota zero;
# (4) execucao de outro usuario responde 404 (RNF03).
# Rodar na raiz do projeto, com o compose no ar:  powershell -ExecutionPolicy Bypass -File scripts\teste-rf06.ps1
$ErrorActionPreference = 'Stop'
$base = 'http://localhost:8080'
function Passo($t) { Write-Host "`n=== $t" -ForegroundColor Cyan }

Passo '1) Login da Ana (colaboradora)'
$ana = Invoke-RestMethod -Method Post -Uri "$base/api/v1/auth/login" -ContentType 'application/json' -Body '{"email":"ana@empresa.com","senha":"ana123"}'
$hAna = @{ Authorization = "Bearer $($ana.token)" }

Passo '2) Gerando uma recomendacao (e ela que sera avaliada)'
$rec = Invoke-RestMethod -Method Post -Uri "$base/api/v1/recomendacoes" -Headers $hAna -ContentType 'application/json' -Body '{"objetivo":"Quero aprender DevOps e automatizar entregas"}'
Write-Host "origem: $($rec.origem) | fontes: $($rec.fontes.Count)"

Passo '3) A execucao foi registrada com a evidencia (pergunta, trechos e resposta)'
$execucoes = Invoke-RestMethod -Uri "$base/api/v1/avaliacoes/execucoes" -Headers $hAna
if ($execucoes.Count -lt 1) { throw 'esperava pelo menos uma execucao registrada' }
$exec = $execucoes[0]
Write-Host "execucao: $($exec.id)"
Write-Host "pergunta: $($exec.pergunta)"
Write-Host "trechos avaliaveis: $($exec.contextos.Count) | avaliavel: $($exec.avaliavel)"

Passo '4) Pedindo a avaliacao (esperado: 202, porque o RAGAS leva dezenas de segundos)'
$corpo = @{ execucaoId = $exec.id; referencia = '' } | ConvertTo-Json
$inicio = Invoke-WebRequest -Method Post -Uri "$base/api/v1/avaliacoes" -Headers $hAna -ContentType 'application/json' -Body $corpo
Write-Host "HTTP $($inicio.StatusCode) (esperado 202)"
if ($inicio.StatusCode -ne 202) { throw "esperava 202, veio $($inicio.StatusCode)" }
$avaliacao = ($inicio.Content | ConvertFrom-Json)
Write-Host "avaliacao: $($avaliacao.avaliacaoId)"

Passo '5) Acompanhando o resultado (ate 90 s)'
$resultado = $null
for ($i = 0; $i -lt 18; $i++) {
    Start-Sleep -Seconds 5
    $resultado = Invoke-RestMethod -Uri "$base/api/v1/avaliacoes/$($avaliacao.avaliacaoId)" -Headers $hAna
    Write-Host "  status: $($resultado.status)"
    if ($resultado.status -ne 'EXECUTANDO') { break }
}

Passo '6) Leitura honesta do resultado'
if ($resultado.status -eq 'FALHOU' -and $resultado.motivo -eq 'SEM_CHAVE') {
    Write-Host 'Sem OPENAI_API_KEY: nenhuma metrica foi calculada, e o sistema DIZ isso.' -ForegroundColor Yellow
    Write-Host "motivo: $($resultado.motivo)"
    if ($resultado.notas.PSObject.Properties.Count -ne 0) { throw 'nao deveria haver nota nenhuma sem chave' }
    Write-Host 'ok: nenhuma nota inventada. Preencha OPENAI_API_KEY no .env para medir de verdade.'
} elseif ($resultado.status -eq 'CONCLUIDA') {
    Write-Host "metricas pedidas: $($resultado.metricasPedidas -join ', ')"
    $resultado.notas.PSObject.Properties | ForEach-Object {
        Write-Host ("  {0}: {1:P1}" -f $_.Name, $_.Value)
    }
    Write-Host 'Sem resposta de referencia, so fidelidade e relevancia sao calculadas.'
} else {
    Write-Host "status: $($resultado.status) | motivo: $($resultado.motivo) | erro: $($resultado.erro)" -ForegroundColor Yellow
}

Passo '7) RNF03: o Bruno nao enxerga nem avalia a execucao da Ana'
$bruno = Invoke-RestMethod -Method Post -Uri "$base/api/v1/auth/login" -ContentType 'application/json' -Body '{"email":"bruno@empresa.com","senha":"bruno123"}'
$hBruno = @{ Authorization = "Bearer $($bruno.token)" }
$doBruno = Invoke-RestMethod -Uri "$base/api/v1/avaliacoes/execucoes" -Headers $hBruno
Write-Host "execucoes que o Bruno ve: $($doBruno.Count) (as dele, nao as da Ana)"
try {
    Invoke-RestMethod -Uri "$base/api/v1/avaliacoes/$($avaliacao.avaliacaoId)" -Headers $hBruno | Out-Null
    throw 'FALHA: o Bruno conseguiu ler a avaliacao da Ana'
} catch {
    $codigo = $_.Exception.Response.StatusCode.value__
    Write-Host "Bruno consultando a avaliacao da Ana: HTTP $codigo (esperado 404, e nao 403)"
    if ($codigo -ne 404) { throw "esperava 404, veio $codigo" }
}

Write-Host "`nRF06 demonstrado." -ForegroundColor Green
