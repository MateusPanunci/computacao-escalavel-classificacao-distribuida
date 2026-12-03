# Regressão Logística Paralela em Scala

Projeto da disciplina de Computação Escalável (Ciência de Dados e Inteligência Artificial - UEL, Prof.ª Larissa C. Shimomura).

O grupo (4 pessoas) implementa dois algoritmos de classificação sob a mesma interface e os mesmos dois datasets. Este subprojeto cobre a parte da dupla responsável pela Regressão Logística em Scala (2.12.18) com Apache Spark (3.5.0): Mateus Panunci Gonçalves e Alexandre da Silva Marchioli.

## Paralelização com base no conteúdo da disciplina

A implementação segue o modelo funcional em Scala (`val`, `case class`, `trait` e funções *higher-order*) sobre Apache Spark (`SparkSession` com RDDs), conforme visto em aula:

1. **Decomposição de dados e interface:** os registros são distribuídos por decomposição de dados entre as partições do `RDD[Ponto]`, respeitando a granularidade de partições conforme o número de núcleos configurados (`local[k]`). A `trait Classificador[M]` (em `../io-e-contrato/Contrato.scala`) define o contrato único de `fit` e `predict` compartilhado com o outro algoritmo do grupo, usando `case class` serializáveis (`Ponto`, `ModeloRL` e `Gradiente`).
2. **Treinamento (`fit`) iterativo com MapReduce e Broadcast:** utiliza Descida do Gradiente em Lote (*Batch Gradient Descent*) com 100 iterações e taxa de aprendizado `0.1`. A cada iteração, o modelo atual (`ModeloRL`) é enviado aos Executors via `sc.broadcast` (evitando reenvio ponto a ponto). Cada partição calcula localmente a soma parcial dos gradientes com `mapPartitions` (`gradienteDaParticao`) — reduzindo o tráfego de rede — e o `reduce(somar)` combina as somas parciais para atualizar o modelo único no Driver, liberando o broadcast em seguida com `unpersist()`. A função sigmoide trata separadamente `z >= 0` e `z < 0` para evitar *overflow* numérico.
3. **Predição (`predict`) com Broadcast sem shuffle:** como o `ModeloRL` treinado (vetor de pesos e intercepto) é pequeno, ele é enviado aos Executors via `sc.broadcast` e aplicado localmente sobre cada partição com `mapPartitions` (sem *shuffle*), classificando cada instância com limiar `0.5` (`FuncoesRL.classificar`). O cálculo paralelo de acurácia também agrega `(acertos, total)` por partição antes do `reduce`.
4. **Lazy Evaluation e medição de tempo:** como o Spark constrói um DAG e só executa transformações ao encontrar uma ação, os dados são materializados nos Executors antes do cronômetro (`localCheckpoint()` seguido de `count()`), deixando leitura de CSV e inicialização da `SparkSession` fora da medição. Na predição, o `.count()` força a execução completa do `RDD[Int]`. O benchmark realiza aquecimento prévio da JVM (30 execuções) e registra a mediana de 5 repetições para cada volume de dados (`10k` a `150k`).

## Estrutura dos arquivos

| Arquivo | Descrição |
| :--- | :--- |
| `../io-e-contrato/Contrato.scala` | Contrato compartilhado pelo grupo: `Ponto`, `ModeloRL` e `trait Classificador[M]`. |
| `../io-e-contrato/IOUtils.scala` | Leitura dos CSVs em `../Dados/`, divisão treino/teste (80/20) e gravação das predições em CSV. |
| `src/main/scala/FuncoesRL.scala` | Funções matemáticas compartilhadas: inicialização zerada, produto escalar, sigmoide estável, probabilidade e classificação (`>= 0.5`). |
| `src/main/scala/RegressaoLogisticaFit.scala` | Treinamento paralelo (MapReduce com `mapPartitions`, `reduce` e `broadcast`), estrutura `Gradiente` e atualização dos pesos. |
| `src/main/scala/RegressaoLogisticaPredict.scala` | Predição paralela com `broadcast` e cálculo de acurácia (sequencial e paralelo). |
| `src/main/scala/RegressaoLogisticaSequencial.scala` | Versão sequencial em uma única thread (`fitSequencial` e `predictSequencial`) usada como referência de corretude. |
| `src/main/scala/RegressaoLogistica.scala` | Implementação da `trait Classificador[ModeloRL]`, integrando `fitParalelo` e `predictParalelo` à interface comum. |
| `src/main/scala/RegressaoLogisticaTestPredict.scala` | Validação isolada do `predict` (sequencial vs. paralelo) e registro do histórico em `saida/historico_testes.txt`. |
| `src/main/scala/RegressaoLogisticaTestFit.scala` | Validação completa (`fit` + `predict`, sequencial vs. paralelo) nos datasets `normal` e `exponencial` (150k pontos). |
| `src/main/scala/RunnerBenchmark.scala` | Bateria de testes de escalabilidade (`10k` a `150k` pontos) gravando os tempos em `saida/tempos_regressao_logistica_*.csv`. |

## Como compilar e executar

Stack base (conforme `../docs/Materiais Referência/AulaSparkDemo.zip`): Scala 2.12.18, Apache Spark 3.5.0 (`spark-sql`) e sbt.

Pré-requisitos: JDK 17 ou 21 e sbt 1.9+ no `PATH` (o sbt baixa Scala e Spark automaticamente na primeira compilação). Todos os comandos `sbt` abaixo são executados dentro de `regressao-logistica/`:

- `build.sbt`: Scala 2.12.18, Spark 3.5.0 (`spark-sql`) e `slf4j-simple`. Inclui automaticamente os arquivos compartilhados de `../io-e-contrato/` (`Contrato.scala` e `IOUtils.scala`) na compilação junto com `src/main/scala/`.
- `sbt run` executa em JVM separada (`fork`), com memória fixa de **2 GB** (`-Xms2g -Xmx2g`), `-Djava.security.manager=allow` e as flags `--add-opens` necessárias ao Spark no Java 17/21.
- Os datasets compartilhados são lidos de `../Dados/dataset_normal.csv` e `../Dados/dataset_exponencial.csv`.

```bash
# Dentro de regressao-logistica/
sbt compile                                 # compila todo o projeto (incluindo ../io-e-contrato/)
sbt "runMain TestePredict 4"                # validação isolada do predict em local[4] (sequencial vs. paralelo)
sbt "runMain TesteFit 4"                    # validação completa em local[4] (fit + predict nos 2 datasets, 150k pontos)
sbt "runMain RunnerBenchmark 4 5"           # benchmark de escalabilidade: local[4], mediana de 5 repetições (10k a 150k)
```

### Geração dos gráficos de escalabilidade

Os CSVs gerados em `regressao-logistica/saida/` (`tempos_regressao_logistica_normal.csv` e `tempos_regressao_logistica_exponencial.csv`) seguem exatamente o mesmo formato dos CSVs do Naive Bayes e são plotados pelo script compartilhado na raiz (`../scripts/gerar_graficos.py`):

```bash
# Dentro de regressao-logistica/ — gera os 4 gráficos da Regressão Logística em saida/graficos/
python3 ../scripts/gerar_graficos.py --entrada saida --saida saida/graficos
```

Para gerar os gráficos **comparativos** exibindo Naive Bayes e Regressão Logística lado a lado (a partir da raiz do repositório):

```bash
python3 scripts/gerar_graficos.py           # lê naive-bayes/saida e regressao-logistica/saida e salva em saida/graficos/
```

## Declaração de uso de IA

Conforme a Seção 5.1 das instruções da disciplina (`../docs/Instruções Trabalho/requisitos_completo.pdf`), **nenhuma** ferramenta de IA foi utilizada na implementação da lógica paralela ou sequencial do algoritmo de Regressão Logística (`FuncoesRL.scala`, `RegressaoLogisticaFit.scala`, `RegressaoLogisticaPredict.scala` e `RegressaoLogisticaSequencial.scala`).

O apoio de IA restringiu-se exclusivamente aos arquivos auxiliares permitidos (setup de ambiente, I/O compartilhado, delegação ao contrato, automação de testes/benchmark e documentação), detalhados na tabela abaixo e em `../io-e-contrato/DECLARACAO_USO_IA.md`:

| Arquivo(s) | Finalidade do uso de IA |
| :--- | :--- |
| `regressao-logistica/build.sbt` e `regressao-logistica/project/build.properties` | Setup do ambiente `sbt`, versões Scala/Spark e flags da JVM para Java 17/21. |
| `io-e-contrato/Contrato.scala` | Estruturação inicial das `case class` e da interface genérica `Classificador[M]`. |
| `io-e-contrato/IOUtils.scala` | Funções auxiliares de leitura inicial dos CSVs, divisão treino/teste e escrita das predições em CSV. |
| `regressao-logistica/src/main/scala/RegressaoLogistica.scala` | Ligação entre a interface `Classificador[ModeloRL]` e as funções `fitParalelo` e `predictParalelo` (apenas delegação, sem lógica do algoritmo). |
| `regressao-logistica/src/main/scala/RegressaoLogisticaTestPredict.scala` e `RegressaoLogisticaTestFit.scala` | Scripts de automação dos testes de validação (sequencial vs. paralelo) e registro de histórico em `saida/historico_testes.txt`. |
| `regressao-logistica/src/main/scala/RunnerBenchmark.scala` | Automação da bateria de testes de escalabilidade (`10k` a `150k`), aquecimento da JVM e gravação dos CSVs de tempos. |
| `scripts/gerar_graficos.py` | Script Python compartilhado na raiz para geração automatizada dos gráficos de escalabilidade (individuais e comparativos) a partir dos CSVs. |
| `regressao-logistica/README.md` | Documentação de estrutura, compilação e execução do subprojeto. |
