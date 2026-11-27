package so;

import hardware.Disco;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SistemaArquivos {
    static class No {
        final String nome;
        final boolean diretorio;
        final int criacao;
        int modificacao;
        boolean podeLer = true;
        boolean podeEscrever = true;
        int tamanho;
        final List<Integer> blocos = new ArrayList<>();
        final Map<String, No> filhos = new LinkedHashMap<>();

        No(String nome, boolean diretorio, int tempo) {
            this.nome = nome;
            this.diretorio = diretorio;
            this.criacao = tempo;
            this.modificacao = tempo;
        }
    }

    public static class Descritor {
        final No arquivo;
        final String modo;
        int posicao;

        Descritor(No arquivo, String modo) {
            this.arquivo = arquivo;
            this.modo = modo;
        }
    }

    private final No raiz = new No("/", true, 0);
    private final Disco disco;
    private final Map<No, Integer> tabelaGlobal = new LinkedHashMap<>();

    public SistemaArquivos(Disco disco) {
        this.disco = disco;
    }

    private String[] partes(String caminho) {
        if (caminho == null || !caminho.startsWith("/") || caminho.contains("//")
                || caminho.contains("/./") || caminho.contains("/../") || caminho.endsWith("/.")
                || caminho.endsWith("/..")) {
            throw new IllegalArgumentException("Caminho invalido: " + caminho);
        }
        if (caminho.equals("/")) return new String[0];
        String[] partes = caminho.substring(1).split("/", -1);
        for (String parte : partes) if (parte.isBlank()) throw new IllegalArgumentException("Caminho invalido");
        return partes;
    }

    private No localizar(String caminho) {
        No atual = raiz;
        for (String parte : partes(caminho)) {
            if (!atual.diretorio) throw new IllegalArgumentException("Nao e diretorio: " + parte);
            atual = atual.filhos.get(parte);
            if (atual == null) throw new IllegalArgumentException("Nao existe: " + caminho);
        }
        return atual;
    }

    private void criar(String caminho, boolean diretorio, int tempo) {
        String[] nomes = partes(caminho);
        if (nomes.length == 0) throw new IllegalArgumentException("Nao pode criar na raiz");
        int ultimaBarra = caminho.lastIndexOf('/');
        String pai = ultimaBarra == 0 ? "/" : caminho.substring(0, ultimaBarra);
        No pasta = localizar(pai);
        if (!pasta.diretorio || !pasta.podeEscrever) throw new IllegalArgumentException("Pasta sem permissao");
        String nome = nomes[nomes.length - 1];
        if (pasta.filhos.containsKey(nome)) throw new IllegalArgumentException("Ja existe: " + caminho);
        pasta.filhos.put(nome, new No(nome, diretorio, tempo));
        pasta.modificacao = tempo;
    }

    public void criarDiretorio(String caminho, int tempo) {
        criar(caminho, true, tempo);
    }

    public void criarArquivo(String caminho, int tempo) {
        criar(caminho, false, tempo);
    }

    public int abrir(Processo processo, String caminho, String modo) {
        if (!modo.equals("R") && !modo.equals("W") && !modo.equals("RW")) {
            throw new IllegalArgumentException("Modo deve ser R, W ou RW");
        }
        No arquivo = localizar(caminho);
        if (arquivo.diretorio) throw new IllegalArgumentException("Nao pode abrir diretorio");
        if (modo.contains("R") && !arquivo.podeLer || modo.contains("W") && !arquivo.podeEscrever) {
            throw new IllegalArgumentException("Permissao negada");
        }
        int fd = processo.pcb.proximoDescritor++;
        processo.pcb.arquivosAbertos.put(fd, new Descritor(arquivo, modo));
        processo.pcb.ultimoDescritor = fd;
        tabelaGlobal.merge(arquivo, 1, Integer::sum);
        return fd;
    }

    private Descritor descritor(Processo processo, int fd) {
        Descritor descritor = processo.pcb.arquivosAbertos.get(fd);
        if (descritor == null) throw new IllegalArgumentException("Descritor fechado: " + fd);
        return descritor;
    }

    public String ler(Processo processo, int fd, int quantidade) {
        if (quantidade < 0) throw new IllegalArgumentException("Quantidade negativa");
        Descritor aberto = descritor(processo, fd);
        if (!aberto.modo.contains("R")) throw new IllegalArgumentException("Arquivo sem permissao de leitura no descritor");
        byte[] conteudo = conteudo(aberto.arquivo);
        int fim = Math.min(conteudo.length, aberto.posicao + quantidade);
        byte[] trecho = Arrays.copyOfRange(conteudo, aberto.posicao, fim);
        aberto.posicao = fim;
        return new String(trecho, StandardCharsets.UTF_8);
    }

    public void escrever(Processo processo, int fd, String texto, int tempo) {
        Descritor aberto = descritor(processo, fd);
        if (!aberto.modo.contains("W")) throw new IllegalArgumentException("Arquivo sem permissao de escrita no descritor");
        byte[] anteriores = conteudo(aberto.arquivo);
        byte[] novos = texto.getBytes(StandardCharsets.UTF_8);
        byte[] total = Arrays.copyOf(anteriores, anteriores.length + novos.length);
        System.arraycopy(novos, 0, total, anteriores.length, novos.length);

        int necessarios = (total.length + disco.tamanhoBloco() - 1) / disco.tamanhoBloco();
        int adicionais = necessarios - aberto.arquivo.blocos.size();
        if (adicionais > disco.blocosLivres()) throw new IllegalStateException("Sem espaco no disco");
        for (int i = 0; i < adicionais; i++) aberto.arquivo.blocos.add(disco.reservarBloco());
        for (int i = 0; i < necessarios; i++) {
            int inicio = i * disco.tamanhoBloco();
            int fim = Math.min(total.length, inicio + disco.tamanhoBloco());
            disco.gravarBloco(aberto.arquivo.blocos.get(i), Arrays.copyOfRange(total, inicio, fim));
        }
        aberto.arquivo.tamanho = total.length;
        aberto.arquivo.modificacao = tempo;
        aberto.posicao = total.length;
    }

    private byte[] conteudo(No arquivo) {
        byte[] dados = new byte[arquivo.tamanho];
        int posicao = 0;
        for (int bloco : arquivo.blocos) {
            byte[] parte = disco.lerBloco(bloco);
            int quantidade = Math.min(parte.length, dados.length - posicao);
            System.arraycopy(parte, 0, dados, posicao, quantidade);
            posicao += quantidade;
        }
        return dados;
    }

    public void fechar(Processo processo, int fd) {
        Descritor aberto = descritor(processo, fd);
        processo.pcb.arquivosAbertos.remove(fd);
        int restantes = tabelaGlobal.get(aberto.arquivo) - 1;
        if (restantes == 0) tabelaGlobal.remove(aberto.arquivo);
        else tabelaGlobal.put(aberto.arquivo, restantes);
        processo.pcb.ultimoDescritor = processo.pcb.arquivosAbertos.keySet().stream()
                .mapToInt(Integer::intValue).max().orElse(-1);
    }

    public void fecharTodos(Processo processo) {
        for (int fd : new ArrayList<>(processo.pcb.arquivosAbertos.keySet())) {
            fechar(processo, fd);
        }
    }

    public void remover(String caminho, int tempo) {
        String[] nomes = partes(caminho);
        if (nomes.length == 0) throw new IllegalArgumentException("Nao pode remover raiz");
        int ultimaBarra = caminho.lastIndexOf('/');
        String pai = ultimaBarra == 0 ? "/" : caminho.substring(0, ultimaBarra);
        No pasta = localizar(pai);
        No arquivo = pasta.filhos.get(nomes[nomes.length - 1]);
        if (arquivo == null) throw new IllegalArgumentException("Nao existe: " + caminho);
        if (arquivo.diretorio && !arquivo.filhos.isEmpty()) throw new IllegalArgumentException("Diretorio nao vazio");
        if (tabelaGlobal.containsKey(arquivo)) throw new IllegalArgumentException("Arquivo ainda aberto");
        for (int bloco : arquivo.blocos) disco.liberarBloco(bloco);
        pasta.filhos.remove(arquivo.nome);
        pasta.modificacao = tempo;
    }

    public String listar(String caminho) {
        No pasta = localizar(caminho);
        if (!pasta.diretorio) throw new IllegalArgumentException("Nao e diretorio");
        if (pasta.filhos.isEmpty()) return "(vazio)";
        List<String> nomes = new ArrayList<>();
        for (No arquivo : pasta.filhos.values()) {
            nomes.add(arquivo.nome + (arquivo.diretorio ? "/" : " (" + arquivo.tamanho + " bytes)"));
        }
        return String.join(", ", nomes);
    }

    public int arquivosAbertosGlobalmente() {
        return tabelaGlobal.values().stream().mapToInt(Integer::intValue).sum();
    }
}
