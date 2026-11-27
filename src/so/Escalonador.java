package so;

import java.util.ArrayList;
import java.util.List;

public class Escalonador {
    private final PoliticaEscalonamento politica;
    private final List<ThreadSimulada> prontos = new ArrayList<>();

    public Escalonador(PoliticaEscalonamento politica) {
        this.politica = politica;
    }

    public void adicionar(ThreadSimulada thread) {
        prontos.add(thread);
    }

    public ThreadSimulada proximo() {
        return prontos.isEmpty() ? null : politica.escolher(prontos);
    }

    public boolean usaQuantum() {
        return politica.usaQuantum();
    }

    public String nome() {
        return politica.nome();
    }
}
