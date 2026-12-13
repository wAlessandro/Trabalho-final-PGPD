param(
    [ValidateSet("quadrados", "primos", "todas")]
    [string]$Operacao = "todas",

    [int]$Repeticoes = 5
)

$ErrorActionPreference = "Stop"

Set-Location $PSScriptRoot

if ($Repeticoes -lt 1) {
    throw "Quantidade de repeticoes invalida."
}

$operacoes = @("quadrados", "primos")

if ($Operacao -ne "todas") {
    $operacoes = @($Operacao)
}

$cargas = @{
    quadrados = @(1000000, 10000000, 100000000)
    primos = @(100000, 1000000, 10000000)
}

$quantidadesClientes = @(1, 2, 4, 8)

$modos = @(
    "sequencial",
    "concorrente",
    "paralelo",
    "afinidade"
)

$totalCPUs = 8

$totalExperimentos = $operacoes.Count *
                     3 *
                     $quantidadesClientes.Count *
                     $modos.Count

$experimento = 0

$cronometro = [System.Diagnostics.Stopwatch]::StartNew()

foreach ($op in $operacoes) {

    foreach ($n in $cargas[$op]) {

        foreach ($clientes in $quantidadesClientes) {

            foreach ($modo in $modos) {

                $experimento++

                if ($modo -eq "sequencial") {

                    $threads = 1
                    $tarefas = 1

                } else {

                    $threads = [int]($totalCPUs / $clientes)
                    $tarefas = $threads * 2
                }

                $progresso = [Math]::Round(
                    ($experimento / $totalExperimentos) * 100,
                    2
                )

                Write-Host ""
                Write-Host "======================================"
                Write-Host "Experimento $experimento de $totalExperimentos"
                Write-Host "Progresso: $progresso%"
                Write-Host "Operacao: $op"
                Write-Host "N: $n"
                Write-Host "Trabalhadores: $clientes"
                Write-Host "Modo: $modo"
                Write-Host "Threads por trabalhador: $threads"
                Write-Host "Tarefas por trabalhador: $tarefas"
                Write-Host "======================================"

                & "$PSScriptRoot\benchmark.ps1" `
                    -Operacao $op `
                    -N $n `
                    -Clientes $clientes `
                    -Modo $modo `
                    -Tarefas $tarefas `
                    -Threads $threads `
                    -Repeticoes $Repeticoes
            }
        }
    }
}

$cronometro.Stop()

Write-Host ""
Write-Host "===== COLETA FINALIZADA ====="
Write-Host "Experimentos realizados: $experimento"
Write-Host "Repeticoes por experimento: $Repeticoes"
Write-Host "Total de medicoes: $($experimento * $Repeticoes)"
Write-Host "Tempo total: $($cronometro.Elapsed)"
Write-Host "Resultados salvos em resultados.csv"
Write-Host "Tempos individuais salvos em tempos_individuais.csv"