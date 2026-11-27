package so;

import hardware.Dispositivo;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Queue;

public class GerenciadorES {
    private static class Requisicao {
        final ThreadSimulada thread;
        final boolean bloqueante;

        Requisicao(ThreadSimulada thread, boolean bloqueante) {
            this.thread = thread;
            this.bloqueante = bloqueante;
        }
    }

    private static class FilaDispositivo {
        final Dispositivo hardware;
        final Queue<Requisicao> fila = new ArrayDeque<>();
        boolean ocupado;

        FilaDispositivo(Dispositivo hardware) {
            this.hardware = hardware;
        }
    }

    private final Map<String, FilaDispositivo> dispositivos = new LinkedHashMap<>();
    private final MarcOS nucleo;

    public GerenciadorES(MarcOS nucleo, Dispositivo disco, Dispositivo teclado) {
        this.nucleo = nucleo;
        dispositivos.put(disco.getNome(), new FilaDispositivo(disco));
        dispositivos.put(teclado.getNome(), new FilaDispositivo(teclado));
    }

    public void solicitar(ThreadSimulada thread, String nome, boolean bloqueante) {
        FilaDispositivo dispositivo = dispositivos.get(nome);
        if (dispositivo == null) throw new IllegalArgumentException("Dispositivo inexistente: " + nome);
        if (bloqueante) nucleo.mudarEstado(thread, Estado.BLOQUEADO, "esperando " + nome);
        dispositivo.fila.add(new Requisicao(thread, bloqueante));
        nucleo.registrar("ES_SOLICITADA", thread.nome() + " -> " + nome
                + (bloqueante ? " (bloqueante)" : " (assincrona)"));
        iniciarProxima(dispositivo);
    }

    private void iniciarProxima(FilaDispositivo dispositivo) {
        if (dispositivo.ocupado || dispositivo.fila.isEmpty()) return;
        dispositivo.ocupado = true;
        Requisicao requisicao = dispositivo.fila.remove();
        int fim = nucleo.tempo() + dispositivo.hardware.getTempoServico();
        nucleo.registrar("ES_INICIO", requisicao.thread.nome() + " em " + dispositivo.hardware.getNome());
        nucleo.agendar(fim, () -> {
            dispositivo.hardware.concluirAtendimento();
            dispositivo.ocupado = false;
            nucleo.registrar("INTERRUPCAO", "Fim da E/S " + dispositivo.hardware.getNome()
                    + " para " + requisicao.thread.nome());
            if (requisicao.bloqueante) {
                nucleo.tornarPronta(requisicao.thread, "fim da E/S");
            } else {
                nucleo.registrar("ES_ASSINCRONA_OK", "Resultado disponivel para " + requisicao.thread.nome());
            }
            iniciarProxima(dispositivo);
        });
    }

    public Map<String, Integer> temposOcupados() {
        Map<String, Integer> tempos = new LinkedHashMap<>();
        for (var entrada : dispositivos.entrySet()) {
            tempos.put(entrada.getKey(), entrada.getValue().hardware.getTempoOcupado());
        }
        return tempos;
    }
}
