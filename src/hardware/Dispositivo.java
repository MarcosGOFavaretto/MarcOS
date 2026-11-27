package hardware;

public class Dispositivo {
    private final String nome;
    private final String tipo;
    private final int tempoServico;
    private int tempoOcupado;

    public Dispositivo(String nome, String tipo, int tempoServico) {
        this.nome = nome;
        this.tipo = tipo;
        this.tempoServico = tempoServico;
    }

    public String getNome() {
        return nome;
    }

    public String getTipo() {
        return tipo;
    }

    public int getTempoServico() {
        return tempoServico;
    }

    public void concluirAtendimento() {
        tempoOcupado += tempoServico;
    }

    public int getTempoOcupado() {
        return tempoOcupado;
    }
}
