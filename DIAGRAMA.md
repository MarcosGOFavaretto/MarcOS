# MarcOS - diagrama de classes

Diagrama em Mermaid, coerente com o código da pasta `src/`. O GitHub desenha o diagrama automaticamente ao abrir este arquivo.

```mermaid
classDiagram
direction TB

class MarcOS {
  -relogio: int
  -eventos: PriorityQueue~Evento~
  -faltasPendentes: Map
  -selecionada: ThreadSimulada
  -executando: ThreadSimulada
  -trocas: int
  +executar() Resultado
  ~agendar(quando, acao)
  ~registrar(tipo, descricao)
  ~mudarEstado(thread, novo, motivo)
  ~tornarPronta(thread, motivo)
  ~concluirAssincrona(thread)
  +main(args)$
}
class Evento {
  <<record>>
  instante: int
  ordem: long
  acao: Runnable
}
class Resultado {
  <<record>>
  tempoTotal: int
  tempoCPU: int
  sobrecarga: int
  trocas: int
  faltasPagina: int
  log: String
}
class Configuracao {
  carga: Path
  politica: String
  quantum: int
  troca: int
  pagina: int
  molduras: int
  falta: int
  tempoDisco: int
  tempoTeclado: int
  semente: long
  +ler(args)$ Configuracao
  +descricao() String
}
class CargaTrabalho {
  +ler(arquivo)$ Map
}
class Laboratorio {
  ~iniciar()
}
class Terminal {
  ~evento(tempo, tipo, descricao)
  ~encerrar()
}

class Processo {
  pcb: PCB
  threads: List~ThreadSimulada~
  +adicionarThread(id, operacoes)
  +terminou() boolean
}
class PCB {
  id: String
  chegada: int
  prioridade: int
  estado: Estado
  tabelaPaginas: Map
  arquivosAbertos: Map
  proximoDescritor: int
  fim: int
}
class ThreadSimulada {
  processo: Processo
  tcb: TCB
  operacoes: List~Operacao~
  +operacaoAtual() Operacao
  +avancar()
}
class TCB {
  id: String
  estado: Estado
  contadorPrograma: int
  restanteCPU: int
  quantumConsumido: int
  tempoEspera: int
  primeiroUsoCPU: int
  fim: int
  assincronasPendentes: int
  aguardandoAssincronas: boolean
}
class Operacao {
  <<record>>
  tipo: String
  valor: String
}
class Estado {
  <<enumeration>>
  NOVO
  PRONTO
  EXECUTANDO
  BLOQUEADO
  FINALIZADO
}

class Escalonador {
  -prontos: List~ThreadSimulada~
  +adicionar(thread)
  +proximo() ThreadSimulada
  +usaQuantum() boolean
}
class PoliticaEscalonamento {
  <<interface>>
  +escolher(prontos) ThreadSimulada
  +usaQuantum() boolean
  +nome() String
}
class Politicas {
  +criar(nome)$ PoliticaEscalonamento
}
class FCFS
class RoundRobin
class Prioridades

class GerenciadorMemoria {
  -tamanhoPagina: int
  -ordemFIFO: Deque~Integer~
  +paginaDoEndereco(endereco) int
  +acessar(processo, endereco) boolean
  +carregar(processo, pagina) String
  +liberar(processo)
}
class GerenciadorES {
  -dispositivos: Map
  +solicitar(thread, nome, bloqueante)
}
class SistemaArquivos {
  -raiz: No
  -tabelaGlobal: Map
  +criarDiretorio(caminho, tempo)
  +criarArquivo(caminho, tempo)
  +abrir(processo, caminho, modo) int
  +ler(processo, fd, quantidade) String
  +escrever(processo, fd, texto, tempo)
  +fechar(processo, fd)
  +remover(caminho, tempo)
  +listar(caminho) String
}
class No {
  nome: String
  diretorio: boolean
  tamanho: int
  podeLer: boolean
  podeEscrever: boolean
  criacao: int
  modificacao: int
  blocos: List~Integer~
  filhos: Map
}
class Descritor {
  arquivo: No
  modo: String
  posicao: int
}

class CPU {
  -tempoUtil: int
  -tempoTroca: int
  +executar()
  +trocarContexto()
}
class RAM {
  -donos: String[]
  -paginas: int[]
  +molduraLivre() int
  +carregar(moldura, processo, pagina)
  +liberar(moldura)
}
class Disco {
  -blocos: byte[][]
  -ocupados: boolean[]
  +reservarBloco() int
  +gravarBloco(indice, dados)
  +lerBloco(indice) byte[]
  +liberarBloco(indice)
}
class Dispositivo {
  -nome: String
  -tipo: String
  -tempoServico: int
  +concluirAtendimento()
}

MarcOS ..> Configuracao : usa
MarcOS ..> CargaTrabalho : le a carga
MarcOS --> Terminal
MarcOS *-- Evento
MarcOS ..> Resultado : devolve
MarcOS --> CPU
MarcOS --> Escalonador
MarcOS --> GerenciadorMemoria
MarcOS --> GerenciadorES
MarcOS --> SistemaArquivos
MarcOS o-- "1..*" Processo
Laboratorio ..> MarcOS : executa cenarios

Processo *-- "1" PCB
Processo *-- "1..*" ThreadSimulada
ThreadSimulada *-- "1" TCB
ThreadSimulada --> "*" Operacao
PCB --> Estado
TCB --> Estado
PCB --> "*" Descritor : arquivos abertos

Escalonador --> PoliticaEscalonamento
Politicas ..> PoliticaEscalonamento : cria
PoliticaEscalonamento <|.. FCFS
PoliticaEscalonamento <|.. RoundRobin
PoliticaEscalonamento <|.. Prioridades

GerenciadorMemoria --> RAM
GerenciadorES --> "2" Dispositivo
GerenciadorES ..> MarcOS : agenda interrupcoes e entrega resultados
SistemaArquivos --> Disco
SistemaArquivos *-- No
No --> "*" No : filhos
Descritor --> No
```

## Como ler o diagrama

- **Núcleo:** `MarcOS` guarda o relógio lógico e a fila de eventos (`Evento`, ordenada por instante e, no empate, pela ordem de criação). É ele que avança o tempo, cobra a troca de contexto e despacha as threads.
- **Mecanismo x política:** o `Escalonador` só mantém a fila de prontos; quem escolhe a próxima thread é a `PoliticaEscalonamento` (`FCFS`, `RoundRobin` ou `Prioridades`), escolhida por parâmetro de linha de comando.
- **Processos e threads:** cada `Processo` tem um `PCB` e uma ou mais `ThreadSimulada`; cada thread tem um `TCB`. A tabela de páginas e os arquivos abertos ficam no PCB e são compartilhados pelas threads do processo.
- **Gerenciadores:** `GerenciadorMemoria` (paginação e FIFO), `GerenciadorES` (uma fila FCFS por dispositivo) e `SistemaArquivos` (árvore de `No`, descritores por processo e tabela global).
- **Hardware:** `CPU`, `RAM`, `Disco` e `Dispositivo` apenas guardam estado e contadores; não tomam decisões de gerenciamento.
- **Interface:** `Configuracao` lê as opções, `CargaTrabalho` lê e valida a carga, `Terminal` formata a saída e `Laboratorio` é o menu interativo de demonstrações.

`No` e `Descritor` são classes internas de `SistemaArquivos`; `Evento` e `Resultado` são records internos de `MarcOS`; `PoliticaEscalonamento`, `FCFS`, `RoundRobin` e `Prioridades` estão no arquivo `Politicas.java`.
