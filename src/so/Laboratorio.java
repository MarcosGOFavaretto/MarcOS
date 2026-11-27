package so;

import java.util.Scanner;
import java.util.Arrays;

class Laboratorio {
    private final Scanner entrada = new Scanner(System.in);

    void iniciar() {
        while (true) {
            System.out.println("\n============================================================");
            System.out.println("  MarcOS | Laboratório interativo");
            System.out.println("============================================================");
            System.out.println("  1. Escalonamento: FCFS, Round Robin e prioridades");
            System.out.println("  2. Memória: paginação e substituição FIFO");
            System.out.println("  3. Entrada e saída: bloqueio e interrupções");
            System.out.println("  4. Arquivos: criar, escrever e ler");
            System.out.println("  5. Simulação completa");
            System.out.println("  0. Sair");
            String opcao = perguntar("Escolha uma demonstração: ");
            if (opcao.equals("0") || opcao.isEmpty()) return;
            try {
                switch (opcao) {
                    case "1" -> escalonamento();
                    case "2" -> demonstrar("memoria", "RR", 2, 2,
                            "Observe três páginas disputando duas molduras e a remoção FIFO.");
                    case "3" -> demonstrar("io", "RR", 2, 3,
                            "Observe o bloqueio na E/S síncrona e o retorno por interrupção.");
                    case "4" -> demonstrar("arquivos", "FCFS", 2, 3,
                            "Observe a criação, escrita, leitura e listagem do arquivo.");
                    case "5" -> demonstrar("mista", "RR", 2, 3,
                            "Observe processos, threads, memória, arquivos e dispositivos juntos.");
                    default -> System.out.println("Opção inválida.");
                }
            } catch (Exception erro) {
                System.out.println("Erro: " + erro.getMessage());
            }
        }
    }

    private String perguntar(String texto) {
        System.out.print(texto);
        return entrada.hasNextLine() ? entrada.nextLine().trim() : "0";
    }

    private void escalonamento() throws Exception {
        System.out.println("\nP1 precisa de 6 unidades de CPU, P2 de 3 e P3 de 2. Todos chegam em t=0.");
        System.out.println("1. FCFS  |  2. Round Robin  |  3. Prioridades  |  4. Comparar todos");
        String escolha = perguntar("Política: ");
        String politica = switch (escolha) {
            case "1" -> "FCFS";
            case "2" -> "RR";
            case "3" -> "PRIORIDADE";
            default -> "";
        };
        if (escolha.equals("4")) {
            System.out.printf("%n%-14s %8s %8s %8s %12s%n", "Política", "Tempo", "CPU", "Trocas", "Despachos");
            for (String p : new String[]{"FCFS", "RR", "PRIORIDADE"}) {
                var r = new MarcOS(configurar("escalonamento", p, 2, 3), false).executar();
                String ordem = Arrays.stream(r.log().split("\n"))
                        .filter(l -> l.contains("| DESPACHO "))
                        .map(l -> l.split("\\|", 3)[2].trim()).reduce((a,b) -> a + " -> " + b).orElse("-");
                System.out.printf("%-14s %8d %8d %8d %s%n", p, r.tempoTotal(), r.tempoCPU(), r.trocas(), ordem);
            }
            return;
        }
        if (politica.isEmpty()) return;
        int quantum = 2;
        if (politica.equals("RR")) {
            String valor = perguntar("Quantum (Enter = 2): ");
            if (!valor.isEmpty()) quantum = Integer.parseInt(valor);
        }
        demonstrar("escalonamento", politica, quantum, 3,
                "Observe a ordem dos despachos e os tempos de espera. Prioridade 1 é a mais alta.");
    }

    private Configuracao configurar(String carga, String politica, int quantum, int molduras) {
        return Configuracao.ler(new String[]{"--carga", "cargas/" + carga + ".txt", "--politica", politica,
                "--quantum", String.valueOf(quantum), "--molduras", String.valueOf(molduras)});
    }

    private void demonstrar(String carga, String politica, int quantum, int molduras, String objetivo) throws Exception {
        System.out.println("\nObjetivo: " + objetivo);
        System.out.println("Carga de trabalho:\n" + java.nio.file.Files.readString(java.nio.file.Path.of("cargas/" + carga + ".txt")));
        System.out.println("1. Execução completa  |  2. Passo a passo (reprodução dos eventos)");
        String modo = perguntar("Modo (Enter = 1): ");
        if (!modo.isEmpty() && !modo.equals("1") && !modo.equals("2")) return;
        var config = configurar(carga, politica, quantum, molduras);
        var resultado = new MarcOS(config, false).executar();
        Terminal terminal = new Terminal(config);
        int anterior = -1;
        boolean pausado = modo.equals("2");
        for (String linha : resultado.log().split("\n")) {
            String[] partes = linha.split("\\|", 3);
            int tempo = Integer.parseInt(partes[0].trim().substring(2));
            if (pausado && anterior >= 0 && tempo != anterior) {
                String comando = perguntar("\n[Enter] próximo instante | [c] continuar | [q] voltar: ");
                if (comando.equalsIgnoreCase("q") || comando.equals("0")) return;
                if (comando.equalsIgnoreCase("c")) pausado = false;
            }
            terminal.evento(tempo, partes[1].trim(), partes[2].stripLeading());
            anterior = tempo;
        }
        terminal.encerrar();
        System.out.println("\nVerificação do cenário:");
        boolean correto = switch (carga) {
            case "escalonamento" -> resultado.processosFinalizados() == 3 && resultado.tempoCPU() == 11;
            case "memoria" -> resultado.faltasPagina() == 5 && resultado.log().contains("FIFO remove");
            case "io" -> resultado.log().contains("ES_ASSINCRONA_OK") && resultado.log().contains("INTERRUPCAO") && resultado.processosFinalizados() == 3;
            case "arquivos" -> resultado.log().contains("texto=Ola_MarcOS") && resultado.log().contains("Lido fd=") && !resultado.log().contains("ARQUIVO_ERRO");
            default -> resultado.processosFinalizados() == 3;
        };
        System.out.println(correto ? "[OK] Comportamento esperado observado." : "[FALHA] Resultado diferente do esperado.");
    }
}
