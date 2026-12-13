import java.util.BitSet;

import net.openhft.affinity.Affinity;

public class Afinidade {

    public static void fixarCPU(int cpu) {

        BitSet mascara = new BitSet();

        mascara.set(cpu);

        Affinity.setAffinity(mascara);

        BitSet atual = Affinity.getAffinity();

        if (!atual.equals(mascara)) {

            throw new IllegalStateException(
                    "Nao foi possivel fixar a CPU " + cpu);
        }

        Log.exibir(
                Thread.currentThread().getName()
                + " fixada na CPU " + cpu);
    }

    public static int obterCPU() {

        return Affinity.getAffinity().nextSetBit(0);
    }
}