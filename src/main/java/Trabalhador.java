import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.math.BigInteger;
import java.net.Socket;

public class Trabalhador {

    public static void main(String[] args) throws Exception {

        String host = args.length > 0
                ? args[0] : "localhost";

        String modo = args.length > 1
                ? args[1] : "sequencial";

        int tarefas = args.length > 2
                ? Integer.parseInt(args[2]) : 4;

        int threads = args.length > 3
                ? Integer.parseInt(args[3]) : 4;

        int cpuInicial = args.length > 4
                ? Integer.parseInt(args[4]) : 0;

        boolean simularFalha = args.length > 5
                && args[5].equals("falha");

        boolean simularTravamento = args.length > 5
                && args[5].equals("travamento");

        try (Socket socket = new Socket(host, 5000);

             BufferedReader entrada = new BufferedReader(
                     new InputStreamReader(
                             socket.getInputStream()));

             PrintWriter saida = new PrintWriter(
                     socket.getOutputStream(), true)) {

            Log.exibir("Modo: " + modo);

            if (!modo.equals("sequencial")) {

                Log.exibir("Tarefas: " + tarefas);

                Log.exibir("Threads: " + threads);
            }

            if (modo.equals("afinidade")
                    || modo.equals("concorrente")) {

                Log.exibir("CPU inicial: " + cpuInicial);
            }

            String mensagem;

            while ((mensagem = entrada.readLine()) != null) {

                if (mensagem.equals("FIM")) {

                    Log.exibir("Processamento encerrado");

                    break;
                }

                String[] dados = mensagem.split(" ");

                String operacao = dados[0];

                long inicio = Long.parseLong(dados[1]);

                long fim = Long.parseLong(dados[2]);

                Log.exibir(
                        "Intervalo: " + inicio + " ate " + fim);

                if (simularFalha) {

                    Log.exibir(
                            "Simulando falha na conexao...");

                    return;
                }

                if (simularTravamento) {

                    Log.exibir(
                            "Simulando trabalhador travado...");

                    Thread.sleep(10000);

                    return;
                }

                BigInteger resultado = switch (modo) {

                    case "sequencial" ->
                            Processamento.calcular(
                                    operacao, inicio, fim);

                    case "concorrente" ->
                            Processamento.concorrente(
                                    operacao, inicio, fim,
                                    tarefas, threads, cpuInicial);

                    case "paralelo" ->
                            Processamento.paralelo(
                                    operacao, inicio, fim,
                                    tarefas, threads);

                    case "afinidade" ->
                            Processamento.paraleloComAfinidade(
                                    operacao, inicio, fim,
                                    tarefas, threads, cpuInicial);

                    default ->
                            throw new IllegalArgumentException(
                                    "Modo invalido");
                };

                saida.println(resultado);

                Log.exibir(
                        "Resultado enviado: " + resultado);

                Log.exibir(
                        "Aguardando nova tarefa...");
            }
        }
    }
}