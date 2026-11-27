package so;

public record Operacao(String tipo, String valor) {
    public int numero() {
        return Integer.parseInt(valor);
    }
}
