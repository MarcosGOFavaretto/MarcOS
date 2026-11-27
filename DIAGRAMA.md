# MarcOS - diagrama de classes simplificado

Diagrama textual em Mermaid; o GitHub pode renderizá-lo automaticamente.

```mermaid
classDiagram
    class MarcOS {
        -relogio: int
        -eventos: PriorityQueue
        +executar() Resultado
    }
    class CPU {
        -tempoUtil: int
        -tempoTroca: int
    }
    class RAM {
        -donos: String[]
        -paginas: int[]
    }
    class Disco {
        -blocos: byte[][]
        +lerBloco()
        +gravarBloco()
    }
    class Dispositivo {
        -nome: String
        -tempoServico: int
    }
    class Processo {
        +pcb: PCB
        +threads: List
    }
    class ThreadSimulada {
        +tcb: TCB
        +operacoes: List
    }
    class PCB {
        +estado: Estado
        +tabelaPaginas: Map
        +arquivosAbertos: Map
    }
    class TCB {
        +estado: Estado
        +contadorPrograma: int
        +restanteCPU: int
    }
    class Escalonador {
        -prontos: List
        +proximo() ThreadSimulada
    }
    class PoliticaEscalonamento {
        <<interface>>
        +escolher()
    }
    class GerenciadorMemoria {
        +acessar()
        +carregar()
    }
    class GerenciadorES {
        +solicitar()
    }
    class SistemaArquivos {
        +abrir()
        +ler()
        +escrever()
        +fechar()
    }
    MarcOS --> CPU
    MarcOS --> Escalonador
    MarcOS --> GerenciadorMemoria
    MarcOS --> GerenciadorES
    MarcOS --> SistemaArquivos
    MarcOS --> Processo
    Processo *-- PCB
    Processo *-- ThreadSimulada
    ThreadSimulada *-- TCB
    Escalonador --> PoliticaEscalonamento
    GerenciadorMemoria --> RAM
    GerenciadorES --> Dispositivo
    SistemaArquivos --> Disco
```

O clock e a fila de eventos pertencem ao `MarcOS`. As políticas ficam isoladas no escalonador; `RAM` e `Disco` não tomam decisões de gerenciamento, apenas representam os recursos físicos.
