# Computação Escalável — Processamento Paralelo e Distribuído de Dados

Repositório destinado ao trabalho prático da disciplina de **Computação Escalável** (6° semestre do curso de Ciência de Dados e Inteligência Artificial — Universidade Estadual de Londrina - UEL).

---

## Visão Geral do Projeto

O objetivo principal deste projeto é implementar dois algoritmos de mineração/processamento de dados em ambiente paralelo ou distribuído e realizar uma análise de **escalabilidade** e **eficiência** computacional conforme o volume de dados aumenta.

### Tarefa e Algoritmos Escolhidos
* **Tarefa:** Classificação Supervisionada Binária
* **Algoritmos:**
  * **Naive Bayes Gaussiano** — treinamento em passagem única (*Summation Form* com `reduceByKey`) e predição sem *shuffle* (`broadcast` + `mapPartitions`).
  * **Regressão Logística** — treinamento iterativo (*Batch Gradient Descent*, 100 iterações com `broadcast` + `mapPartitions` + `reduce`) e predição sem *shuffle* (`broadcast` + `mapPartitions`).

Ambos os algoritmos compartilham o mesmo contrato de interface (`Classificador[M]`), o mesmo módulo de leitura/escrita (`IOUtils`) e são submetidos a testes de escalabilidade variando o volume de dados de **10.000 a 150.000 registros** (incrementos de 10.000, divisão 80/20 treino/teste).

---

## Integrantes e Divisão de Responsabilidades

Conforme os requisitos da disciplina, o desenvolvimento foi dividido em duplas responsáveis por cada algoritmo:

| Integrante | GitHub | Responsabilidade |
| :--- | :--- | :--- |
| **Guilherme Costanzi** | [@guihcostanzi](https://github.com/guihcostanzi) | Dupla 1 — Naive Bayes |
| **Rafael Figueiredo Cobo** | [@rfcob](https://github.com/rfcob) | Dupla 1 — Naive Bayes |
| **Mateus Panunci Gonçalves** | [@MateusPanunci](https://github.com/MateusPanunci) | Dupla 2 — Regressão Logística |
| **Alexandre da Silva Marchioli** | [@asmarchioli](https://github.com/asmarchioli) | Dupla 2 — Regressão Logística |

---

## Estrutura do Repositório

```text
.
├── Dados/                                  # Datasets sintéticos (150k pontos, 4 features) e geradores Python
│   ├── README.md                           # Detalhes das distribuições e geração das bases
│   ├── dataset_normal.csv                  # Distribuição Normal (Gaussiana)
│   ├── dataset_exponencial.csv             # Distribuição Exponencial (assimétrica)
│   ├── gerar_dataset_normal.py
│   └── gerar_dataset_exponencial.py
│
├── io-e-contrato/                          # Código compartilhado compilado junto com ambos os subprojetos sbt
│   ├── README.md                           # Documentação da interface comum e utilitários de I/O
│   ├── Contrato.scala                      # Estruturas Ponto, ModeloNB, ModeloRL e trait Classificador[M]
│   ├── IOUtils.scala                       # Leitura dos CSVs, split 80/20 e gravação das predições
│   └── DECLARACAO_USO_IA.md                # Declaração formal de uso de IA (Seção 5.1 da disciplina)
│
├── naive-bayes/                            # Subprojeto sbt — Dupla 1 (Naive Bayes Gaussiano)
│   ├── README.md                           # Documentação, paralelização e comandos de execução do NB
│   ├── build.sbt                           # Configuração Scala 2.12.18, Spark 3.5.0 e flags JVM (2 GB)
│   ├── rodar_teste.sh                      # Script auxiliar de testes com log em saida/historico_testes.txt
│   ├── src/main/scala/                     # NaiveBayesFit, NaiveBayesPredict, NaiveBayes, testes e RunnerBenchmark
│   └── saida/                              # CSVs de tempo, histórico de testes e gráficos individuais do NB
│
├── regressao-logistica/                    # Subprojeto sbt — Dupla 2 (Regressão Logística)
│   ├── README.md                           # Documentação, paralelização e comandos de execução da RL
│   ├── build.sbt                           # Configuração Scala 2.12.18, Spark 3.5.0 e flags JVM (2 GB)
│   ├── src/main/scala/                     # FuncoesRL, Fit, Predict, Sequencial, testes e RunnerBenchmark
│   └── saida/                              # CSVs de tempo, histórico de testes e gráficos individuais da RL
│
├── scripts/                                # Scripts compartilhados do projeto
│   └── gerar_graficos.py                   # Geração automatizada dos gráficos (individuais e comparativos NB x RL)
│
├── relatorio/                              # Relatório técnico final em LaTeX e PDF
│   ├── relatorio_final_rascunho.tex
│   └── relatorio_final_rascunho.pdf
│
├── apresentacao/                           # Slides da apresentação final em HTML
│   └── index.html
│
└── docs/                                   # Instruções do trabalho, revisão da literatura e materiais de aula
```

### Documentação por Módulo
* **Naive Bayes:** [`naive-bayes/README.md`](naive-bayes/README.md) — formulação, estratégia de paralelização, comandos `sbt` e declaração de uso de IA.
* **Regressão Logística:** [`regressao-logistica/README.md`](regressao-logistica/README.md) — formulação, Descida do Gradiente paralela, comandos `sbt` e declaração de uso de IA.
* **Contrato e I/O:** [`io-e-contrato/README.md`](io-e-contrato/README.md) e [`io-e-contrato/DECLARACAO_USO_IA.md`](io-e-contrato/DECLARACAO_USO_IA.md).
* **Datasets:** [`Dados/README.md`](Dados/README.md).

---

## Tecnologias e Ambiente

* **Linguagem / Framework:** Scala 2.12.18 com Apache Spark 3.5.0 (RDDs e Pair-RDDs), build com `sbt` (JDK 17 ou 21)
* **Ambiente de Execução:** Local, com `local[k]` (`k` núcleos da mesma máquina física) e memória da JVM fixa em **2 GB** (`-Xms2g -Xmx2g`)
* **Gráficos:** Python 3 (`matplotlib`, com fallback automático para `pycairo`) a partir dos CSVs de tempo gerados pelos benchmarks

---

## Como Executar Benchmarks e Gerar Gráficos

Para instruções detalhadas de compilação e testes individuais (`TestePredict`, `TesteFit`), consulte o `README.md` de cada algoritmo ([Naive Bayes](naive-bayes/README.md) e [Regressão Logística](regressao-logistica/README.md)).

### 1. Executar os benchmarks dos dois algoritmos em sequência (mesma máquina)

Para garantir uma comparação justa sem disputa de CPU/memória, os benchmarks devem ser executados **um após o outro** na mesma máquina física (ex.: `local[4]`, mediana de `5` repetições após aquecimento JIT):

```bash
(cd naive-bayes && sbt "runMain RunnerBenchmark 4 5") && \
(cd regressao-logistica && sbt "runMain RunnerBenchmark 4 5")
```

Os tempos são salvos em `naive-bayes/saida/tempos_naive_bayes_*.csv` e `regressao-logistica/saida/tempos_regressao_logistica_*.csv`.

### 2. Gerar os gráficos comparativos e individuais

A partir da **raiz do repositório**, o script [`scripts/gerar_graficos.py`](scripts/gerar_graficos.py) lê automaticamente os CSVs de ambos os algoritmos e gera todos os gráficos (comparativos NB × RL, decomposições `fit vs. predict` e comparações entre distribuições):

```bash
# Gera os gráficos comparativos (Naive Bayes + Regressão Logística) em saida/graficos/
python3 scripts/gerar_graficos.py

# Opcional: gerar apenas os gráficos individuais de um algoritmo específico
python3 scripts/gerar_graficos.py --entrada naive-bayes/saida --saida naive-bayes/saida/graficos
python3 scripts/gerar_graficos.py --entrada regressao-logistica/saida --saida regressao-logistica/saida/graficos
```

---

## Cronograma e Entregas

* **25/10:** Submissão do repositório inicial e registro dos temas.
* **04/12:** Entrega do relatório técnico final (Google Classroom) e apresentação final do projeto em aula (cerca de 20 minutos por grupo).
