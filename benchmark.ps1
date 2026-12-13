param(
    [string]$Operacao = "primos",
    [long]$N = 100,
    [int]$Clientes = 2,
    [string]$Modo = "paralelo",
    [int]$Tarefas = 4,
    [int]$Threads = 2,
    [int]$Repeticoes = 5
)

$ErrorActionPreference = "Stop"

Set-Location $PSScriptRoot

$classpath = "target/classes;target/dependency/*"

$arquivoCSV = Join-Path $PSScriptRoot "resultados.csv"

$arquivoIndividual = Join-Path $PSScriptRoot "tempos_individuais.csv"

$pastaLogs = Join-Path $PSScriptRoot "logs"

$cultura = [System.Globalization.CultureInfo]::InvariantCulture

$limiteCPUs = 8

New-Item -ItemType Directory `
    -Path $pastaLogs -Force | Out-Null


# Extrair resultado matematico

function Obter-Resultado($saida) {

    $texto = $saida -join "`n"

    if ($texto -notmatch "Resultado:\s*(\d+)") {

        throw "Resultado nao encontrado."
    }

    return $Matches[1]
}


# Extrair tempo de execucao

function Obter-Tempo($saida) {

    $texto = $saida -join "`n"

    if ($texto -notmatch "Tempo \(ms\):\s*(\d+[,.]\d+)") {

        throw "Tempo de execucao nao encontrado."
    }

    $valor = $Matches[1].Replace(",", ".")

    return [double]::Parse($valor, $cultura)
}


# Verificar encerramento de um processo

function Verificar-Processo($processo, $nome) {

    $codigo = $processo.ExitCode

    if ($null -ne $codigo -and $codigo -ne 0) {

        throw "$nome encerrou com codigo de erro $codigo."
    }

    if ($null -eq $codigo) {

        Write-Warning "$nome sem ExitCode disponivel."
    }
}


# Validar parametros

if ($Clientes -lt 1 -or $Clientes -gt $N `
    -or $Threads -lt 1 -or $Tarefas -lt $Threads `
    -or $Repeticoes -lt 1 -or $N -lt 1 `
    -or $N -gt 10000000000000) {

    throw "Parametros invalidos."
}

if ($Operacao -notin @("primos", "quadrados")) {

    throw "Operacao invalida."
}

if ($Modo -notin @(
    "sequencial", "concorrente", "paralelo", "afinidade"
)) {

    throw "Modo invalido."
}

if ($Modo -eq "afinidade" `
    -and ($Clientes * $Threads) -gt $limiteCPUs) {

    throw "Quantidade de CPUs insuficiente."
}

if ($Modo -eq "concorrente" `
    -and $Clientes -gt $limiteCPUs) {

    throw "Quantidade de CPUs insuficiente."
}


# Exibir configuracao

Write-Host "Iniciando benchmark..."
Write-Host "Operacao: $Operacao"
Write-Host "N: $N"
Write-Host "Trabalhadores: $Clientes"
Write-Host "Modo: $Modo"
Write-Host "Repeticoes: $Repeticoes"

$temposSequenciais = @()

$temposDistribuidos = @()

$idExecucao = [Guid]::NewGuid().ToString("N")


# Executar repeticoes

for ($r = 1; $r -le $Repeticoes; $r++) {

    Write-Host ""
    Write-Host "Repeticao $r de $Repeticoes"


    # Referencia sequencial local

    $saidaSequencial = & java `
        -cp "target/classes" `
        Sequencial $Operacao $N

    if ($LASTEXITCODE -ne 0) {

        throw "Falha na referencia sequencial."
    }

    $resultadoSequencial = Obter-Resultado $saidaSequencial

    $tempoSequencial = Obter-Tempo $saidaSequencial

    $temposSequenciais += $tempoSequencial


    # Preparar arquivos de log

    $prefixo = "${idExecucao}_${r}"

    $saidaCoord = Join-Path $pastaLogs `
        "${prefixo}_coordenador.txt"

    $erroCoord = Join-Path $pastaLogs `
        "${prefixo}_coordenador_erro.txt"

    $processos = @()

    $arquivosLogs = @($saidaCoord, $erroCoord)

    $sucesso = $false

    try {

        # Iniciar coordenador

        $coordenador = Start-Process `
            -FilePath "java" `
            -ArgumentList @(
                "-Dverbose=false",
                "-cp",
                "target/classes",
                "Coordenador",
                $Operacao,
                $N,
                $Clientes
            ) `
            -RedirectStandardOutput $saidaCoord `
            -RedirectStandardError $erroCoord `
            -NoNewWindow `
            -PassThru

        $processos += $coordenador

        # Manter referencia ao processo

        $null = $coordenador.Handle

        Start-Sleep -Seconds 2

        if ($coordenador.HasExited) {

            throw "Coordenador encerrou antes da conexao."
        }


        # Iniciar trabalhadores

        for ($i = 0; $i -lt $Clientes; $i++) {

            $cpuInicial = 0

            if ($Modo -eq "afinidade") {

                $cpuInicial = $i * $Threads

            } elseif ($Modo -eq "concorrente") {

                $cpuInicial = $i
            }

            $saidaTrab = Join-Path $pastaLogs `
                "${prefixo}_trabalhador_${i}.txt"

            $erroTrab = Join-Path $pastaLogs `
                "${prefixo}_trabalhador_${i}_erro.txt"

            $arquivosLogs += $saidaTrab

            $arquivosLogs += $erroTrab

            $trabalhador = Start-Process `
                -FilePath "java" `
                -ArgumentList @(
                    "-Dverbose=false",
                    "--enable-native-access=ALL-UNNAMED",
                    "-cp",
                    $classpath,
                    "Trabalhador",
                    "localhost",
                    $Modo,
                    $Tarefas,
                    $Threads,
                    $cpuInicial
                ) `
                -RedirectStandardOutput $saidaTrab `
                -RedirectStandardError $erroTrab `
                -NoNewWindow `
                -PassThru

            $processos += $trabalhador

            $null = $trabalhador.Handle
        }


        # Aguardar coordenador

        if (-not $coordenador.WaitForExit(600000)) {

            throw "Tempo limite do benchmark excedido."
        }

        Verificar-Processo $coordenador "Coordenador"


        # Aguardar trabalhadores

        for ($i = 1; $i -lt $processos.Count; $i++) {

            $processo = $processos[$i]

            if (-not $processo.WaitForExit(10000)) {

                throw "Trabalhador nao encerrou corretamente."
            }

            Verificar-Processo $processo "Trabalhador $i"
        }


        # Verificar mensagens de erro

        foreach ($arquivo in $arquivosLogs) {

            if (Test-Path $arquivo) {

                $conteudo = Get-Content $arquivo -Raw

                if ($conteudo -match `
                    "(?m)^\s*(Exception in thread|Error:|Falha no trabalhador|Falha:|Tempo limite excedido)") {

                    throw "Erro identificado em $arquivo"
                }
            }
        }


        # Recuperar resultado distribuido

        $saidaDistribuida = Get-Content $saidaCoord

        $resultadoDistribuido = Obter-Resultado $saidaDistribuida

        $tempoDistribuido = Obter-Tempo $saidaDistribuida


        # Validar resultado matematico

        if ($resultadoSequencial -ne $resultadoDistribuido) {

            throw "Resultados matematicos diferentes."
        }

        $temposDistribuidos += $tempoDistribuido

        Write-Host "Resultado: $resultadoDistribuido"
        Write-Host "Sequencial: $tempoSequencial ms"
        Write-Host "Distribuido: $tempoDistribuido ms"


        # Registrar tempo individual

        $registroIndividual = [PSCustomObject]@{

            Execucao = $idExecucao
            Operacao = $Operacao
            N = $N
            Modo = $Modo
            Trabalhadores = $Clientes
            TarefasPorTrabalhador = $Tarefas
            ThreadsPorTrabalhador = $Threads
            Repeticao = $r
            Resultado = $resultadoDistribuido
            TempoSequencial_ms = $tempoSequencial
            TempoDistribuido_ms = $tempoDistribuido
        }

        $registroIndividual | Export-Csv `
            -Path $arquivoIndividual `
            -Append `
            -NoTypeInformation `
            -Delimiter ";" `
            -Encoding UTF8

        $sucesso = $true

    } catch {

        Write-Host ""
        Write-Host "ERRO DURANTE O BENCHMARK"

        Write-Host $_.Exception.Message

        Write-Host ""
        Write-Host "Arquivos de log:"

        foreach ($arquivo in $arquivosLogs) {

            if (Test-Path $arquivo) {

                Write-Host ""
                Write-Host $arquivo

                Get-Content $arquivo
            }
        }

        throw

    } finally {

        # Encerrar processos restantes

        foreach ($processo in $processos) {

            if (-not $processo.HasExited) {

                Stop-Process -Id $processo.Id `
                    -Force -ErrorAction SilentlyContinue
            }
        }

        # Apagar logs somente em caso de sucesso

        if ($sucesso) {

            Remove-Item $arquivosLogs `
                -ErrorAction SilentlyContinue

        } else {

            Write-Host "Logs preservados em: $pastaLogs"
        }
    }
}


# Calcular medias

$mediaSequencial = (
    $temposSequenciais | Measure-Object -Average
).Average

$mediaDistribuida = (
    $temposDistribuidos | Measure-Object -Average
).Average

if ($mediaDistribuida -le 0) {

    throw "Tempo medio invalido."
}


# Determinar recursos de processamento

$threadsTotais = $Clientes * $Threads

if ($Modo -eq "sequencial") {

    $threadsTotais = $Clientes

    $unidades = $Clientes

} elseif ($Modo -eq "concorrente") {

    $unidades = $Clientes

} else {

    $unidades = [Math]::Min(
        $threadsTotais, $limiteCPUs
    )
}


# Calcular speedup e eficiencia

$speedup = $mediaSequencial / $mediaDistribuida

$eficiencia = ($speedup / $unidades) * 100


# Preparar registro final

$registro = [PSCustomObject]@{

    Operacao = $Operacao
    N = $N
    Modo = $Modo
    Trabalhadores = $Clientes
    TarefasPorTrabalhador = $Tarefas
    ThreadsTotais = $threadsTotais
    UnidadesProcessamento = $unidades
    Repeticoes = $Repeticoes
    Resultado = $resultadoSequencial

    TempoSequencial_ms = [Math]::Round(
        $mediaSequencial, 3
    )

    TempoDistribuido_ms = [Math]::Round(
        $mediaDistribuida, 3
    )

    Speedup = [Math]::Round($speedup, 4)

    Eficiencia_percentual = [Math]::Round(
        $eficiencia, 2
    )
}


# Salvar resultados

$registro | Export-Csv `
    -Path $arquivoCSV `
    -Append `
    -NoTypeInformation `
    -Delimiter ";" `
    -Encoding UTF8

Write-Host ""
Write-Host "===== RESULTADO FINAL ====="

$registro | Format-List

Write-Host "Resultados salvos em resultados.csv"

Write-Host "Tempos individuais salvos em tempos_individuais.csv"