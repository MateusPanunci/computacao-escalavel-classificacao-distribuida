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

Guilherme Costanzi: responsável pelo treinamento sequencial e paralelo (`NaiveBayesFit.scala`, Pair-RDDs com `reduceByKey`), pelo `RunnerBenchmark.scala` e pelo controle da medição de tempo (isolando `SparkSession` e leitura inicial com `cache()`). Define o `Contrato.scala` junto com Rafael.

Rafael Cobo: responsável pela predição sequencial e paralela (`NaiveBayesPredict.scala`, com `broadcast` e log-probabilidades), pela leitura e fatiamento dos dois datasets (`IOUtils.scala`, 10k a 150k pontos), pelos scripts de execução em lote e pela geração dos gráficos. Define o `Contrato.scala` junto com Guilherme.

## Cronograma (19/11 a 28/11)

### Opção 1: desenvolvimento paralelo e desacoplado por módulos (recomendada)

Para que ninguém precise esperar o colega terminar uma função e não haja conflitos de merge, a dupla congela no início um arquivo pequeno de contrato (`Contrato.scala`) e cada um trabalha em arquivos próprios. Como a saída do `fit` e a entrada do `predict` são a mesma `case class ModeloNB`, o `predict` pode ser desenvolvido e testado desde o início com um `ModeloNB` mockado, usando os parâmetros teóricos dos datasets (ver `Dados/README.md`).

| Arquivo / módulo | Responsável | Escopo |
| :--- | :--- | :--- |
| `src/main/scala/Contrato.scala` | Dupla (congelado) | `case class Ponto(features: Array[Double], label: Int)`, `case class EstatisticasClasse(...)`, `case class ModeloNB(...)` e a `trait Classificador`. Definido no início e não alterado depois. |
| `src/main/scala/NaiveBayesFit.scala` | Guilherme Costanzi | Treinamento sequencial (`groupBy`/`mapValues`) e paralelo (`map` para Pair-RDD + `reduceByKey`), com cálculo de média, variância e suavização. |
| `src/main/scala/NaiveBayesPredict.scala` | Rafael Cobo | Predição sequencial e paralela (`sc.broadcast(modelo)` e log-verossimilhança Gaussiana, sem shuffle) e cálculo de acurácia. |
| `src/main/scala/RunnerBenchmark.scala` | Guilherme Costanzi | `main` que inicializa a `SparkSession`, aplica `cache()` + `count()` antes do cronômetro, chama `fit` e `predict` e registra o tempo isolado. |
| `src/main/scala/IOUtils.scala` + `scripts/` | Rafael Cobo | Leitura dos CSVs de `Dados/`, fatias incrementais (10k a 150k), split treino/teste, escrita dos resultados em CSV, script de execução em lote e script Python dos gráficos. |

| Dia | Data | Etapa | Guilherme Costanzi (`NaiveBayesFit` e `RunnerBenchmark`) | Rafael Cobo (`NaiveBayesPredict`, `IOUtils` e `scripts/`) |
| :---: | :---: | :--- | :--- | :--- |
| 1 | 19/11 | Revisão e contrato | Estudar a formulação em *summation form* (Chu et al., 2006) e Pair-RDDs; definir com Rafael as `case class` (`Ponto`, `ModeloNB`) e a `trait` em `Contrato.scala`. | Estudar inferência com `broadcast` (Aula 12) e log-probabilidades; definir com Guilherme o `Contrato.scala` e alinhar a interface com a outra dupla. |
| 2 | 20/11 | Setup e I/O | Configurar o projeto sbt (`build.sbt`, Scala 2.12.18, Spark 3.5.0, base `AulaSparkDemo`) e estruturar `NaiveBayesFit.scala`. | Implementar `IOUtils.scala` (leitura dos CSVs de `Dados/`, fatias de 10k a 150k e split treino/teste). |
| 3 | 21/11 | Baseline sequencial | Implementar `fitSequencial` com coleções Scala (`groupBy`/`mapValues`) como gabarito. | Implementar `predictSequencial` com um `ModeloNB` mockado (parâmetros teóricos) e o cálculo de acurácia. |
| 4 | 22/11 | Spark (parte 1) | Mapear `RDD[Ponto]` para Pair-RDD `(label, (contagem, somaX, somaX2))`. | Enviar o `ModeloNB` via `sc.broadcast` e implementar a log-verossimilhança Gaussiana ponto a ponto. |
| 5 | 23/11 | Spark (parte 2) | Concluir `fitParalelo` com `reduceByKey`, calcular `(μ, σ² + ε)` no Driver e testar isoladamente. | Concluir `predictParalelo` (`rdd.map` com o broadcast, sem shuffle), testar com o modelo mockado e criar o script de execução em lote (10k a 150k). |
| 6 | 24/11 | União e validação | Criar `RunnerBenchmark.scala` unindo `fit` e `predict`, com leitura e `SparkSession` fora do cronômetro (`cache()` + `count()`). | Validar nos 2 datasets que `fitParalelo` + `predictParalelo` batem com o baseline sequencial (parâmetros iguais com tolerância numérica, ex.: `1e-9`, e predições idênticas). |
| 7 | 25/11 | Testes de escalabilidade | Rodar a bateria oficial do Dataset 1 (`dataset_normal.csv`, 10k a 150k) na máquina de referência (`local[k]` e JVM fixos, processos isolados). | Rodar a bateria oficial do Dataset 2 (`dataset_exponencial.csv`, 10k a 150k) na mesma máquina e consolidar os CSVs de tempo. |
| 8 | 26/11 | Gráficos e análise | Analisar tempo, decomposição de dados, granularidade de partições, balanceamento de carga e custo de shuffle vs. broadcast. | Gerar os gráficos (tamanho do dataset por tempo de execução) dos dois datasets, junto com os resultados da Regressão Logística. |
| 9 | 27/11 | Ajustes e conferência | Revisar o código, liberar memória (`unpersist`) e verificar gargalos ou ruídos de medição. | Reexecutar medições pontuais em caso de divergência e validar a saída final com a outra dupla. |
| 10 | 28/11 | Revisão final | Testar compilação (`sbt`) e execução do zero e preencher as instruções de setup e execução neste README. | Preencher a declaração de uso de IA, validar os scripts de reprodução e organizar os insumos para o relatório de 30/11. |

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

## Como compilar e executar (preencher até 28/11)

Stack base (conforme `Materiais Referência/AulaSparkDemo.zip`): Scala 2.12.18, Apache Spark 3.5.0 (`spark-sql`) e sbt.

Registrar aqui o modo de execução do Spark (`local[k]` ou Docker Master/Worker), comandos de build/execução, quantidade de cores e memória da JVM usados nos testes e o comando para rodar os scripts de escalabilidade.

## Declaração de uso de IA (preencher até 28/11)

Conforme a Seção 5.1 das instruções da disciplina, o uso de IA não é permitido na lógica paralela do algoritmo, apenas para leitura/escrita inicial de arquivos, setup de ambiente/Docker e scripts de testes e gráficos. Ao final do dia 28/11, registrar aqui se foi utilizada e em quais arquivos.
