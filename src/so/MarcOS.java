package so;

import hardware.CPU;
import hardware.Disco;
import hardware.Dispositivo;
import hardware.RAM;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

public class MarcOS {
    private record Evento(int instante, long ordem, Runnable acao) { }

    public record Resultado(int tempoTotal, int tempoCPU, int sobrecarga, int trocas,
                            int faltasPagina, int acertosPagina, int processosFinalizados,
                            Map<String, Integer> dispositivos, String log) { }

    private final Configuracao configuracao;
    private final boolean mostrarLog;
    private final Terminal terminal;
    private final CPU cpu = new CPU();
    private final Map<String, Processo> processos;
    private final Escalonador escalonador;
    private final GerenciadorMemoria memoria;
    private final GerenciadorES entradaSaida;
    private final SistemaArquivos arquivos;
    private final PriorityQueue<Evento> eventos = new PriorityQueue<>(
            Comparator.comparingInt(Evento::instante).thenComparingLong(Evento::ordem));
    private final Map<String, List<ThreadSimulada>> faltasPendentes = new LinkedHashMap<>();
    private final StringBuilder log = new StringBuilder();
    private long proximaOrdem;
    private int relogio;
    private int trocas;
    private int restanteTroca;
    private ThreadSimulada selecionada;
    private ThreadSimulada executando;

    public MarcOS(Configuracao configuracao, boolean mostrarLog) throws IOException {
        this.configuracao = configuracao;
        this.mostrarLog = mostrarLog;
        this.terminal = new Terminal(configuracao);
        this.processos = CargaTrabalho.ler(configuracao.carga);
        this.escalonador = new Escalonador(Politicas.criar(configuracao.politica));
        this.memoria = new GerenciadorMemoria(new RAM(configuracao.molduras), configuracao.pagina, processos);
        this.arquivos = new SistemaArquivos(new Disco(128, 64));
        this.entradaSaida = new GerenciadorES(this,
                new Dispositivo("DISCO", "bloco", configuracao.tempoDisco),
                new Dispositivo("TECLADO", "caractere", configuracao.tempoTeclado));
        for (Processo processo : processos.values()) {
            agendar(processo.pcb.chegada, () -> admitir(processo));
        }
    }

    public int tempo() {
        return relogio;
    }

    void agendar(int quando, Runnable acao) {
        eventos.add(new Evento(quando, proximaOrdem++, acao));
    }

    void registrar(String tipo, String descricao) {
        String linha = String.format("t=%04d | %-21s | %s", relogio, tipo, descricao);
        log.append(linha).append('\n');
        if (mostrarLog) terminal.evento(relogio, tipo, descricao);
    }

    private void admitir(Processo processo) {
        registrar("CHEGADA", processo.id() + " prioridade=" + processo.pcb.prioridade);
        for (ThreadSimulada thread : processo.threads) tornarPronta(thread, "admissao");
    }

    void mudarEstado(ThreadSimulada thread, Estado novo, String motivo) {
        Estado anterior = thread.tcb.estado;
        if (anterior == novo) return;
        thread.tcb.estado = novo;
        if (novo == Estado.PRONTO) thread.tcb.entradaPronto = relogio;
        registrar("ESTADO_THREAD", thread.nome() + " " + anterior + " -> " + novo + " (" + motivo + ")");
        atualizarEstadoProcesso(thread.processo);
    }

    private void atualizarEstadoProcesso(Processo processo) {
        Estado novo;
        if (processo.terminou()) novo = Estado.FINALIZADO;
        else if (processo.threads.stream().anyMatch(t -> t.tcb.estado == Estado.EXECUTANDO)) novo = Estado.EXECUTANDO;
        else if (processo.threads.stream().anyMatch(t -> t.tcb.estado == Estado.PRONTO)) novo = Estado.PRONTO;
        else if (processo.threads.stream().anyMatch(t -> t.tcb.estado == Estado.BLOQUEADO)) novo = Estado.BLOQUEADO;
        else novo = Estado.NOVO;
        if (novo != processo.pcb.estado) {
            registrar("ESTADO_PROCESSO", processo.id() + " " + processo.pcb.estado + " -> " + novo);
            processo.pcb.estado = novo;
        }
    }

    void tornarPronta(ThreadSimulada thread, String motivo) {
        mudarEstado(thread, Estado.PRONTO, motivo);
        escalonador.adicionar(thread);
        registrar("FILA_PRONTOS", thread.nome() + " entrou na fila (" + motivo + ")");
    }

    private void processarEventos() {
        while (!eventos.isEmpty() && eventos.peek().instante <= relogio) {
            eventos.remove().acao.run();
        }
    }

    private void iniciarTroca() {
        selecionada = escalonador.proximo();
        if (selecionada == null) return;
        selecionada.tcb.tempoEspera += relogio - selecionada.tcb.entradaPronto;
        trocas++;
        registrar("TROCA_INICIO", "CPU -> " + selecionada.nome() + " custo=" + configuracao.troca);
        restanteTroca = configuracao.troca;
        if (restanteTroca == 0) iniciarDespacho();
    }

    private void iniciarDespacho() {
        executando = selecionada;
        selecionada = null;
        executando.tcb.quantumConsumido = 0;
        mudarEstado(executando, Estado.EXECUTANDO, "despacho");
        registrar("DESPACHO", executando.nome());
    }

    private void encerrarOperacoes(ThreadSimulada thread) {
        executando = null;
        if (thread.tcb.assincronasPendentes > 0) {
            thread.tcb.aguardandoAssincronas = true;
            mudarEstado(thread, Estado.BLOQUEADO, "aguardando resultado de E/S assincrona");
            return;
        }
        finalizarThread(thread);
    }

    void concluirAssincrona(ThreadSimulada thread) {
        thread.tcb.assincronasPendentes--;
        thread.tcb.resultadosAssincronos++;
        registrar("ES_ASSINCRONA_OK", "Resultado entregue a " + thread.nome()
                + " (resultados recebidos=" + thread.tcb.resultadosAssincronos + ")");
        if (thread.tcb.aguardandoAssincronas && thread.tcb.assincronasPendentes == 0) {
            thread.tcb.aguardandoAssincronas = false;
            finalizarThread(thread);
        }
    }

    private void finalizarThread(ThreadSimulada thread) {
        thread.tcb.fim = relogio;
        mudarEstado(thread, Estado.FINALIZADO, "fim das operacoes");
        registrar("FIM_THREAD", thread.nome());
        if (thread.processo.terminou()) {
            thread.processo.pcb.fim = relogio;
            arquivos.fecharTodos(thread.processo);
            memoria.liberar(thread.processo);
            registrar("FIM_PROCESSO", thread.processo.id() + " (recursos liberados)");
        }
    }

    private void referenciarMemoria(ThreadSimulada thread, int endereco) {
        int pagina = memoria.paginaDoEndereco(endereco);
        if (memoria.acessar(thread.processo, endereco)) {
            registrar("MEM_ACERTO", thread.nome() + " endereco=" + endereco + " pagina=" + pagina);
            thread.avancar();
            return;
        }
        mudarEstado(thread, Estado.BLOQUEADO, "falta de pagina");
        registrar("FALTA_PAGINA", thread.nome() + " endereco=" + endereco + " pagina=" + pagina);
        executando = null;
        String chave = thread.processo.id() + ":" + pagina;
        List<ThreadSimulada> aguardando = faltasPendentes.get(chave);
        if (aguardando != null) {
            aguardando.add(thread);
            registrar("MEM_AGUARDA", thread.nome() + " espera o carregamento ja pedido da pagina " + pagina);
            return;
        }
        List<ThreadSimulada> novaEspera = new ArrayList<>();
        novaEspera.add(thread);
        faltasPendentes.put(chave, novaEspera);
        agendar(relogio + configuracao.falta, () -> {
            registrar("MEM_CARREGAMENTO", memoria.carregar(thread.processo, pagina));
            for (ThreadSimulada esperando : faltasPendentes.remove(chave)) {
                esperando.avancar();
                tornarPronta(esperando, "pagina carregada");
            }
        });
    }

    private void operacaoArquivo(ThreadSimulada thread, Operacao operacao) {
        Processo processo = thread.processo;
        try {
            String mensagem = switch (operacao.tipo()) {
                case "MKDIR" -> {
                    arquivos.criarDiretorio(operacao.valor(), relogio);
                    yield "Diretorio criado: " + operacao.valor();
                }
                case "CRIAR" -> {
                    arquivos.criarArquivo(operacao.valor(), relogio);
                    yield "Arquivo criado: " + operacao.valor();
                }
                case "ABRIR" -> {
                    int separador = operacao.valor().lastIndexOf(':');
                    String caminho = operacao.valor().substring(0, separador);
                    String modo = operacao.valor().substring(separador + 1);
                    int descritor = arquivos.abrir(processo, caminho, modo);
                    yield "Aberto " + caminho + " fd=" + descritor + " modo=" + modo;
                }
                case "ESCREVER" -> {
                    arquivos.escrever(processo, processo.pcb.ultimoDescritor, operacao.valor(), relogio);
                    yield "Escrito fd=" + processo.pcb.ultimoDescritor + " texto=" + operacao.valor();
                }
                case "LER" -> "Lido fd=" + processo.pcb.ultimoDescritor + " texto="
                        + arquivos.ler(processo, processo.pcb.ultimoDescritor, operacao.numero());
                case "FECHAR" -> {
                    int fd = processo.pcb.ultimoDescritor;
                    arquivos.fechar(processo, fd);
                    yield "Fechado fd=" + fd;
                }
                case "REMOVER" -> {
                    arquivos.remover(operacao.valor(), relogio);
                    yield "Removido " + operacao.valor();
                }
                case "LISTAR" -> "Conteudo de " + operacao.valor() + ": " + arquivos.listar(operacao.valor());
                default -> throw new IllegalArgumentException("Comando de arquivo desconhecido");
            };
            registrar("ARQUIVO", thread.nome() + " - " + mensagem);
        } catch (IllegalArgumentException | IllegalStateException erro) {
            registrar("ARQUIVO_ERRO", thread.nome() + " - " + erro.getMessage());
        }
        thread.avancar();
    }

    private void executarThread() {
        ThreadSimulada thread = executando;
        while (true) {
            Operacao operacao = thread.operacaoAtual();
            if (operacao == null) {
                encerrarOperacoes(thread);
                return;
            }
            switch (operacao.tipo()) {
                case "CPU" -> {
                    if (thread.tcb.restanteCPU == 0) thread.tcb.restanteCPU = operacao.numero();
                    if (thread.tcb.primeiroUsoCPU == -1) thread.tcb.primeiroUsoCPU = relogio;
                    thread.tcb.restanteCPU--;
                    thread.tcb.instrucoesExecutadas++;
                    thread.tcb.quantumConsumido++;
                    cpu.executar();
                    relogio++;
                    if (thread.tcb.restanteCPU == 0) thread.avancar();
                    if (thread.operacaoAtual() == null) {
                        encerrarOperacoes(thread);
                    } else if (escalonador.usaQuantum() && thread.tcb.quantumConsumido >= configuracao.quantum) {
                        registrar("PREEMPCAO", thread.nome() + " esgotou quantum=" + configuracao.quantum);
                        tornarPronta(thread, "fim do quantum");
                        executando = null;
                    }
                    return;
                }
                case "MEM" -> {
                    referenciarMemoria(thread, operacao.numero());
                    if (executando == null) return;
                }
                case "IO", "IO_ASYNC" -> {
                    thread.avancar();
                    boolean bloqueante = operacao.tipo().equals("IO");
                    if (!bloqueante) thread.tcb.assincronasPendentes++;
                    entradaSaida.solicitar(thread, operacao.valor(), bloqueante);
                    if (bloqueante) {
                        executando = null;
                        return;
                    }
                }
                default -> operacaoArquivo(thread, operacao);
            }
        }
    }

    private boolean tudoFinalizado() {
        return processos.values().stream().allMatch(Processo::terminou)
                && eventos.isEmpty() && executando == null && selecionada == null;
    }

    public Resultado executar() throws IOException {
        registrar("CONFIGURACAO", configuracao.descricao());
        registrar("INICIO", "MarcOS - escalonamento " + escalonador.nome());
        int ciclos = 0;
        while (!tudoFinalizado()) {
            if (++ciclos > 1_000_000) throw new IllegalStateException("Limite da simulacao atingido");
            processarEventos();
            if (tudoFinalizado()) break;
            if (restanteTroca > 0) {
                cpu.trocarContexto();
                relogio++;
                restanteTroca--;
                if (restanteTroca == 0) {
                    registrar("TROCA_FIM", "Troca de contexto concluida");
                    iniciarDespacho();
                }
                continue;
            }
            if (executando == null) iniciarTroca();
            if (restanteTroca > 0) continue;
            if (executando != null) {
                executarThread();
            } else if (!eventos.isEmpty()) {
                int proximo = eventos.peek().instante;
                if (proximo > relogio) {
                    registrar("CPU_OCIOSA", "Sem threads prontas ate t=" + proximo);
                    relogio = proximo;
                }
            } else {
                throw new IllegalStateException("Simulacao parou com threads sem executar");
            }
        }
        registrar("FIM", "Simulacao encerrada");
        mostrarMetricas();
        if (configuracao.log != null) Files.writeString(configuracao.log, log.toString());
        if (mostrarLog) terminal.encerrar();
        return new Resultado(relogio, cpu.getTempoUtil(), cpu.getTempoTroca(), trocas,
                memoria.faltas(), memoria.acertos(), processosFinalizados(),
                Map.copyOf(entradaSaida.temposOcupados()), log.toString());
    }

    private void mostrarMetricas() {
        registrar("METRICA", "tempo total=" + relogio + " unidades");
        registrar("METRICA", "CPU util=" + cpu.getTempoUtil() + " (" + percentual(cpu.getTempoUtil()) + ")");
        registrar("METRICA", "trocas=" + trocas + " sobrecarga=" + cpu.getTempoTroca());
        registrar("METRICA", "referencias memoria=" + memoria.referencias() + " acertos="
                + memoria.acertos() + " faltas=" + memoria.faltas());
        registrar("METRICA", "taxa de faltas=" + taxa(memoria.faltas(), memoria.referencias()));
        registrar("METRICA", "processos finalizados=" + processosFinalizados() + " de " + processos.size());
        registrar("METRICA", "throughput=" + taxa(processosFinalizados(), relogio) + " processos/unidade");
        for (var dispositivo : entradaSaida.temposOcupados().entrySet()) {
            registrar("METRICA", dispositivo.getKey() + " ocupacao=" + dispositivo.getValue()
                    + " (" + percentual(dispositivo.getValue()) + ")");
        }
        for (Processo processo : processos.values()) {
            registrar("METRICA_PROCESSO", processo.id() + " retorno=" + (processo.pcb.fim - processo.pcb.chegada));
            for (ThreadSimulada thread : processo.threads) {
                registrar("METRICA_THREAD", thread.nome() + " espera=" + thread.tcb.tempoEspera
                        + " resposta=" + (thread.tcb.primeiroUsoCPU < 0 ? "sem CPU"
                        : thread.tcb.primeiroUsoCPU - processo.pcb.chegada)
                        + " retorno=" + (thread.tcb.fim - processo.pcb.chegada));
            }
        }
    }

    private int processosFinalizados() {
        return (int) processos.values().stream().filter(Processo::terminou).count();
    }

    private String percentual(int quantidade) {
        return String.format(java.util.Locale.ROOT, "%.1f%%", 100.0 * quantidade / Math.max(1, relogio));
    }

    private String taxa(int parte, int total) {
        return String.format(java.util.Locale.ROOT, "%.3f", (double) parte / Math.max(1, total));
    }

    private static void ajuda() {
        System.out.println("MarcOS - simulador de sistemas operacionais\n"
                + "Compilar: javac -encoding UTF-8 -d out src/hardware/*.java src/so/*.java\n"
                + "Executar: java -cp out so.MarcOS [opcoes]\n"
                + "--carga ARQUIVO        Carga de trabalho (padrao: cargas/mista.txt)\n"
                + "--politica FCFS|RR|PRIORIDADE\n"
                + "--quantum NUM          Quantum do RR (padrao: 2)\n"
                + "--troca NUM            Custo de troca (padrao: 1)\n"
                + "--pagina NUM           Bytes por pagina (padrao: 16)\n"
                + "--molduras NUM         Molduras na RAM (padrao: 3)\n"
                + "--falta NUM            Tempo para resolver falta (padrao: 3)\n"
                + "--tempo-disco NUM      Tempo de E/S em disco (padrao: 4)\n"
                + "--tempo-teclado NUM    Tempo de E/S de caractere (padrao: 2)\n"
                + "--semente NUM          Semente registrada (padrao: 42)\n"
                + "--saida resumida|detalhada  Nivel de detalhes (padrao: resumida)\n"
                + "--log ARQUIVO          Gravar log em arquivo texto\n"
                + "--ajuda                 Mostrar ajuda");
    }

    public static void main(String[] args) {
        if (args.length == 0 || (args.length == 1 && args[0].equals("--menu"))) {
            new Laboratorio().iniciar();
            return;
        }
        if (args.length == 1 && args[0].equals("--ajuda")) {
            ajuda();
            return;
        }
        try {
            Configuracao configuracao = Configuracao.ler(args);
            new MarcOS(configuracao, true).executar();
        } catch (java.nio.file.NoSuchFileException erro) {
            System.err.println("Erro: arquivo nao encontrado: " + erro.getFile());
            System.exit(1);
        } catch (IOException erro) {
            System.err.println("Erro ao ler ou gravar arquivo: " + erro.getMessage());
            System.exit(1);
        } catch (Exception erro) {
            System.err.println("Erro: " + erro.getMessage());
            System.exit(1);
        }
    }
}
