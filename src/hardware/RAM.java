package hardware;

import java.util.Arrays;

public class RAM {
    private final String[] donos;
    private final int[] paginas;

    public RAM(int quantidadeMolduras) {
        donos = new String[quantidadeMolduras];
        paginas = new int[quantidadeMolduras];
        Arrays.fill(paginas, -1);
    }

    public int molduraLivre() {
        for (int i = 0; i < donos.length; i++) {
            if (donos[i] == null) return i;
        }
        return -1;
    }

    public String dono(int moldura) {
        return donos[moldura];
    }

    public int pagina(int moldura) {
        return paginas[moldura];
    }

    public void carregar(int moldura, String processo, int pagina) {
        donos[moldura] = processo;
        paginas[moldura] = pagina;
    }

    public void liberar(int moldura) {
        donos[moldura] = null;
        paginas[moldura] = -1;
    }

    public int quantidadeMolduras() {
        return donos.length;
    }
}
