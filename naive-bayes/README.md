# Naive Bayes Paralelo em Scala

Projeto da disciplina de Computação Escalável (Ciência de Dados e Inteligência Artificial - UEL, Prof.ª Larissa C. Shimomura).

O grupo (4 pessoas) implementa dois algoritmos de classificação sob a mesma interface e os mesmos dois datasets. Este repositório cobre a parte da dupla responsável pelo Naive Bayes em Scala (2.12.18) com Apache Spark (3.5.0): Guilherme Costanzi e Rafael Cobo. O prazo de conclusão do código, scripts e experimentos é 28/11 (relatório em 30/11 e apresentação em 04/12).

## Paralelização com base no conteúdo da disciplina

A implementação segue o modelo funcional em Scala (`val`, `case class`, `trait` e funções *higher-order*) sobre Spark (`SparkSession` com RDDs e Pair-RDDs), conforme visto em aula:

1. Decomposição de dados e interface: os dados são divididos por decomposição de dados entre as partições do RDD, controlando a granularidade (número de partições adequado aos cores) para manter balanceamento de carga sem overhead excessivo. Uma `trait` define o contrato único de execução e saída compatível com o outro algoritmo do grupo, e as instâncias/estatísticas usam `case class`.
2. Treinamento (fit) com Pair-RDDs: cada partição mapeia os registros para pares chave-valor `(classe, estatisticasLocais)` usando `map`. A agregação é feita com `reduceByKey` ou `aggregateByKey` para combinar resultados localmente antes do shuffle pela rede, evitando o custo de `groupByKey`.
3. Predição (predict) com Broadcast: como a tabela de probabilidades treinada é pequena, ela é enviada aos Executors via `broadcast` (conforme visto na Aula 12) para evitar shuffle. Cada partição aplica `map` usando log-probabilidades para evitar underflow numérico.
4. Lazy Evaluation e medição de tempo: como o Spark monta um DAG e só executa transformações quando há uma ação, os dados carregados são mantidos em memória com `cache()`/`persist()` antes de iniciar o cronômetro. A medição cobre apenas as transformações e a ação final do algoritmo, excluindo leitura inicial de arquivo e inicialização da `SparkSession`.

## Divisão da dupla

Guilherme Costanzi: responsável pelo treinamento paralelo (fit) com Pair-RDDs (`reduceByKey`/`aggregateByKey`), definição da `trait` de interface comum e controle da medição de tempo (isolando `SparkSession` e leitura inicial com `cache()`).

Rafael Cobo: responsável pela predição paralela (predict) com `broadcast` e log-probabilidades, alinhamento e preparação dos dois datasets (10k a 150k pontos) com a outra dupla, scripts de execução em lote e geração dos gráficos.

## Cronograma (19/11 a 28/11)

### Opção 1: divisão em paralelo

| Dia | Data | Etapa | Guilherme Costanzi | Rafael Cobo |
| :---: | :---: | :--- | :--- | :--- |
| 1 | 19/11 | Revisão da literatura | Estudar a formulação do Naive Bayes (log-probabilidades e suavização) e mapeamento para Pair-RDDs (`reduceByKey`/`aggregateByKey`). | Estudar uso de `broadcast` em Spark para modelos pequenos e particionamento de inferência sem shuffle. |
| 2 | 20/11 | Revisão da literatura e setup | Revisar DAG, Lazy Evaluation (`cache()`/`persist()`), granularidade de partições e montar projeto sbt com base no `AulaSparkDemo` (Scala 2.12.18 / Spark 3.5.0). | Alinhar os 2 datasets (10k a 150k pontos) e o formato de entrada/saída com a outra dupla e configurar o ambiente de execução (`local[k]`). |
| 3 | 21/11 | Baseline e interface | Criar a `trait` da interface comum, as `case class` dos dados e o treinamento sequencial em coleções Scala (`map`/`groupBy`). | Criar a predição sequencial em coleções Scala como referência e validar o formato padrão de saída. |
| 4 | 22/11 | Implementação paralela (parte 1) | Implementar o mapeamento de treino em Pair-RDDs e o cálculo local das estatísticas por partição. | Preparar os incrementos dos 2 datasets (10k a 150k pontos) e iniciar a função predict sobre RDD. |
| 5 | 23/11 | Implementação paralela (parte 2) | Implementar a redução com `reduceByKey`/`aggregateByKey` e tratar casos de borda (suavização/variância zero). | Concluir o predict com `broadcast` do modelo e criar os scripts para rodar os incrementos em lote. |
| 6 | 24/11 | Integração e validação | Integrar o fit na `trait` comum, aplicar `cache()` antes da medição e validar as estatísticas contra o baseline sequencial. | Integrar o predict, rodar nos dois datasets e confirmar que as predições batem com o baseline sequencial. |
| 7 | 25/11 | Testes de escalabilidade | Executar os testes finais para o Dataset 1 na máquina de referência (mesmos cores em `local[k]`, memória da JVM e sem processos em segundo plano). | Executar os testes finais para o Dataset 2 na mesma máquina de referência e salvar os tempos em CSV. |
| 8 | 26/11 | Gráficos e análise | Analisar o comportamento de tempo, balanceamento de carga e gargalos de shuffle nos dois datasets. | Gerar os gráficos (tamanho do dataset por tempo de execução) para os dois datasets. |
| 9 | 27/11 | Ajustes e conferência | Revisar o código, verificar se há gargalos ou erros de medição e ajustar se necessário. | Reexecutar medições pontuais caso haja divergência nos gráficos e validar a saída final com a outra dupla. |
| 10 | 28/11 | Revisão final | Testar compilação (`sbt`) e execução do zero e preencher os comandos de setup neste README. | Preencher a declaração de uso de IA e validar os scripts de reprodução. |

### Opção 2: divisão sequencial (por entrega de etapa)

Mesmo escopo da Opção 1, mas agrupado em dois blocos contínuos: Guilherme Costanzi executa da revisão da literatura e preparação base até o algoritmo paralelo validado (Dias 1 a 5), e Rafael Cobo continua a partir daí com a geração dos incrementos dos dados, scripts de automação, experimentos na máquina de referência, gráficos, ajustes e fechamento (Dias 6 a 10).

| Dia | Data | Responsável | Etapa e entrega |
| :---: | :---: | :--- | :--- |
| 1 | 19/11 | Guilherme Costanzi | Revisão da literatura (Chu et al., 2006; Meng et al., 2016): formulação do Naive Bayes, Pair-RDDs (`reduceByKey`/`aggregateByKey`), `broadcast`, DAG/Lazy Evaluation (`cache()`/`persist()`) e granularidade de partições. |
| 2 | 20/11 | Guilherme Costanzi | Setup do projeto `sbt` (base `AulaSparkDemo`, Scala 2.12.18 / Spark 3.5.0 / `local[k]`), validação/geração dos 2 datasets (`Dados/`) e alinhamento do formato de entrada/saída com a dupla da Regressão Logística. |
| 3 | 21/11 | Guilherme Costanzi | Criar a `trait` de interface comum, `case class` dos dados e implementar o baseline sequencial (`fit` e `predict` em coleções Scala) validando o formato padrão de saída. |
| 4 | 22/11 | Guilherme Costanzi | Implementar o treinamento paralelo (`fit` em Pair-RDDs com `reduceByKey`/`aggregateByKey` e tratamento de suavização/variância zero) e a predição paralela (`predict` com `broadcast` e log-probabilidades). |
| 5 | 23/11 | Guilherme Costanzi | Integrar `fit` e `predict` na `trait` comum, isolar a medição de tempo com `cache()` e validar o código paralelo contra o baseline sequencial nos dois datasets. |
| 6 | 24/11 | Rafael Cobo | Gerar/preparar os incrementos graduais dos 2 datasets (10k a 150k pontos, mínimo 5 pontos) a partir de `Dados/` e criar os scripts de execução em lote. |
| 7 | 25/11 | Rafael Cobo | Executar os testes oficiais de escalabilidade para o Dataset 1 e o Dataset 2 na mesma máquina física (mesmos cores em `local[k]`, memória da JVM fixa e processos isolados) e salvar os tempos em CSV. |
| 8 | 26/11 | Rafael Cobo | Gerar os gráficos (tamanho do dataset por tempo de execução) para os dois datasets e registrar a análise de balanceamento de carga e gargalos de shuffle. |
| 9 | 27/11 | Rafael Cobo | Conferir os resultados, reexecutar medições pontuais caso haja divergência nos gráficos e validar a saída final junto à outra dupla. |
| 10 | 28/11 | Rafael Cobo | Testar compilação (`sbt`) e execução do zero, validar os scripts de reprodução, atualizar comandos de setup e preencher a declaração de uso de IA neste README. |

### Opção 3: desenvolvimento 100% paralelo e desacoplado (por módulos)

Arquitetura em módulos separados a partir de um contrato congelado (`Contrato.scala`), permitindo que Guilherme e Rafael programem em paralelo sem conflitos de Git e sem bloqueios de dependência (o `predict` é testado desde o início com `ModeloNB` de referência).

#### Arquitetura de arquivos independentes

| Arquivo / Módulo | Responsável | Escopo e isolamento |
| :--- | :--- | :--- |
| `src/main/scala/Contrato.scala` | Conjunto (Congelado) | Define `case class Ponto(features: Array[Double], label: Int)`, `EstatisticasClasse`, `ModeloNB` e a `trait Classificador[M]` genérica. |
| `src/main/scala/NaiveBayesFit.scala` | Guilherme Costanzi | Treinamento sequencial (`groupBy`/`mapValues`) e paralelo (`fit` em Pair-RDDs com `map` e `reduceByKey`/`aggregateByKey`, média, variância e suavização). |
| `src/main/scala/NaiveBayesPredict.scala` | Rafael Cobo | Predição sequencial e paralela (`predict` com `sc.broadcast(modelo)` e log-verossimilhança Gaussiana sem shuffle) + cálculo de acurácia, testável de forma independente. |
| `src/main/scala/RunnerBenchmark.scala` | Guilherme Costanzi | `Main` em Scala que inicializa a `SparkSession`, aplica `cache()` + `count()` antes do cronômetro, integra `fit` e `predict` e registra o tempo isolado. |
| `src/main/scala/IOUtils.scala` + `scripts/` | Rafael Cobo | Leitura inicial dos CSVs em `Dados/`, fatiamento incremental (`10k` a `150k`), split treino/teste, escrita das predições em CSV, script de execução em lote e script Python para os gráficos. |

#### Cronograma por módulos

| Dia | Data | Etapa | Guilherme Costanzi (`NaiveBayesFit` & `RunnerBenchmark`) | Rafael Cobo (`NaiveBayesPredict`, `IOUtils` & `scripts/`) |
| :---: | :---: | :--- | :--- | :--- |
| 1 | 19/11 | Revisão e contrato | Estudar formulação em *Summation Form* (Chu et al., 2006) e Pair-RDDs; definir com Rafael as `case class` e a `trait Classificador[M]` em `Contrato.scala`. | Estudar inferência distribuída com `broadcast` (Aula 12) e log-probabilidades; definir com Guilherme o `Contrato.scala` e alinhar interface com a outra dupla. |
| 2 | 20/11 | Setup e I/O desacoplados | Configurar o projeto `sbt` (`build.sbt`, Scala 2.12.18, Spark 3.5.0 com base no `AulaSparkDemo`) e estruturar `NaiveBayesFit.scala`. | Implementar `IOUtils.scala` (leitura dos CSVs em `Dados/`, corte de fatias de `10k` a `150k` e split treino/teste) e validar os 2 datasets. |
| 3 | 21/11 | Baseline sequencial | Implementar `fitSequencial` em `NaiveBayesFit.scala` usando coleções Scala (`groupBy`/`mapValues`) como gabarito matemático. | Implementar `predictSequencial` em `NaiveBayesPredict.scala` usando um `ModeloNB` de referência e cálculo de acurácia. |
| 4 | 22/11 | Implementação Spark (parte 1) | Implementar em `NaiveBayesFit.scala` o mapeamento de `RDD[Ponto]` para Pair-RDD `(label, (contagem, somaX, somaX2))` por partição. | Implementar em `NaiveBayesPredict.scala` o envio de `ModeloNB` via `sc.broadcast` e a função de log-verossimilhança Gaussiana ponto a ponto. |
| 5 | 23/11 | Implementação Spark (parte 2) | Concluir `fitParalelo` com `reduceByKey`/`aggregateByKey`, cálculo de ($\mu$, $\sigma^2 + \epsilon$) no Driver e testar isoladamente. | Concluir `predictParalelo` (`rdd.map` consumindo `broadcast` sem shuffle), testar com o modelo de referência e criar o script de execução em lote (`10k..150k`). |
| 6 | 24/11 | União e validação cruzada | Criar `RunnerBenchmark.scala` unindo `NaiveBayesFit` + `NaiveBayesPredict`, isolando leitura e `SparkSession` com `cache()` + `count()` antes do cronômetro. | Executar validação cruzada nos 2 datasets confirmando que `fitParalelo + predictParalelo` batem exatamente com o baseline sequencial. |
| 7 | 25/11 | Testes de escalabilidade | Executar a bateria oficial para o Dataset 1 (`dataset_normal.csv`, `10k` a `150k`) na máquina de referência (`local[k]` e JVM fixos, processos isolados). | Executar a bateria oficial para o Dataset 2 (`dataset_exponencial.csv`, `10k` a `150k`) na mesma máquina de referência e consolidar os CSVs de tempo. |
| 8 | 26/11 | Gráficos e análise | Analisar comportamento de tempo, decomposição de dados, granularidade de partições, balanceamento de carga e custo de shuffle vs. broadcast. | Gerar os gráficos comparativos (*Tamanho do Dataset × Tempo de Execução*) para os dois datasets integrando Naive Bayes e Regressão Logística. |
| 9 | 27/11 | Ajustes e conferência | Revisar código-fonte, limpeza de memória (`unpersist`) e verificar se há gargalos ou ruídos de medição. | Reexecutar medições pontuais caso haja divergência nos gráficos e validar a saída final junto à outra dupla. |
| 10 | 28/11 | Revisão final | Testar compilação (`sbt`) e execução limpa do zero e preencher instruções completas de setup e execução neste README. | Preencher a declaração de uso de IA neste README, validar scripts de reprodução e organizar insumos para o relatório de 30/11. |

## Como compilar e executar

Stack base (conforme `../docs/Materiais Referência/AulaSparkDemo.zip`): Scala 2.12.18, Apache Spark 3.5.0 (`spark-sql`) e sbt.

Pré-requisitos: JDK 17 ou 21 e sbt 1.9+ no `PATH` (o sbt baixa Scala e Spark automaticamente na primeira compilação). Todos os comandos `sbt` abaixo são executados dentro de `naive-bayes/`:

- `build.sbt`: Scala 2.12.18, Spark 3.5.0 (`spark-sql`) e `slf4j-simple`. Inclui automaticamente os arquivos compartilhados de `../io-e-contrato/` (`Contrato.scala` e `IOUtils.scala`) na compilação junto com `src/main/scala/`.
- `sbt run` executa em JVM separada (`fork`), com memória fixa de **2 GB** (`-Xms2g -Xmx2g`), `-Djava.security.manager=allow` e as flags `--add-opens` necessárias ao Spark no Java 17/21.
- Os datasets compartilhados são lidos de `../Dados/dataset_normal.csv` e `../Dados/dataset_exponencial.csv`.

```bash
# Dentro de naive-bayes/
sbt compile                                 # compila todo o projeto (incluindo ../io-e-contrato/)
sbt "runMain VerificarAmbiente 4"           # teste rápido de ambiente em local[4] (10k pontos)
sbt "runMain TestePredict"                  # validação isolada do predict (sequencial vs. paralelo)
sbt "runMain TesteFit"                      # validação completa (fit + predict nos 2 datasets, 150k pontos)
./rodar_teste.sh                            # executa teste capturando erros/sucessos em saida/historico_testes.txt
sbt "runMain RunnerBenchmark 4 5"           # benchmark de escalabilidade: local[4], mediana de 5 repetições (10k a 150k)
```

### Geração dos gráficos de escalabilidade

A partir dos CSVs salvos em `naive-bayes/saida/tempos_*.csv` (`tempos_naive_bayes_normal.csv`, `tempos_naive_bayes_exponencial.csv` e, após a integração, os CSVs da Regressão Logística no mesmo formato):

```bash
python3 ../scripts/gerar_graficos.py --entrada saida --saida saida/graficos   # salva os PNGs em saida/graficos/
```

O script utiliza `matplotlib` quando disponível e recorre automaticamente ao `pycairo` nativo como fallback.

## Declaração de uso de IA

Conforme a Seção 5.1 das instruções da disciplina (`../docs/Instruções Trabalho/requisitos_completo.pdf`), **nenhuma** ferramenta de IA foi utilizada na implementação da lógica paralela ou sequencial do algoritmo Naive Bayes (`NaiveBayesFit.scala`, `NaiveBayesPredict.scala` e `NaiveBayes.scala`).

O apoio de IA restringiu-se exclusivamente aos arquivos auxiliares permitidos (leitura/escrita inicial, setup de ambiente, scripts de testes/benchmark e geração de gráficos), detalhados na tabela abaixo e em `../io-e-contrato/DECLARACAO_USO_IA.md`:

| Arquivo(s) | Finalidade do uso de IA |
| :--- | :--- |
| `naive-bayes/build.sbt` e `naive-bayes/project/build.properties` | Setup do ambiente `sbt`, versões Scala/Spark e flags da JVM para Java 17/21. |
| `io-e-contrato/Contrato.scala` | Estruturação inicial das `case class` e da interface genérica `Classificador[M]`. |
| `io-e-contrato/IOUtils.scala` | Funções auxiliares de leitura inicial dos CSVs, divisão treino/teste e escrita das predições em CSV. |
| `naive-bayes/src/main/scala/VerificarAmbiente.scala` | Script de verificação inicial da `SparkSession` e leitura dos CSVs. |
| `naive-bayes/src/main/scala/NaiveBayesTestPredict.scala`, `NaiveBayesTestFit.scala` e `naive-bayes/rodar_teste.sh` | Scripts de automação dos testes de validação e registro de histórico em `saida/historico_testes.txt`. |
| `naive-bayes/src/main/scala/RunnerBenchmark.scala` | Automação da bateria de testes de escalabilidade (`10k` a `150k`), aquecimento da JVM e gravação dos CSVs de tempos. |
| `scripts/gerar_graficos.py` | Script Python compartilhado para geração automatizada dos gráficos de escalabilidade a partir dos CSVs. |
