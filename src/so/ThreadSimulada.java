package so;

import java.util.List;

public class ThreadSimulada {
    final Processo processo;
    final TCB tcb;
    final List<Operacao> operacoes;

    public ThreadSimulada(String id, Processo processo, List<Operacao> operacoes) {
        this.tcb = new TCB(id);
        this.processo = processo;
        this.operacoes = List.copyOf(operacoes);
    }

    public Operacao operacaoAtual() {
        return tcb.contadorPrograma < operacoes.size() ? operacoes.get(tcb.contadorPrograma) : null;
    }

    public void avancar() {
        tcb.contadorPrograma++;
    }

    public String nome() {
        return processo.id() + "/" + tcb.id;
    }
}
