# Experimentos com o MarcOS

Resultados produzidos com os cenários anexos, opções padrão quando não especificadas e Java 17. Todas as medidas usam o relógio lógico da simulação.

## 1. Comparação de políticas sobre a mesma carga

A carga `cargas/cpu.txt` foi executada com `--troca 1 --quantum 2`, alterando apenas a política.

| Política | Tempo total | CPU útil | Trocas de contexto | Retorno P1 | Retorno P2 | Retorno P3 |
|---|---:|---:|---:|---:|---:|---:|
| FCFS | 27 | 22 | 5 | 23 | 27 | 16 |
| Round Robin | 36 | 22 | 14 | 36 | 30 | 22 |
| Prioridades | 27 | 22 | 5 | 21 | 16 | 25 |

**Interpretação:** o RR com quantum 2 provocou mais trocas, aumentando o tempo total quando cada troca custa 1 unidade. Prioridades antecipou a execução de P2 (prioridade 1), mas P3 (prioridade 3) aguardou mais. A quantidade de CPU útil foi a mesma porque a carga não mudou.

Para repetir:

```bash
java -cp out so.MarcOS --carga cargas/cpu.txt --politica FCFS --quantum 2 --troca 1
java -cp out so.MarcOS --carga cargas/cpu.txt --politica RR --quantum 2 --troca 1
java -cp out so.MarcOS --carga cargas/cpu.txt --politica PRIORIDADE --quantum 2 --troca 1
```

## 2. Efeito do quantum

Cenário `cargas/cpu.txt`, política RR e custo de troca 1.

| Quantum | Tempo total | CPU útil | Trocas | Sobrecarga | Utilização CPU útil |
|---|---:|---:|---:|---:|---:|
| 1 | 46 | 22 | 24 | 24 | 47,8% |
| 4 | 30 | 22 | 8 | 8 | 73,3% |

**Interpretação:** quantum curto aumenta a alternância entre threads, mas também o custo acumulado da troca de contexto. Um quantum maior diminuiu a sobrecarga nesta carga.

```bash
java -cp out so.MarcOS --carga cargas/cpu.txt --politica RR --quantum 1 --troca 1
java -cp out so.MarcOS --carga cargas/cpu.txt --politica RR --quantum 4 --troca 1
```

## 3. Efeito da quantidade de molduras na RAM

Carga `cargas/memoria.txt`, política FCFS, troca 0 e tamanho de página 16. A sequência acessa páginas 0, 1, 2, 0 e 1.

| Molduras | Referências | Acertos | Faltas | Tempo total |
|---|---:|---:|---:|---:|
| 2 | 5 | 0 | 5 | 20 |
| 3 | 5 | 2 | 3 | 14 |

**Interpretação:** com somente 2 molduras, a política FIFO expulsa uma página necessária novamente. Com 3 molduras, as três páginas permanecem residentes e os dois acessos repetidos tornam-se acertos, reduzindo as esperas pelas faltas de página.

```bash
java -cp out so.MarcOS --carga cargas/memoria.txt --politica FCFS --troca 0 --molduras 2
java -cp out so.MarcOS --carga cargas/memoria.txt --politica FCFS --troca 0 --molduras 3
```

## Observações

As comparações mantêm os demais parâmetros constantes dentro de cada experimento. Os números podem ser conferidos nas linhas `METRICA`, `METRICA_PROCESSO` e `METRICA_THREAD` dos logs. Este arquivo é um apoio para a análise e não substitui o relatório técnico final em PDF exigido pelo professor.
