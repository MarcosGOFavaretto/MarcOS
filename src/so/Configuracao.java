package so;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public class Configuracao {
    Path carga = Path.of("cargas/mista.txt");
    String politica = "RR";
    int quantum = 2;
    int troca = 1;
    int pagina = 16;
    int molduras = 3;
    int falta = 3;
    int tempoDisco = 4;
    int tempoTeclado = 2;
    long semente = 42;
    Path log;
    boolean detalhado = false;

    public static Configuracao ler(String[] argumentos) {
        Configuracao c = new Configuracao();
        Map<String, String> opcoes = new LinkedHashMap<>();
        if (argumentos.length % 2 != 0) throw new IllegalArgumentException("Use --opcao valor. Veja --ajuda");
        for (int i = 0; i < argumentos.length; i += 2) {
            if (!argumentos[i].startsWith("--")) throw new IllegalArgumentException("Opcao invalida: " + argumentos[i]);
            opcoes.put(argumentos[i], argumentos[i + 1]);
        }
        for (var opcao : opcoes.entrySet()) {
            String valor = opcao.getValue();
            switch (opcao.getKey()) {
                case "--carga" -> c.carga = Path.of(valor);
                case "--politica" -> c.politica = valor.toUpperCase();
                case "--quantum" -> c.quantum = inteiro("--quantum", valor);
                case "--troca" -> c.troca = inteiro("--troca", valor);
                case "--pagina" -> c.pagina = inteiro("--pagina", valor);
                case "--molduras" -> c.molduras = inteiro("--molduras", valor);
                case "--falta" -> c.falta = inteiro("--falta", valor);
                case "--tempo-disco" -> c.tempoDisco = inteiro("--tempo-disco", valor);
                case "--tempo-teclado" -> c.tempoTeclado = inteiro("--tempo-teclado", valor);
                case "--semente" -> {
                    try {
                        c.semente = Long.parseLong(valor);
                    } catch (NumberFormatException erro) {
                        throw new IllegalArgumentException("Valor invalido para --semente: " + valor + " (use um numero inteiro)");
                    }
                }
                case "--log" -> c.log = Path.of(valor);
                case "--saida" -> {
                    if (!valor.equals("resumida") && !valor.equals("detalhada")) {
                        throw new IllegalArgumentException("Use --saida resumida ou detalhada");
                    }
                    c.detalhado = valor.equals("detalhada");
                }
                default -> throw new IllegalArgumentException("Opcao desconhecida: " + opcao.getKey());
            }
        }
        Politicas.criar(c.politica);
        if (c.quantum <= 0 || c.troca < 0 || c.pagina <= 0 || c.molduras <= 0 || c.falta <= 0
                || c.tempoDisco <= 0 || c.tempoTeclado <= 0) {
            throw new IllegalArgumentException("Parametros de tamanho/tempo devem ser positivos (troca pode ser zero)");
        }
        if (!Files.isRegularFile(c.carga)) {
            throw new IllegalArgumentException("Arquivo de carga nao encontrado: " + c.carga
                    + " (rode o programa a partir da pasta do projeto)");
        }
        if (c.log != null) {
            Path pasta = c.log.toAbsolutePath().getParent();
            if (pasta == null || !Files.isDirectory(pasta)) {
                throw new IllegalArgumentException("Pasta do arquivo de log nao existe: " + pasta);
            }
        }
        return c;
    }

    private static int inteiro(String opcao, String valor) {
        try {
            return Integer.parseInt(valor);
        } catch (NumberFormatException erro) {
            throw new IllegalArgumentException("Valor invalido para " + opcao + ": " + valor + " (use um numero inteiro)");
        }
    }

    public String descricao() {
        return "carga=" + carga + " politica=" + politica + " quantum=" + quantum + " troca=" + troca
                + " pagina=" + pagina + " molduras=" + molduras + " falta=" + falta
                + " disco=" + tempoDisco + " teclado=" + tempoTeclado + " semente=" + semente;
    }
}
