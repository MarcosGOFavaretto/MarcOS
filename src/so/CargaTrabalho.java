package so;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CargaTrabalho {
    public static Map<String, Processo> ler(Path arquivo) throws IOException {
        Map<String, Processo> processos = new LinkedHashMap<>();
        Set<String> identificadores = new HashSet<>();
        int numeroLinha = 0;
        for (String linha : Files.readAllLines(arquivo)) {
            numeroLinha++;
            linha = linha.trim();
            if (linha.isEmpty() || linha.startsWith("#")) continue;
            try {
                String[] campos = linha.split(";", -1);
                if (campos.length != 5) throw new IllegalArgumentException("Esperados 5 campos separados por ;");
                String id = campos[0].trim();
                int chegada = Integer.parseInt(campos[1].trim());
                int prioridade = Integer.parseInt(campos[2].trim());
                String idThread = campos[3].trim();
                if (id.isEmpty() || idThread.isEmpty() || chegada < 0 || prioridade < 0) {
                    throw new IllegalArgumentException("Identificador, chegada ou prioridade invalida");
                }
                if (!identificadores.add(id + "/" + idThread)) {
                    throw new IllegalArgumentException("Thread repetida");
                }
                Processo processo = processos.get(id);
                if (processo == null) {
                    processo = new Processo(id, chegada, prioridade);
                    processos.put(id, processo);
                } else if (processo.pcb.chegada != chegada || processo.pcb.prioridade != prioridade) {
                    throw new IllegalArgumentException("Threads do mesmo processo devem ter chegada e prioridade iguais");
                }
                List<Operacao> operacoes = new ArrayList<>();
                for (String comando : campos[4].split(",", -1)) {
                    String[] partes = comando.trim().split(":", 2);
                    String tipo = partes[0].trim().toUpperCase();
                    String valor = partes.length > 1 ? partes[1].trim() : "";
                    validar(tipo, valor);
                    operacoes.add(new Operacao(tipo, valor));
                }
                processo.adicionarThread(idThread, operacoes);
            } catch (IllegalArgumentException erro) {
                throw new IllegalArgumentException("Linha " + numeroLinha + " da carga: " + erro.getMessage());
            }
        }
        if (processos.isEmpty()) throw new IllegalArgumentException("Carga sem processos");
        return processos;
    }

    private static void validar(String tipo, String valor) {
        switch (tipo) {
            case "CPU", "LER", "MEM" -> {
                int numero = Integer.parseInt(valor);
                if (numero < 0 || tipo.equals("CPU") && numero == 0) {
                    throw new IllegalArgumentException(tipo + " precisa de um numero valido");
                }
            }
            case "IO", "IO_ASYNC" -> {
                if (!valor.equals("DISCO") && !valor.equals("TECLADO")) {
                    throw new IllegalArgumentException("E/S aceita DISCO ou TECLADO");
                }
            }
            case "CRIAR", "MKDIR", "REMOVER", "LISTAR" -> {
                if (!valor.startsWith("/")) throw new IllegalArgumentException("Caminho deve comecar por /");
            }
            case "ABRIR" -> {
                int separador = valor.lastIndexOf(':');
                if (separador < 1 || !valor.startsWith("/")) {
                    throw new IllegalArgumentException("ABRIR exige /caminho:R, :W ou :RW");
                }
                String modo = valor.substring(separador + 1);
                if (!modo.equals("R") && !modo.equals("W") && !modo.equals("RW")) {
                    throw new IllegalArgumentException("Modo invalido de abertura");
                }
            }
            case "ESCREVER" -> {
                if (valor.isBlank()) throw new IllegalArgumentException("ESCREVER precisa de texto");
            }
            case "FECHAR" -> {
                if (!valor.isEmpty()) throw new IllegalArgumentException("FECHAR nao aceita argumento");
            }
            default -> throw new IllegalArgumentException("Operacao desconhecida: " + tipo);
        }
    }
}
