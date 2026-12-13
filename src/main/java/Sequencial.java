import java.math.BigInteger;

public class Sequencial {

    public static void main(String[] args) {

        String operacao = args.length > 0
                ? args[0] : "quadrados";

        long n = args.length > 1
                ? Long.parseLong(args[1]) : 10;

        if ((!operacao.equals("quadrados")
                && !operacao.equals("primos"))
                || n < 1
                || n > 10000000000000L) {

            throw new IllegalArgumentException(
                    "Parametros invalidos");
        }

        long inicio = System.nanoTime();

        BigInteger resultado =
                Processamento.calcular(operacao, 1, n);

        long fim = System.nanoTime();

        double tempo = (fim - inicio) / 1e6;

        System.out.println("Resultado: " + resultado);

        System.out.printf("Tempo (ms): %.3f%n", tempo);
    }
}