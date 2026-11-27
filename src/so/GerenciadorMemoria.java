package so;

import hardware.RAM;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;

public class GerenciadorMemoria {
    private final RAM ram;
    private final int tamanhoPagina;
    private final Map<String, Processo> processos;
    private final Deque<Integer> ordemFIFO = new ArrayDeque<>();
    private int referencias;
    private int acertos;
    private int faltas;

    public GerenciadorMemoria(RAM ram, int tamanhoPagina, Map<String, Processo> processos) {
        this.ram = ram;
        this.tamanhoPagina = tamanhoPagina;
        this.processos = processos;
    }

    public int paginaDoEndereco(int endereco) {
        if (endereco < 0) throw new IllegalArgumentException("Endereco negativo");
        return endereco / tamanhoPagina;
    }

    public boolean acessar(Processo processo, int endereco) {
        referencias++;
        if (processo.pcb.tabelaPaginas.containsKey(paginaDoEndereco(endereco))) {
            acertos++;
            return true;
        }
        faltas++;
        return false;
    }

    public String carregar(Processo processo, int pagina) {
        if (processo.pcb.tabelaPaginas.containsKey(pagina)) return "Pagina ja residente";
        int moldura = ram.molduraLivre();
        String mensagem = "Pagina " + pagina + " de " + processo.id();
        if (moldura < 0) {
            moldura = ordemFIFO.removeFirst();
            Processo antigo = processos.get(ram.dono(moldura));
            int paginaAntiga = ram.pagina(moldura);
            antigo.pcb.tabelaPaginas.remove(paginaAntiga);
            mensagem += "; FIFO remove " + antigo.id() + ":" + paginaAntiga;
        }
        ram.carregar(moldura, processo.id(), pagina);
        processo.pcb.tabelaPaginas.put(pagina, moldura);
        ordemFIFO.addLast(moldura);
        return mensagem + " -> moldura " + moldura;
    }

    public void liberar(Processo processo) {
        for (int moldura : processo.pcb.tabelaPaginas.values()) {
            ram.liberar(moldura);
            ordemFIFO.remove(moldura);
        }
        processo.pcb.tabelaPaginas.clear();
    }

    public int referencias() { return referencias; }
    public int acertos() { return acertos; }
    public int faltas() { return faltas; }
}
