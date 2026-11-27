package hardware;

public class CPU {
    private int tempoUtil;
    private int tempoTroca;

    public void executar() {
        tempoUtil++;
    }

    public void trocarContexto() {
        tempoTroca++;
    }

    public int getTempoUtil() {
        return tempoUtil;
    }

    public int getTempoTroca() {
        return tempoTroca;
    }
}
