# Programação Paralela e Distribuída

Projeto da 2ª avaliação de JCRPGPD — IFSP, campus Jacareí.

## Objetivos

Calcular a soma dos quadrados e contar números primos no intervalo de 1 a N, comparando processamento sequencial, concorrente e paralelo com e sem afinidade de CPU. A comunicação entre coordenador e trabalhadores utiliza sockets TCP na porta 5000. O coordenador divide o intervalo, reúne resultados parciais e redistribui blocos em caso de falha, desde que exista um trabalhador disponível.

## Estrutura

| Arquivo | Responsabilidade |
|---|---|
| `Coordenador.java` | Distribuição de blocos, comunicação e consolidação |
| `Trabalhador.java` | Recebimento e execução de tarefas |
| `Calculos.java` | Soma dos quadrados e contagem de primos |
| `Processamento.java` | Divisão interna e gerenciamento de threads |
| `Afinidade.java` | Fixação de threads em CPUs com OpenHFT Affinity |
| `Sequencial.java` | Referência sequencial local |
| `Log.java` | Controle das mensagens de execução |
| `benchmark.ps1` | Medições e validação de resultados |
| `coleta.ps1` | Coleta automatizada das configurações |

Os arquivos Java estão em `src/main/java/`.

## Requisitos e compilação

- JDK 17 ou superior, Maven e PowerShell no Windows.
- Java e Maven disponíveis no PATH.
- Porta TCP 5000 livre; acesso à internet para baixar dependências na primeira compilação.
- CPUs disponíveis compatíveis com a configuração de afinidade. Os scripts de coleta foram configurados para oito CPUs lógicas.

Na raiz do projeto:

```powershell
mvn compile
mvn dependency:copy-dependencies
```

## Execução manual

Abra três terminais na raiz do projeto. Inicie primeiro o coordenador (operação, N, quantidade de trabalhadores e, opcionalmente, timeout em milissegundos):

```powershell
java -cp target/classes Coordenador primos 100 2
```

Nos outros dois terminais, execute um trabalhador em cada:

```powershell
java -cp "target/classes;target/dependency/*" Trabalhador localhost paralelo 4 2
```

Resultado esperado: `25`. Para testar a soma dos quadrados, substitua `primos` por `quadrados` no coordenador; para N=100, o resultado esperado é `338350`.

### Modos de processamento

Reinicie o coordenador antes de cada teste e execute dois trabalhadores com o modo escolhido. Os argumentos do trabalhador são host, modo, tarefas, threads, CPU inicial e simulação de falha (opcional).

| Modo | Trabalhador 1 | Trabalhador 2 |
|---|---|---|
| Sequencial | `sequencial 1 1` | `sequencial 1 1` |
| Concorrente | `concorrente 4 2 0` | `concorrente 4 2 1` |
| Paralelo | `paralelo 4 2` | `paralelo 4 2` |
| Afinidade | `afinidade 4 2 0` | `afinidade 4 2 2` |

Use os argumentos da tabela após `Trabalhador localhost` no comando anterior. O modo concorrente fixa as threads de cada trabalhador em uma CPU; o modo afinidade fixa cada thread em uma CPU distinta. Os exemplos pressupõem CPUs 0 a 3 disponíveis. Em JDKs recentes, pode ser necessário adicionar `--enable-native-access=ALL-UNNAMED` após `java` nos comandos dos trabalhadores.

Para a referência local:

```powershell
java -cp target/classes Sequencial primos 100
```

### Tratamento de falhas

Terminal 1:

```powershell
java -cp target/classes Coordenador primos 100 2 3000
```

Terminal 2:

```powershell
java -cp "target/classes;target/dependency/*" Trabalhador localhost paralelo 4 2 0 falha
```

Terminal 3:

```powershell
java -cp "target/classes;target/dependency/*" Trabalhador localhost paralelo 4 2
```

O trabalhador saudável deve processar também o bloco redistribuído, retornando resultado final 25. Para simular timeout, repita o teste substituindo `falha` por `travamento`.

## Benchmarks

**Atenção:** os scripts acrescentam registros aos CSVs existentes. Faça uma cópia dos dois CSVs definitivos antes de executar novos benchmarks e mova os originais para fora da raiz se desejar uma coleta independente.

Teste pequeno:

```powershell
powershell -ExecutionPolicy Bypass -File .\benchmark.ps1 -Operacao primos -N 100 -Clientes 2 -Modo paralelo -Tarefas 4 -Threads 2 -Repeticoes 3
```

Coleta completa (pode demorar bastante):

```powershell
powershell -ExecutionPolicy Bypass -File .\coleta.ps1 -Operacao todas -Repeticoes 5
```

## Resultados definitivos

- `resultados.csv`: 96 configurações, médias, speedup e eficiência.
- `tempos_individuais.csv`: 480 registros, cada um com tempo local e distribuído.
- Experimentos realizados em uma máquina Intel Xeon E5-2650 v2 com oito CPUs lógicas disponíveis, utilizando localhost.
- Melhor speedup observado: 1,8346 na soma dos quadrados e 6,1077 na contagem de primos.

Speedup = tempo sequencial médio / tempo distribuído médio. Eficiência = speedup / unidades de processamento × 100. A eficiência não representa utilização medida da CPU. Os experimentos não avaliam latência de uma rede física entre computadores distintos.

## Documentação

- [Apresentação final](docs/apresentacao-grpc-revisada.pptx)
- [Pesquisa sobre gRPC](docs/pesquisa_grpc.pdf)

A seção de gRPC apresenta exemplos conceituais de utilização em Java; o sistema implementado utiliza sockets TCP.
