package so;

import java.util.ArrayList;
import java.util.List;

public class Processo {
    final PCB pcb;
    final List<ThreadSimulada> threads = new ArrayList<>();

    public Processo(String id, int chegada, int prioridade) {
        pcb = new PCB(id, chegada, prioridade);
    }

    public void adicionarThread(String id, List<Operacao> operacoes) {
        threads.add(new ThreadSimulada(id, this, operacoes));
    }

    public boolean terminou() {
        return threads.stream().allMatch(t -> t.tcb.estado == Estado.FINALIZADO);
    }

    public String id() {
        return pcb.id;
    }
}
