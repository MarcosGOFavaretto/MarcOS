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
        testarErros();
        System.out.println("OK: " + aprovados + " verificacoes passaram.");
    }
}
