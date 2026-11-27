# MarcOS

Simulador didático de sistemas operacionais feito em **Java 17**, com interface por terminal. Os processos e threads são objetos Java: o MarcOS não executa processos reais do computador, não usa `java.lang.Thread` para simular escalonamento e não depende da velocidade da máquina.

A simulação usa um **relógio lógico**. Uma unidade de `CPU` gasta um tick; E/S, atendimento de falta de página e trocas de contexto gastam o tempo configurado. O programa registra os eventos, calcula métricas e termina sozinho.

## Compilação e execução

Abra um terminal na pasta do projeto. Requer JDK 17 ou superior.

```bash
javac --release 17 -encoding UTF-8 -d out src/hardware/*.java src/so/*.java
java -cp out so.MarcOS
```

O segundo comando executa `cargas/mista.txt` com Round Robin, quantum 2 e custo de troca 1.

Para experimentar outras políticas e gravar o log:

```bash
java -cp out so.MarcOS --carga cargas/cpu.txt --politica FCFS --log fcfs.log
java -cp out so.MarcOS --carga cargas/cpu.txt --politica RR --quantum 4 --troca 1
java -cp out so.MarcOS --carga cargas/cpu.txt --politica PRIORIDADE
java -cp out so.MarcOS --ajuda
```

Opções disponíveis: `--carga`, `--politica` (`FCFS`, `RR`, `PRIORIDADE`), `--quantum`, `--troca`, `--pagina`, `--molduras`, `--falta`, `--tempo-disco`, `--tempo-teclado`, `--semente`, `--log`.

Valores padrão: quantum 2, troca 1, página 16, 3 molduras, falta de página 3, E/S do disco 4 e E/S do teclado 2 ticks. A semente padrão é 42, registrada no log; nenhum algoritmo atual utiliza aleatoriedade.

## Organização do código

```text
MarcOS/
├── src/
│   ├── hardware/
│   │   ├── CPU.java               Contagem de execução e de trocas
│   │   ├── RAM.java               Molduras de memória física
│   │   ├── Disco.java             Blocos físicos de bytes
│   │   └── Dispositivo.java       Tempo de serviço da E/S
│   └── so/
│       ├── MarcOS.java            Clock, eventos e integração
│       ├── Processo.java          Processo e suas threads
│       ├── ThreadSimulada.java    Unidade escalonável
│       ├── PCB.java / TCB.java    Blocos de controle
│       ├── Escalonador.java       Fila de prontos
│       ├── Politicas.java         FCFS, RR e prioridades
│       ├── GerenciadorMemoria.java Paginação e FIFO
│       ├── GerenciadorES.java     Filas por dispositivo
│       ├── SistemaArquivos.java   Pastas, arquivos e descritores
│       ├── CargaTrabalho.java     Leitura dos cenários
│       ├── Configuracao.java      Opções de execução
│       ├── Estado.java            Estados possíveis
│       └── Operacao.java          Instruções simuladas
├── cargas/                        Cenários editáveis
├── testes/                        Testes automatizados
├── DIAGRAMA.md                    Diagrama de classes
└── EXPERIMENTOS.md                Comparações e resultados
```

## Formato das cargas

Cada linha não vazia, fora os comentários iniciados com `#`, define **uma thread**:

```text
processo;chegada;prioridade;thread;operacao,operacao,...
P1;0;2;T1;CPU:3,MEM:0,CPU:2,IO:DISCO,CPU:1
P1;0;2;T2;CPU:1,IO:TECLADO,CPU:2
```

As duas threads de P1 são do mesmo processo, têm a mesma chegada e prioridade, e compartilham a tabela de páginas e os arquivos abertos. Menor número de prioridade significa **maior prioridade**. Processos com múltiplas threads devem repetir o mesmo instante de chegada e a mesma prioridade. Threads com o mesmo identificador dentro de um processo são inválidas.

| Instrução | Significado |
|---|---|
| `CPU:3` | Usa 3 unidades de CPU |
| `MEM:32` | Acessa o endereço virtual 32; pode gerar falta de página |
| `IO:DISCO` | E/S bloqueante no dispositivo de bloco |
| `IO:TECLADO` | E/S bloqueante no dispositivo de caractere |
| `IO_ASYNC:TECLADO` | E/S não bloqueante, com conclusão assíncrona no log |
| `MKDIR:/dados` | Cria diretório |
| `CRIAR:/dados/a.txt` | Cria arquivo |
| `ABRIR:/dados/a.txt:RW` | Abre arquivo para leitura/escrita; retorna descritor no log |
| `ESCREVER:Ola` | Acrescenta texto ao último arquivo aberto |
| `LER:10` | Lê até 10 bytes a partir da posição atual do último descritor |
| `FECHAR` | Fecha o último arquivo aberto |
| `LISTAR:/dados` | Lista conteúdo do diretório |
| `REMOVER:/dados/a.txt` | Remove arquivo ou diretório vazio |

Os caminhos de arquivo são absolutos, começam por `/`, não podem ter espaços reservados por `,` ou `;` nas operações, e os nomes do arquivo não passam pelo sistema real. Para reler um arquivo desde o início, feche e abra novamente. Erros de arquivos aparecem como `ARQUIVO_ERRO` no log; cargas estruturalmente inválidas são recusadas antes da simulação.

**Cenários incluídos:** `cpu.txt` (limitado pela CPU), `io.txt` (limitado por E/S), `mista.txt` (integra tudo), `memoria.txt` (comparação de paginação) e `verificacao.txt` (duas threads, validação manual).

## Regras e métricas

- Estados de thread e processo: `NOVO`, `PRONTO`, `EXECUTANDO`, `BLOQUEADO`, `FINALIZADO`.
- FCFS: atende a fila de prontos em ordem de entrada, sem preempção por tempo.
- Round Robin: segue a mesma fila, com preempção ao terminar o quantum.
- Prioridades: **não preemptivo**; menor número tem preferência; empates seguem a ordem de entrada na fila.
- A seleção retira uma thread da fila antes da troca de contexto. Novas chegadas durante a troca não alteram a thread já selecionada.
- Cada despacho (inclusive o primeiro) conta como uma troca de contexto e aplica o custo definido, sem executar instruções de usuário nesse período.
- Paginação: páginas e molduras de tamanho fixo, tabela por processo e substituição global FIFO; falta de página bloqueia a thread até o carregamento. A RAM guarda a identificação das páginas, não o conteúdo real de seus bytes.
- E/S: dispositivos `DISCO` (bloco) e `TECLADO` (caractere), com filas FCFS separadas, interrupções ao concluir, e operação não bloqueante que registra o resultado quando termina.
- Arquivos: árvore de diretórios, nós com tamanho e tempos lógicos, permissões básicas de leitura/escrita, descritores por processo, tabela global de abertos e armazenamento nos blocos simulados do disco por **encadeamento lógico de blocos** (lista de blocos no nó do arquivo).
- Retorno = finalização - chegada; espera = soma das permanências como pronto até despacho; resposta = primeira execução de CPU - chegada. O tempo de CPU útil exclui a sobrecarga; utilização de dispositivo usa a soma dos tempos efetivos de serviço. Throughput = processos finalizados / tempo total.

Toda simulação imprime configuração, transições e métricas no terminal. Com `--log caminho.txt`, também grava um arquivo texto.

## Testes

Sem bibliotecas externas:

```bash
javac --release 17 -encoding UTF-8 -d out src/hardware/*.java src/so/*.java testes/*.java
java -cp out so.TestesMarcOS
```

Resultado esperado: `OK: 39 verificacoes passaram.`

Os testes cobrem políticas de escalonamento, custo de troca, quantum, reprodução exata do log, tradução de páginas, faltas e FIFO, estados bloqueado/pronto por E/S, interrupções, arquivos, descritores e validação da carga.

## Limitações intencionais

O objetivo é didático, não um SO real. Há apenas **uma CPU**, o modelo de memória só registra páginas e molduras, a pilha lógica e os registradores de hardware não são detalhados, o disco existe apenas durante a execução e não há drivers, segurança real, multiprocessamento nem persistência entre execuções. Acesso a arquivo e operações de metadados são instantâneos no clock; a E/S de disco indicada na carga é temporizada separadamente.

O trabalho formal da disciplina solicita também um **relatório técnico final em PDF** e apresentação dos experimentos. O documento `EXPERIMENTOS.md` já registra três comparações reproduzíveis, mas **não substitui esse PDF**.
