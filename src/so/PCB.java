package so;

import java.util.LinkedHashMap;
import java.util.Map;

public class PCB {
    final String id;
    final int chegada;
    final int prioridade;
    Estado estado = Estado.NOVO;
    final Map<Integer, Integer> tabelaPaginas = new LinkedHashMap<>();
    final Map<Integer, SistemaArquivos.Descritor> arquivosAbertos = new LinkedHashMap<>();
    int proximoDescritor = 3;
    int ultimoDescritor = -1;
    int fim = -1;

    public PCB(String id, int chegada, int prioridade) {
        this.id = id;
        this.chegada = chegada;
        this.prioridade = prioridade;
    }
}
