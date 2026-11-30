package so;

import hardware.Disco;
import hardware.RAM;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public class TestesMarcOS {
    private static int aprovados;

    private static void verificar(boolean condicao, String mensagem) {
        if (!condicao) throw new AssertionError(mensagem);
        aprovados++;
    }

    private static void falhaEsperada(Runnable acao, String descricao) {
        try {
            acao.run();
            throw new AssertionError("Deveria falhar: " + descricao);
        } catch (IllegalArgumentException | IllegalStateException esperado) {
            aprovados++;
        }
    }

    private static MarcOS.Resultado simular(String carga, String politica, int quantum, int troca) throws Exception {
        Configuracao configuracao = Configuracao.ler(new String[] {
                "--carga", carga, "--politica", politica,
                "--quantum", String.valueOf(quantum), "--troca", String.valueOf(troca)
        });
        return new MarcOS(configuracao, false).executar();
    }

    private static MarcOS.Resultado simularTexto(String carga, String... opcoes) throws Exception {
        Path temporario = Files.createTempFile("carga-teste", ".txt");
        try {
            Files.writeString(temporario, carga);
            String[] argumentos = new String[opcoes.length + 2];
            argumentos[0] = "--carga";
            argumentos[1] = temporario.toString();
            System.arraycopy(opcoes, 0, argumentos, 2, opcoes.length);
            return new MarcOS(Configuracao.ler(argumentos), false).executar();
        } finally {
            Files.deleteIfExists(temporario);
        }
    }

    private static String linha(String log, String inicio) {
        for (String l : log.split("\n")) if (l.contains(inicio)) return l;
        return "";
    }

    private static void testarMetricas() throws Exception {
        // FCFS com troca 1: P1 (3 de CPU) roda de 1 a 4; P2 (2 de CPU) sai da fila em t=4 e roda de 5 a 7.
        MarcOS.Resultado r = simular("cargas/verificacao.txt", "FCFS", 2, 1);
        verificar(linha(r.log(), "METRICA_THREAD        | P1/T1").endsWith("espera=0 resposta=1 retorno=4"),
                "Metricas de P1: espera nao inclui a troca de contexto");
        verificar(linha(r.log(), "METRICA_THREAD        | P2/T1").endsWith("espera=4 resposta=5 retorno=7"),
                "Metricas de P2: espera, resposta e retorno");
        verificar(r.tempoTotal() == 7 && r.tempoCPU() == 5 && r.sobrecarga() == 2, "Tempo total, CPU util e sobrecarga");
    }

    private static void testarAssincronaEFaltaCompartilhada() throws Exception {
        MarcOS.Resultado async = simularTexto("P1;0;1;T1;IO_ASYNC:DISCO\n", "--troca", "0");
        verificar(async.log().indexOf("ES_ASSINCRONA_OK") < async.log().indexOf("FIM_THREAD"),
                "Thread so termina depois de receber o resultado assincrono");
        verificar(async.log().contains("aguardando resultado de E/S assincrona") && async.processosFinalizados() == 1,
                "Espera do resultado assincrono sem usar CPU");
        MarcOS.Resultado compartilhada = simularTexto("P1;0;1;T1;MEM:0,CPU:1\nP1;0;1;T2;MEM:5,CPU:1\n",
                "--politica", "FCFS", "--troca", "0");
        verificar(compartilhada.faltasPagina() == 1 && compartilhada.log().contains("MEM_AGUARDA"),
                "Duas threads na mesma pagina geram um unico carregamento");
    }

    private static void testarEscalonadores() throws Exception {
        MarcOS.Resultado fcfs = simular("cargas/verificacao.txt", "FCFS", 1, 0);
        MarcOS.Resultado rr = simular("cargas/verificacao.txt", "RR", 1, 0);
        MarcOS.Resultado prioridade = simular("cargas/verificacao.txt", "PRIORIDADE", 1, 0);
        verificar(fcfs.tempoTotal() == 5 && rr.tempoTotal() == 5, "Duas cargas CPU precisam de 5 ticks");
        verificar(fcfs.log().indexOf("DESPACHO              | P1/T1") <
                fcfs.log().indexOf("DESPACHO              | P2/T1"), "FCFS atende P1 antes de P2");
        verificar(rr.trocas() == 5, "RR com quantum 1 deve realizar 5 despachos");
        verificar(fcfs.trocas() == 2 && prioridade.trocas() == 2, "Escalonadores nao preemptivos");
        verificar(rr.log().contains("PREEMPCAO") && !fcfs.log().contains("PREEMPCAO"), "Preempcao depende de RR");
        verificar(rr.tempoCPU() == 5 && rr.sobrecarga() == 0, "Uso da CPU sem sobrecarga");

        MarcOS.Resultado custoso = simular("cargas/verificacao.txt", "RR", 1, 2);
        verificar(custoso.tempoTotal() == 15 && custoso.sobrecarga() == 10, "Custo de troca deve alterar o tempo");
        verificar(custoso.log().contains("TROCA_INICIO") && custoso.log().contains("TROCA_FIM"), "Logs da troca");
        verificar(rr.log().equals(simular("cargas/verificacao.txt", "RR", 1, 0).log()), "Reprodutibilidade do log");

        Path temporario = Files.createTempFile("prioridades", ".txt");
        try {
            Files.writeString(temporario, "BAIXA;0;9;T1;CPU:2\nALTA;0;1;T1;CPU:1\n");
            Configuracao config = Configuracao.ler(new String[] { "--carga", temporario.toString(), "--politica", "PRIORIDADE", "--troca", "0" });
            String log = new MarcOS(config, false).executar().log();
            verificar(log.indexOf("DESPACHO              | ALTA/T1") < log.indexOf("DESPACHO              | BAIXA/T1"),
                    "Prioridade numericamente menor deve ser atendida primeiro");
        } finally {
            Files.deleteIfExists(temporario);
        }
    }

    private static void testarMemoria() {
        RAM ram = new RAM(2);
        Processo p1 = new Processo("P1", 0, 1);
        Processo p2 = new Processo("P2", 0, 1);
        Map<String, Processo> processos = new LinkedHashMap<>();
        processos.put("P1", p1);
        processos.put("P2", p2);
        GerenciadorMemoria memoria = new GerenciadorMemoria(ram, 16, processos);
        verificar(memoria.paginaDoEndereco(31) == 1, "Traducao de endereco virtual");
        verificar(!memoria.acessar(p1, 0), "Primeira referencia gera falta");
        memoria.carregar(p1, 0);
        verificar(memoria.acessar(p1, 15), "Pagina residente gera acerto");
        memoria.carregar(p1, 1);
        verificar(memoria.carregar(p2, 0).contains("FIFO remove P1:0"), "FIFO remove pagina mais antiga");
        verificar(!p1.pcb.tabelaPaginas.containsKey(0) && p1.pcb.tabelaPaginas.containsKey(1),
                "Tabela de paginas atualizada apos substituicao");
        memoria.liberar(p1);
        verificar(ram.molduraLivre() >= 0, "Liberacao de RAM no fim do processo");
    }

    private static void testarArquivos() {
        SistemaArquivos arquivos = new SistemaArquivos(new Disco(5, 4));
        Processo processo = new Processo("P1", 0, 1);
        arquivos.criarDiretorio("/dados", 0);
        arquivos.criarArquivo("/dados/teste", 1);
        verificar(arquivos.listar("/").contains("dados/"), "Listar diretorio raiz");
        int fd = arquivos.abrir(processo, "/dados/teste", "RW");
        verificar(fd == 3 && arquivos.arquivosAbertosGlobalmente() == 1, "Descritor e tabela global");
        arquivos.escrever(processo, fd, "abcdef", 2);
        arquivos.fechar(processo, fd);
        int somenteLeitura = arquivos.abrir(processo, "/dados/teste", "R");
        verificar(arquivos.ler(processo, somenteLeitura, 3).equals("abc"), "Leitura sequencial 1");
        verificar(arquivos.ler(processo, somenteLeitura, 3).equals("def"), "Leitura sequencial 2");
        falhaEsperada(() -> arquivos.escrever(processo, somenteLeitura, "X", 3), "Gravacao com descritor R");
        falhaEsperada(() -> arquivos.remover("/dados/teste", 3), "Remover arquivo aberto");
        arquivos.fechar(processo, somenteLeitura);
        falhaEsperada(() -> arquivos.ler(processo, somenteLeitura, 1), "Ler descritor fechado");
        falhaEsperada(() -> arquivos.remover("/naoexiste", 3), "Remover caminho inexistente");
        falhaEsperada(() -> arquivos.remover("/dados", 3), "Remover pasta nao vazia");
        arquivos.remover("/dados/teste", 3);
        verificar(arquivos.listar("/dados").equals("(vazio)"), "Remocao libera arquivo");
        arquivos.remover("/dados", 3);
        verificar(arquivos.arquivosAbertosGlobalmente() == 0, "Fechamento libera tabela global");
    }

    private static void testarESeIntegracao() throws Exception {
        MarcOS.Resultado io = simular("cargas/io.txt", "RR", 2, 0);
        verificar(io.log().contains("ES_SOLICITADA") && io.log().contains("INTERRUPCAO"), "E/S e interrupcao");
        verificar(io.log().contains("EXECUTANDO -> BLOQUEADO (esperando DISCO)"), "E/S bloqueia thread");
        verificar(io.log().contains("BLOQUEADO -> PRONTO (fim da E/S)"), "E/S desbloqueia thread");
        verificar(io.log().contains("ES_ASSINCRONA_OK"), "E/S nao bloqueante gera retorno");
        verificar(io.dispositivos().get("DISCO") == 8, "Disco atende duas requisicoes em sequencia");
        MarcOS.Resultado mista = simular("cargas/mista.txt", "RR", 2, 1);
        verificar(mista.processosFinalizados() == 3, "Todos os processos finalizados");
        verificar(mista.faltasPagina() >= 1, "Simulacao integrada inclui faltas de pagina");
        verificar(mista.log().contains("FIFO remove"), "Simulacao integrada inclui substituicao FIFO");
        verificar(mista.log().contains("ARQUIVO               | P1/T1 - Escrito"), "Operacao em arquivo durante simulacao");
    }

    private static void testarErros() throws Exception {
        falhaEsperada(() -> Configuracao.ler(new String[] { "--quantum", "0" }), "Quantum invalido");
        falhaEsperada(() -> Configuracao.ler(new String[] { "--politica", "DESCONHECIDA" }), "Politica invalida");
        try {
            Configuracao.ler(new String[] { "--carga", "cargas/nao_existe.txt" });
            throw new AssertionError("Carga inexistente foi aceita");
        } catch (IllegalArgumentException esperado) {
            verificar(esperado.getMessage().contains("nao encontrado"), "Mensagem clara para carga inexistente");
        }
        try {
            Configuracao.ler(new String[] { "--quantum", "abc" });
            throw new AssertionError("Quantum nao numerico foi aceito");
        } catch (IllegalArgumentException esperado) {
            verificar(esperado.getMessage().contains("--quantum"), "Mensagem clara para numero invalido");
        }
        Path temporario = Files.createTempFile("carga-invalida", ".txt");
        try {
            Files.writeString(temporario, "P1;0;1;T1;CPU:-1\n");
            try {
                CargaTrabalho.ler(temporario);
                throw new AssertionError("Carga invalida foi aceita");
            } catch (IllegalArgumentException esperado) {
                verificar(esperado.getMessage().contains("Linha 1"), "Erro com numero da linha");
            }
        } finally {
            Files.deleteIfExists(temporario);
        }
    }

    public static void main(String[] args) throws Exception {
        testarEscalonadores();
        testarMemoria();
        testarArquivos();
        testarESeIntegracao();
        testarMetricas();
        testarAssincronaEFaltaCompartilhada();
        testarErros();
        System.out.println("OK: " + aprovados + " verificacoes passaram.");
    }
}
