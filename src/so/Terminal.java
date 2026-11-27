package so;

import java.util.ArrayList;
import java.util.List;

class Terminal {
    private final Configuracao config;
    private final List<String> metricas = new ArrayList<>();
    private final List<String> retornos = new ArrayList<>();
    private final List<String[]> threads = new ArrayList<>();
    private int ultimoTempo = -1;
    private int ocultos;

    Terminal(Configuracao config) {
        this.config = config;
    }

    void evento(int tempo, String tipo, String descricao) {
        switch (tipo) {
            case "CONFIGURACAO" -> { return; }
            case "INICIO" -> {
                titulo("MarcOS | Simulador de sistema operacional");
                System.out.println("  Carga: " + config.carga);
                System.out.println("  Política: " + descricao.replace("MarcOS - escalonamento ", ""));
                if (config.politica.equals("RR")) System.out.println("  Quantum: " + config.quantum);
                System.out.println("  Troca de contexto: " + config.troca + " unidade(s)");
                System.out.printf("  RAM: %d molduras de %d bytes | Falta de página: %d unidades%n",
                        config.molduras, config.pagina, config.falta);
                System.out.printf("  E/S: disco=%d | teclado=%d | Semente: %d%n",
                        config.tempoDisco, config.tempoTeclado, config.semente);
                titulo("01 | Execução da carga");
                return;
            }
            case "METRICA" -> { metricas.add(descricao); return; }
            case "METRICA_PROCESSO" -> { retornos.add(descricao); return; }
            case "METRICA_THREAD" -> {
                threads.add(descricao.split(" (?:espera|resposta|retorno)="));
                return;
            }
            case "FIM" -> { return; }
        }
        if (!config.detalhado && switch (tipo) {
            case "ESTADO_PROCESSO", "FILA_PRONTOS", "TROCA_FIM", "ES_INICIO" -> true;
            case "ESTADO_THREAD" -> !descricao.contains("BLOQUEADO -> PRONTO");
            default -> false;
        }) {
            ocultos++;
            return;
        }
        if (tempo != ultimoTempo) {
            System.out.printf("%n  Tempo %04d%n", tempo);
            ultimoTempo = tempo;
        }
        String rotulo = switch (tipo) {
            case "CHEGADA" -> "PROCESSO / Chegada";
            case "DESPACHO" -> "CPU / Executando";
            case "TROCA_INICIO" -> "CPU / Troca";
            case "TROCA_FIM" -> "CPU / Troca concluída";
            case "PREEMPCAO" -> "CPU / Preempção";
            case "CPU_OCIOSA" -> "CPU / Ociosa";
            case "FALTA_PAGINA" -> "RAM / Falta de página";
            case "MEM_ACERTO" -> "RAM / Acerto";
            case "MEM_CARREGAMENTO" -> "RAM / Carregamento";
            case "ES_SOLICITADA" -> "E/S / Solicitação";
            case "ES_INICIO" -> "E/S / Atendimento";
            case "INTERRUPCAO" -> "E/S / Interrupção";
            case "ES_ASSINCRONA_OK" -> "E/S / Resultado";
            case "ARQUIVO" -> "ARQUIVOS";
            case "ARQUIVO_ERRO" -> "ARQUIVOS / Erro";
            case "FIM_THREAD" -> "THREAD / Finalizada";
            case "FIM_PROCESSO" -> "PROCESSO / Finalizado";
            case "ESTADO_THREAD" -> "THREAD / Estado";
            case "ESTADO_PROCESSO" -> "PROCESSO / Estado";
            case "FILA_PRONTOS" -> "CPU / Fila de prontos";
            default -> tipo;
        };
        System.out.printf("    %-25s %s%n", rotulo, descricao);
    }

    void encerrar() {
        titulo("02 | Resultado da simulação");
        for (String metrica : metricas) System.out.println("  " + metrica);
        titulo("03 | Tempos por processo e thread");
        for (String retorno : retornos) System.out.println("  " + retorno);
        System.out.println();
        System.out.printf("  %-18s %10s %12s %10s%n", "Thread", "Espera", "Resposta", "Retorno");
        System.out.println("  " + "-".repeat(53));
        for (String[] thread : threads) {
            System.out.printf("  %-18s %10s %12s %10s%n", thread[0], thread[1], thread[2], thread[3]);
        }
        System.out.println("\n  Simulação concluída.");
        if (ocultos > 0) System.out.println("  " + ocultos + " eventos auxiliares ocultos. Use --saida detalhada para vê-los.");
        if (config.log != null) System.out.println("  Log completo: " + config.log);
        System.out.println();
    }

    private void titulo(String texto) {
        System.out.println("\n" + "=".repeat(72));
        System.out.println("  " + texto);
        System.out.println("=".repeat(72));
    }
}
