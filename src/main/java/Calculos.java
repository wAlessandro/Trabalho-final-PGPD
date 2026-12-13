import java.math.BigInteger;

public class Calculos {
    public static BigInteger quadrados(long inicio, long fim) {
        BigInteger soma = BigInteger.ZERO;
        for (long i = inicio; i <= fim; i++) {
            BigInteger n = BigInteger.valueOf(i);
            soma = soma.add(n.multiply(n));
        }
        return soma;
    }
    public static boolean primo(long n) {
        if (n < 2) return false;
        for (long d = 2; d <= n / d; d++) {
            if (n % d == 0) return false;
        }
        return true;
    }
    public static BigInteger primos(long inicio, long fim) {
        long total = 0;
        for (long i = inicio; i <= fim; i++) {
            if (primo(i)) total++;
        }
        return BigInteger.valueOf(total);
    }
}
