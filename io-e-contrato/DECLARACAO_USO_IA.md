# Declaração de Uso de Inteligência Artificial

Em conformidade com a **Seção 5.1 (Uso de IA)** das instruções do trabalho da disciplina de **Computação Escalável (2COP022 — UEL)**, declaramos explicitamente que ferramentas de Inteligência Artificial foram utilizadas **exclusivamente** no apoio à criação dos seguintes arquivos auxiliares deste subdiretório:

| Arquivo | Finalidade do Uso de IA |
| :--- | :--- |
| `io-e-contrato/Contrato.scala` | Estruturação inicial das `case class` (`Ponto`, `EstatisticasClasse`, `ModeloNB`) e da `trait Classificador[M]` genérica para padronização da interface entre as duplas. |
| `io-e-contrato/IOUtils.scala` | Implementação das funções utilitárias de leitura inicial dos arquivos CSV (`Dados/dataset_normal.csv` e `Dados/dataset_exponencial.csv`), fatiamento de amostras (`limite`), divisão treino/teste e escrita das predições em CSV. |
| `io-e-contrato/README.md` | Documentação do contrato genérico `Classificador[M]` e das funções de I/O deste subdiretório. |
| `build.sbt` e `project/build.properties` | Setup do ambiente: configuração do projeto sbt (Scala 2.12.18, Spark 3.5.0), inclusão de `io-e-contrato/` como fonte e opções da JVM para rodar o Spark. |
| `src/main/scala/VerificarAmbiente.scala` | Setup do ambiente: teste rápido que sobe o Spark em `local[k]` e lê os CSVs com `IOUtils` (não contém lógica do algoritmo). |

## Escopo e Isolamento
- **Lógica paralela/distribuída:** **Nenhuma** parte da lógica paralela do algoritmo Naive Bayes (`fit` ou `predict`) está incluída neste subdiretório nem foi gerada por IA para entrega no repositório.
- **Isolamento:** Estes arquivos foram mantidos no subdiretório `io-e-contrato/` para não interferir no fluxo de trabalho do restante do grupo até a integração formal no projeto `sbt`.
