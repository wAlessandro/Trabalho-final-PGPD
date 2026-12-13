import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.math.BigInteger;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

public class Coordenador {

    private record Bloco(long inicio, long fim) {}

    public static void main(String[] args) throws Exception {

        String operacao = args.length > 0
                ? args[0] : "quadrados";

        long n = args.length > 1
                ? Long.parseLong(args[1]) : 10;

        int clientes = args.length > 2
                ? Integer.parseInt(args[2]) : 1;

        int timeout = args.length > 3
                ? Integer.parseInt(args[3]) : 0;

        if ((!operacao.equals("quadrados")
                && !operacao.equals("primos"))
                || n < 1
                || n > 10000000000000L
                || clientes < 1
                || clientes > n
                || timeout < 0) {

            throw new IllegalArgumentException(
                    "Parametros invalidos");
        }

        ExecutorService executor =
                Executors.newFixedThreadPool(clientes);

        BlockingQueue<Bloco> pendentes =
                new LinkedBlockingQueue<>();

        AtomicInteger restantes =
                new AtomicInteger(clientes);

        List<Bloco> blocosIniciais =
                new ArrayList<>();

        List<Future<BigInteger>> resultados =
                new ArrayList<>();

        List<Socket> trabalhadores =
                new ArrayList<>();

        long tamanho = n / clientes;
        long resto = n % clientes;
        long inicio = 1;

        for (int i = 0; i < clientes; i++) {

            long fim = inicio + tamanho - 1
                    + (i < resto ? 1 : 0);

            blocosIniciais.add(new Bloco(inicio, fim));

            inicio = fim + 1;
        }

        try (ServerSocket servidor = new ServerSocket(5000)) {

            Log.exibir(
                    "Aguardando " + clientes
                    + " trabalhadores na porta 5000...");

            for (int i = 0; i < clientes; i++) {

                Socket socket = servidor.accept();

                trabalhadores.add(socket);

                socket.setSoTimeout(timeout);

                Log.exibir(
                        "Trabalhador " + (i + 1)
                        + " conectado");
            }

            long tempo = System.nanoTime();

            for (int i = 0; i < clientes; i++) {

                final int id = i + 1;

                Socket socket = trabalhadores.get(i);

                Bloco inicial = blocosIniciais.get(i);

                resultados.add(executor.submit(() ->
                        processarCliente(
                                socket,
                                id,
                                operacao,
                                inicial,
                                pendentes,
                                restantes)));
            }

            BigInteger resultadoFinal = BigInteger.ZERO;

            for (Future<BigInteger> resultado : resultados) {

                resultadoFinal =
                        resultadoFinal.add(resultado.get());
            }

            if (restantes.get() > 0) {

                System.out.println(
                        "Falha: nao existem trabalhadores "
                        + "disponiveis para concluir o calculo");

                System.out.println(
                        "Blocos pendentes: " + restantes.get());

                return;
            }

            System.out.println("Resultado: " + resultadoFinal);

            System.out.printf(
                    "Tempo (ms): %.3f%n",
                    (System.nanoTime() - tempo) / 1e6);

        } finally {

            executor.shutdownNow();

            for (Socket socket : trabalhadores) {
                socket.close();
            }
        }
    }

    private static BigInteger processarCliente(
            Socket cliente,
            int id,
            String operacao,
            Bloco inicial,
            BlockingQueue<Bloco> pendentes,
            AtomicInteger restantes) {

        BigInteger total = BigInteger.ZERO;

        Bloco bloco = inicial;

        try (Socket socket = cliente;

             BufferedReader entrada = new BufferedReader(
                     new InputStreamReader(
                             socket.getInputStream()));

             PrintWriter saida = new PrintWriter(
                     socket.getOutputStream(), true)) {

            while (restantes.get() > 0) {

                if (bloco == null) {

                    synchronized (pendentes) {

                        while (pendentes.isEmpty()
                                && restantes.get() > 0) {

                            pendentes.wait();
                        }

                        if (restantes.get() == 0) {
                            break;
                        }

                        bloco = pendentes.poll();
                    }
                }

                Log.exibir(
                        "Trabalhador " + id + ": "
                        + bloco.inicio() + " ate " + bloco.fim());

                saida.println(
                        operacao + " "
                        + bloco.inicio() + " " + bloco.fim());

                if (saida.checkError()) {

                    throw new IOException("Falha no envio");
                }

                String resposta = entrada.readLine();

                if (resposta == null) {

                    throw new EOFException(
                            "Trabalhador desconectado");
                }

                BigInteger resultado = new BigInteger(resposta);

                total = total.add(resultado);

                synchronized (pendentes) {

                    restantes.decrementAndGet();

                    bloco = null;

                    pendentes.notifyAll();
                }
            }

            saida.println("FIM");

        } catch (Exception e) {

            if (e instanceof SocketTimeoutException) {

                System.out.println(
                        "Tempo limite excedido no trabalhador "
                        + id);

            } else {

                System.out.println(
                        "Falha no trabalhador " + id
                        + ": " + e.getMessage());
            }

            if (bloco != null) {

                synchronized (pendentes) {

                    Log.exibir(
                            "Redistribuindo intervalo: "
                            + bloco.inicio()
                            + " ate " + bloco.fim());

                    pendentes.add(bloco);

                    pendentes.notifyAll();
                }
            }
        }

        return total;
    }
}