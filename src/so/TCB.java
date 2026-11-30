package so;

public class TCB {
    final String id;
    Estado estado = Estado.NOVO;
    int contadorPrograma;
    int restanteCPU;
    int instrucoesExecutadas;
    int quantumConsumido;
    int entradaPronto;
    int tempoEspera;
    int primeiroUsoCPU = -1;
    int fim = -1;
    int assincronasPendentes;
    int resultadosAssincronos;
    boolean aguardandoAssincronas;

    public TCB(String id) {
        this.id = id;
    }
}
