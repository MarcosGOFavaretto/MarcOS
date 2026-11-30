# MarcOS

Simulador didático de sistemas operacionais feito em **Java 17**, com interface por terminal. Os processos e threads são objetos Java: o MarcOS não executa processos reais do computador, não usa `java.lang.Thread` para simular escalonamento e não depende da velocidade da máquina.

A simulação usa um **relógio lógico**. Uma unidade de `CPU` gasta um tick; E/S, atendimento de falta de página e trocas de contexto gastam o tempo configurado. O programa registra os eventos, calcula métricas e termina sozinho.

## Requisitos

- JDK 17 ou superior (`javac` e `java` no PATH).
- Nenhuma biblioteca externa.

## Compilação

Abra um terminal **na pasta do projeto** (as cargas são lidas de `cargas/`, com caminho relativo).

```bash
javac --release 17 -encoding UTF-8 -d out src/hardware/*.java src/so/*.java
```

No Linux/macOS também dá para usar `./run.sh [opções]`, que compila e executa de uma vez.

## Execução

Há dois modos.

**1. Simulação direta (modo usado na avaliação).** Basta passar pelo menos uma opção. O programa lê a carga, simula, mostra as métricas e termina sozinho, sem perguntar nada:

```bash
java -cp out so.MarcOS --carga cargas/mista.txt
java -cp out so.MarcOS --carga cargas/cpu.txt --politica FCFS --log fcfs.log
java -cp out so.MarcOS --carga cargas/cpu.txt --politica RR --quantum 4 --troca 1
java -cp out so.MarcOS --carga cargas/cpu.txt --politica PRIORIDADE
java -cp out so.MarcOS --carga cargas/io.txt --saida detalhada
java -cp out so.MarcOS --ajuda
```

**2. Laboratório interativo (demonstração em aula).** Sem nenhuma opção (ou com `--menu`), abre um menu com cinco demonstrações prontas: escalonamento, memória, E/S, arquivos e simulação completa. Cada uma pode ser vista inteira ou passo a passo, instante por instante. Para sair, digite `0`.

```bash
java -cp out so.MarcOS
```

> No Windows, se os acentos aparecerem errados no terminal, rode `chcp 65001` antes.

### Opções

| Opção | Significado | Padrão |
|---|---|---|
| `--carga ARQUIVO` | Arquivo da carga de trabalho | `cargas/mista.txt` |
| `--politica` | `FCFS`, `RR` ou `PRIORIDADE` | `RR` |
| `--quantum N` | Quantum do Round Robin | 2 |
| `--troca N` | Custo da troca de contexto (pode ser 0) | 1 |
| `--pagina N` | Tamanho da página em bytes | 16 |
| `--molduras N` | Quantidade de molduras na RAM | 3 |
| `--falta N` | Tempo para atender uma falta de página | 3 |
| `--tempo-disco N` | Tempo de serviço do disco | 4 |
| `--tempo-teclado N` | Tempo de serviço do teclado | 2 |
| `--semente N` | Semente registrada no log | 42 |
| `--saida resumida\|detalhada` | `detalhada` mostra também filas, estados de processo e fim de troca | `resumida` |
| `--log ARQUIVO` | Grava o log completo em arquivo texto | — |
| `--ajuda` | Mostra a ajuda | — |

Parâmetros inválidos (política desconhecida, quantum zero, valor que não é número, opção sem valor, arquivo de carga inexistente, pasta do log inexistente) geram uma mensagem de erro e encerram o programa antes da simulação. A semente é registrada no log; nenhum algoritmo atual usa aleatoriedade, então a mesma carga com a mesma configuração sempre gera o mesmo log.

## Organização do código

```text
MarcOS/
├── src/
│   ├── hardware/
│   │   ├── CPU.java                Contagem de tempo útil e de troca
│   │   ├── RAM.java                Molduras de memória física
│   │   ├── Disco.java              Blocos físicos de bytes
│   │   └── Dispositivo.java        Tempo de serviço da E/S
│   └── so/
│       ├── MarcOS.java             Relógio, fila de eventos, log e métricas (main)
│       ├── Configuracao.java       Leitura e validação das opções
│       ├── CargaTrabalho.java      Leitura e validação da carga
│       ├── Processo.java / PCB.java
│       ├── ThreadSimulada.java / TCB.java
│       ├── Estado.java             NOVO, PRONTO, EXECUTANDO, BLOQUEADO, FINALIZADO
│       ├── Operacao.java           Instrução simulada (tipo + valor)
│       ├── Escalonador.java        Fila de prontos
│       ├── Politicas.java          Interface PoliticaEscalonamento + FCFS, RoundRobin, Prioridades
│       ├── GerenciadorMemoria.java Paginação e substituição FIFO
│       ├── GerenciadorES.java      Filas FCFS por dispositivo
│       ├── SistemaArquivos.java    Diretórios, nós, descritores e tabela global
│       ├── Terminal.java           Formatação da saída no terminal
│       └── Laboratorio.java        Menu interativo de demonstrações
├── cargas/                         Cenários de teste (arquivos .txt editáveis)
├── testes/TestesMarcOS.java        Testes automatizados
├── docs/                           Relatório técnico final (PDF)
├── DIAGRAMA.md                     Diagrama de classes
├── EXPERIMENTOS.md                 Comparações e resultados
├── MarcOS_Ebook_Sistemas_Operacionais.pdf   Material de estudo do grupo
└── run.sh                          Compila e executa (Linux/macOS)
```

## Formato das cargas

Cada linha não vazia, fora os comentários iniciados com `#`, define **uma thread**:

```text
processo;chegada;prioridade;thread;operacao,operacao,...
P1;0;2;T1;CPU:3,MEM:0,CPU:2,IO:DISCO,CPU:1
P1;0;2;T2;CPU:1,IO:TECLADO,CPU:2
```

As duas threads de P1 são do mesmo processo e compartilham a tabela de páginas e os arquivos abertos. Menor número de prioridade significa **maior prioridade**. Threads do mesmo processo devem repetir o mesmo instante de chegada e a mesma prioridade. Threads com o mesmo identificador dentro de um processo são inválidas.

| Instrução | Significado |
|---|---|
| `CPU:3` | Usa 3 unidades de CPU |
| `MEM:32` | Acessa o endereço virtual 32; pode gerar falta de página |
| `IO:DISCO` | E/S bloqueante no dispositivo de bloco |
| `IO:TECLADO` | E/S bloqueante no dispositivo de caractere |
| `IO_ASYNC:TECLADO` | E/S não bloqueante; a thread continua e o resultado é entregue no evento `ES_ASSINCRONA_OK` |
| `MKDIR:/dados` | Cria diretório |
| `CRIAR:/dados/a.txt` | Cria arquivo |
| `ABRIR:/dados/a.txt:RW` | Abre arquivo (`R`, `W` ou `RW`); o descritor aparece no log |
| `ESCREVER:Ola` | Acrescenta texto ao último arquivo aberto |
| `LER:10` | Lê até 10 bytes a partir da posição atual do último descritor |
| `FECHAR` | Fecha o último arquivo aberto |
| `LISTAR:/dados` | Lista o conteúdo do diretório |
| `REMOVER:/dados/a.txt` | Remove arquivo ou diretório vazio |

Os caminhos são absolutos e começam por `/`. Como `,` e `;` separam campos, eles não podem aparecer em nomes ou textos. Para reler um arquivo desde o início, feche e abra novamente. Erros de arquivos aparecem como `ARQUIVO_ERRO` no log e a simulação continua; cargas estruturalmente inválidas são recusadas antes da simulação, com o número da linha do erro.

### Cenários incluídos

| Arquivo | Para que serve |
|---|---|
| `cpu.txt` | Carga limitada pela CPU |
| `io.txt` | Carga limitada por E/S (bloqueante e assíncrona) |
| `mista.txt` | Carga mista: threads, memória, arquivos e E/S juntos |
| `memoria.txt` | Comparação de paginação (páginas 0, 1, 2, 0, 1) |
| `escalonamento.txt` | Três processos só de CPU, mesma chegada e prioridades diferentes |
| `arquivos.txt` | Ciclo de vida de um arquivo |
| `verificacao.txt` | Carga pequena para conferir à mão |

## Regras e métricas

- Estados de thread e processo: `NOVO`, `PRONTO`, `EXECUTANDO`, `BLOQUEADO`, `FINALIZADO`. Toda mudança é registrada no log com o motivo.
- **FCFS:** atende a fila de prontos em ordem de entrada, sem preempção por tempo.
- **Round Robin:** mesma fila, com preempção ao terminar o quantum.
- **Prioridades:** **não preemptivo**; menor número tem preferência.
- **Desempate:** entre threads equivalentes, vence a que entrou primeiro na fila de prontos; eventos do mesmo instante são processados na ordem em que foram criados.
- A thread escolhida sai da fila no início da troca de contexto. Novas chegadas durante a troca não mudam a escolha.
- Cada despacho (inclusive o primeiro) conta como uma troca de contexto e aplica o custo definido, sem executar instruções da carga nesse período.
- **Paginação:** páginas e molduras de tamanho fixo, tabela de páginas por processo e substituição **FIFO global**; a falta de página bloqueia a thread até o carregamento. A RAM guarda qual página está em cada moldura, não o conteúdo dos bytes.
- **E/S:** dispositivos `DISCO` (bloco) e `TECLADO` (caractere), cada um com fila FCFS própria; a conclusão gera uma interrupção simulada. Na operação não bloqueante a thread continua executando e o resultado é entregue a ela quando a E/S termina. Se a thread chegar ao fim das operações com resultados ainda pendentes, ela fica bloqueada (sem usar CPU) até receber o último e só então é finalizada.
- **Arquivos:** árvore de diretórios a partir de `/`; cada nó guarda nome, tipo, tamanho, permissões de leitura/escrita, instantes de criação e modificação e a **lista dos blocos** que ocupa no disco simulado (128 blocos de 64 bytes). Os blocos não precisam ser vizinhos. Cada processo tem seus descritores (a partir de 3) e existe uma tabela global de arquivos abertos. Limitação: cada escrita regrava todos os blocos do arquivo.

Métricas (todas no relógio lógico):

- Retorno = finalização − chegada.
- Espera = soma dos intervalos em que a thread ficou na fila de prontos (termina quando ela é escolhida; o tempo da troca de contexto fica de fora e aparece como sobrecarga).
- Resposta = primeira execução de CPU − chegada.
- Utilização da CPU = tempo útil / tempo total; a sobrecarga das trocas aparece separada.
- Utilização de cada dispositivo = tempo atendendo / tempo total.
- Throughput = processos finalizados / tempo total.
- Faltas de página: quantidade de carregamentos e taxa sobre as referências. Se duas threads do mesmo processo pedem a mesma página enquanto ela ainda está sendo carregada, a segunda espera o mesmo carregamento (`MEM_AGUARDA` no log) e conta uma falta só.

Toda simulação imprime a configuração, os eventos e as métricas no terminal. Com `--log caminho.txt`, também grava o log completo em arquivo texto; a primeira linha do log é a configuração usada.

## Testes

Sem bibliotecas externas:

```bash
javac --release 17 -encoding UTF-8 -d out src/hardware/*.java src/so/*.java testes/*.java
java -cp out so.TestesMarcOS
```

Resultado esperado: `OK: 47 verificacoes passaram.`

Os testes cobrem políticas de escalonamento, custo de troca, quantum, reprodução exata do log, cálculo das métricas (espera, resposta e retorno), tradução de páginas, faltas, carregamento compartilhado e FIFO, estados bloqueado/pronto por E/S, interrupções, E/S assíncrona, arquivos, descritores e validação da carga e dos parâmetros.

### Conferência manual

A carga `verificacao.txt` tem P1 (3 unidades de CPU) e P2 (2 unidades), os dois chegando em t=0.

| Comando | Ordem dos despachos | Trocas | Tempo total |
|---|---|---:|---:|
| `--carga cargas/verificacao.txt --politica FCFS --troca 0` | P1, P2 | 2 | 5 |
| `--carga cargas/verificacao.txt --politica RR --quantum 1 --troca 0` | P1, P2, P1, P2, P1 | 5 | 5 |
| `--carga cargas/verificacao.txt --politica RR --quantum 1 --troca 2` | P1, P2, P1, P2, P1 | 5 | 15 (10 de sobrecarga) |

## Experimentos

O arquivo `EXPERIMENTOS.md` traz três comparações reproduzíveis (políticas, quantum e molduras), com os comandos usados. O relatório técnico final em PDF fica em `docs/`.

## Limitações intencionais

O objetivo é didático, não um SO real. Conforme combinado com o professor, o simulador cobre os mecanismos básicos pedidos. Há apenas **uma CPU**; a memória só registra páginas e molduras; registradores e pilha lógica não são detalhados; o disco existe apenas durante a execução; não há drivers, segurança real, multiprocessamento nem persistência entre execuções. Acesso a arquivo e operações de metadados são instantâneos no relógio; a E/S de disco indicada na carga é temporizada separadamente. As permissões dos arquivos existem no nó, mas não há instrução na carga para alterá-las.
