import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.openhft.affinity.Affinity;

public class Processamento {

    public static BigInteger calcular(
            String operacao, long inicio, long fim) {

        return switch (operacao) {

            case "quadrados" ->
                    Calculos.quadrados(inicio, fim);

            case "primos" ->
                    Calculos.primos(inicio, fim);

            default ->
                    throw new IllegalArgumentException(
                            "Operacao invalida");
        };
    }

    public static BigInteger concorrente(
            String operacao,
            long inicio,
            long fim,
            int tarefas,
            int threads,
            int cpuInicial) throws Exception {

        return executar(
                operacao, inicio, fim,
                tarefas, threads,
                "concorrente", cpuInicial);
    }

    public static BigInteger paralelo(
            String operacao,
            long inicio,
            long fim,
            int tarefas,
            int threads) throws Exception {

        return executar(
                operacao, inicio, fim,
                tarefas, threads,
                "paralelo", -1);
    }

    public static BigInteger paraleloComAfinidade(
            String operacao,
            long inicio,
            long fim,
            int tarefas,
            int threads,
            int cpuInicial) throws Exception {

        return executar(
                operacao, inicio, fim,
                tarefas, threads,
                "afinidade", cpuInicial);
    }

    private static BigInteger executar(
            String operacao,
            long inicio,
            long fim,
            int tarefas,
            int threads,
            String modo,
            int cpuInicial) throws Exception {

        if (tarefas < 1 || threads < 1 || inicio > fim) {

            throw new IllegalArgumentException(
                    "Parametros invalidos");
        }

        long quantidade = fim - inicio + 1;

        tarefas = (int) Math.min(tarefas, quantidade);

        threads = Math.min(threads, tarefas);

        boolean fixarCPU = !modo.equals("paralelo");

        if (fixarCPU) {

            int cpusNecessarias =
                    modo.equals("concorrente") ? 1 : threads;

            if (cpuInicial < 0) {

                throw new IllegalArgumentException(
                        "CPU inicial invalida");
            }

            for (int i = 0; i < cpusNecessarias; i++) {

                if (!Affinity.getAffinity().get(cpuInicial + i)) {

                    throw new IllegalArgumentException(
                            "CPU indisponivel: "
                            + (cpuInicial + i));
                }
            }
        }

        AtomicInteger contador = new AtomicInteger(0);

        ThreadLocal<Integer> cpuThread =
                ThreadLocal.withInitial(() -> {

                    if (modo.equals("concorrente")) {
                        return cpuInicial;
                    }

                    return cpuInicial
                            + contador.getAndIncrement();
                });

        ThreadLocal<Boolean> fixada =
                ThreadLocal.withInitial(() -> false);

        ExecutorService executor =
                Executors.newFixedThreadPool(threads);

        List<Future<BigInteger>> resultados =
                new ArrayList<>();

        long tamanho = quantidade / tarefas;
        long resto = quantidade % tarefas;
        long atual = inicio;

        try {

            for (int i = 0; i < tarefas; i++) {

                long inicioBloco = atual;

                long fimBloco = inicioBloco + tamanho - 1
                        + (i < resto ? 1 : 0);

                atual = fimBloco + 1;

                resultados.add(executor.submit(() -> {

                    if (fixarCPU) {

                        if (!fixada.get()) {

                            Afinidade.fixarCPU(cpuThread.get());

                            fixada.set(true);
                        }

                        if (Log.ativo()) {

                            Log.exibir(
                                    Thread.currentThread().getName()
                                    + " | CPU: "
                                    + Afinidade.obterCPU()
                                    + " | Intervalo: "
                                    + inicioBloco
                                    + " ate " + fimBloco);
                        }
                    }

                    return calcular(
                            operacao,
                            inicioBloco,
                            fimBloco);
                }));
            }

            BigInteger total = BigInteger.ZERO;

            for (Future<BigInteger> resultado : resultados) {

                total = total.add(resultado.get());
            }

            return total;

        } finally {

            executor.shutdown();
        }
    }
}