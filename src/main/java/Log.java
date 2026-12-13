public class Log {

    private static final boolean VERBOSE =
            Boolean.parseBoolean(
                    System.getProperty("verbose", "true"));

    public static boolean ativo() {

        return VERBOSE;
    }

    public static void exibir(String mensagem) {

        if (VERBOSE) {
            System.out.println(mensagem);
        }
    }
}