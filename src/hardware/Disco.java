package hardware;

import java.util.Arrays;

public class Disco {
    private final byte[][] blocos;
    private final boolean[] ocupados;

    public Disco(int quantidadeBlocos, int tamanhoBloco) {
        blocos = new byte[quantidadeBlocos][tamanhoBloco];
        ocupados = new boolean[quantidadeBlocos];
    }

    public int reservarBloco() {
        for (int i = 0; i < blocos.length; i++) {
            if (!ocupados[i]) {
                ocupados[i] = true;
                return i;
            }
        }
        throw new IllegalStateException("Disco cheio");
    }

    public int blocosLivres() {
        int livres = 0;
        for (boolean ocupado : ocupados) if (!ocupado) livres++;
        return livres;
    }

    public void gravarBloco(int indice, byte[] dados) {
        if (!ocupados[indice] || dados.length > tamanhoBloco()) {
            throw new IllegalArgumentException("Bloco invalido para gravacao");
        }
        Arrays.fill(blocos[indice], (byte) 0);
        System.arraycopy(dados, 0, blocos[indice], 0, dados.length);
    }

    public byte[] lerBloco(int indice) {
        if (!ocupados[indice]) throw new IllegalArgumentException("Bloco nao ocupado");
        return Arrays.copyOf(blocos[indice], tamanhoBloco());
    }

    public void liberarBloco(int indice) {
        ocupados[indice] = false;
        Arrays.fill(blocos[indice], (byte) 0);
    }

    public int tamanhoBloco() {
        return blocos[0].length;
    }
}
