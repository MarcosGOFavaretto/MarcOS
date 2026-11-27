package so;

import java.util.Comparator;
import java.util.List;

interface PoliticaEscalonamento {
    ThreadSimulada escolher(List<ThreadSimulada> prontos);
    boolean usaQuantum();
    String nome();
}

public class Politicas {
    public static PoliticaEscalonamento criar(String nome) {
        return switch (nome.toUpperCase()) {
            case "FCFS" -> new FCFS();
            case "RR" -> new RoundRobin();
            case "PRIORIDADE" -> new Prioridades();
            default -> throw new IllegalArgumentException("Politica desconhecida: " + nome);
        };
    }
}

class FCFS implements PoliticaEscalonamento {
    public ThreadSimulada escolher(List<ThreadSimulada> prontos) {
        return prontos.remove(0);
    }
    public boolean usaQuantum() { return false; }
    public String nome() { return "FCFS"; }
}

class RoundRobin implements PoliticaEscalonamento {
    public ThreadSimulada escolher(List<ThreadSimulada> prontos) {
        return prontos.remove(0);
    }
    public boolean usaQuantum() { return true; }
    public String nome() { return "Round Robin"; }
}

class Prioridades implements PoliticaEscalonamento {
    public ThreadSimulada escolher(List<ThreadSimulada> prontos) {
        ThreadSimulada selecionada = prontos.stream()
                .min(Comparator.comparingInt(t -> t.processo.pcb.prioridade))
                .orElseThrow();
        prontos.remove(selecionada);
        return selecionada;
    }
    public boolean usaQuantum() { return false; }
    public String nome() { return "Prioridades nao preemptivas"; }
}
