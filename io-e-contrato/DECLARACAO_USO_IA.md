# Declaração de Uso de Inteligência Artificial

Em conformidade com a **Seção 5.1 (Política de Uso de Inteligência Artificial)** das instruções do trabalho da disciplina de **Computação Escalável (2COP022 — UEL)**, declaramos explicitamente que ferramentas de Inteligência Artificial foram utilizadas **exclusivamente** no apoio à criação dos seguintes arquivos auxiliares (Dupla 1 — Naive Bayes):

| Arquivo(s) | Finalidade do Uso de IA |
| :--- | :--- |
| `io-e-contrato/Contrato.scala` | Estruturação inicial das `case class` (`Ponto`, `EstatisticasClasse`, `ModeloNB`) e da `trait Classificador[M]` genérica para padronização da interface entre as duplas. |
| `io-e-contrato/IOUtils.scala` | Implementação das funções utilitárias de leitura inicial dos arquivos CSV (`Dados/dataset_normal.csv` e `Dados/dataset_exponencial.csv`), fatiamento de amostras (`limite`), divisão treino/teste e escrita das predições em CSV. |
| `io-e-contrato/README.md` | Documentação do contrato genérico `Classificador[M]` e das funções de I/O deste subdiretório. |
| `naive-bayes/build.sbt` e `naive-bayes/project/build.properties` | Setup do ambiente: configuração do projeto sbt (Scala 2.12.18, Spark 3.5.0), inclusão de `../io-e-contrato/` como fonte e opções da JVM para Java 17/21. |
| `naive-bayes/src/main/scala/VerificarAmbiente.scala` | Setup do ambiente: teste rápido que sobe o Spark em `local[k]` e lê os CSVs com `IOUtils` (não contém lógica do algoritmo). |
| `naive-bayes/src/main/scala/NaiveBayesTestPredict.scala`, `NaiveBayesTestFit.scala` e `naive-bayes/rodar_teste.sh` | Scripts auxiliares de automação dos testes de validação e registro de histórico em `naive-bayes/saida/historico_testes.txt`. |
| `naive-bayes/src/main/scala/RunnerBenchmark.scala` | Automação da bateria de testes de escalabilidade (`10k` a `150k`), aquecimento da JVM e gravação dos CSVs de tempos. |
| `scripts/gerar_graficos.py` | Script Python compartilhado na raiz para geração automatizada dos gráficos de escalabilidade (individuais e comparativos) a partir dos CSVs de tempos. |

## Escopo e Isolamento
- **Lógica paralela/distribuída:** **Nenhuma** parte da lógica paralela ou sequencial do algoritmo Naive Bayes (`NaiveBayesFit.scala`, `NaiveBayesPredict.scala` e `NaiveBayes.scala`) foi gerada por IA, sendo desenvolvida pelos integrantes da dupla conforme registrado no histórico de commits do repositório.
- **Organização:** Os contratos e utilitários compartilhados ficam na pasta `io-e-contrato/` na raiz do repositório, reutilizados por ambas as duplas.

---

## Dupla 2 — Regressão Logística

Ferramentas de Inteligência Artificial foram utilizadas **exclusivamente** no apoio à criação dos seguintes arquivos auxiliares:

| Arquivo(s) | Finalidade do Uso de IA |
| :--- | :--- |
| `regressao-logistica/build.sbt` e `regressao-logistica/project/build.properties` | Setup do ambiente: configuração do projeto sbt (Scala 2.12.18, Spark 3.5.0), inclusão de `../io-e-contrato/` como fonte e opções da JVM para Java 17/21. Mesmo padrão do Naive Bayes. |
| `regressao-logistica/src/main/scala/RunnerBenchmark.scala` | Automação da bateria de testes de escalabilidade (`10k` a `150k`), aquecimento da JVM e gravação dos CSVs de tempos. Mesmo padrão do Naive Bayes, com troca do nome do algoritmo. |
| `regressao-logistica/src/main/scala/RegressaoLogisticaTestPredict.scala` e `RegressaoLogisticaTestFit.scala` | Scripts auxiliares de automação dos testes de validação (sequencial vs. paralelo) e registro do histórico em `regressao-logistica/saida/historico_testes.txt`. |
| `regressao-logistica/src/main/scala/RegressaoLogistica.scala` | Ligação entre a interface `Classificador[ModeloRL]` e as funções `fitParalelo` e `predictParalelo` (apenas delegação, sem lógica do algoritmo). |

### Escopo e Isolamento
- **Lógica do algoritmo:** **Nenhuma** parte da lógica do algoritmo de Regressão Logística (`FuncoesRL.scala`, `RegressaoLogisticaFit.scala`, `RegressaoLogisticaPredict.scala` e `RegressaoLogisticaSequencial.scala`) foi gerada por IA, sendo desenvolvida pelos integrantes da dupla conforme registrado no histórico de commits do repositório.
