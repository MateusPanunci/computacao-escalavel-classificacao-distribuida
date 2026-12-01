# Contrato Comum e Utilitários de I/O (`io-e-contrato/`)

Este subdiretório reúne o contrato de interface compartilhado entre os algoritmos do grupo e os utilitários de leitura/escrita dos datasets sintéticos (`Dados/`), mantidos de forma isolada para não interferir no fluxo das duplas até a integração final no projeto `sbt`.

## 1. Contrato (`Contrato.scala`)

- **`Ponto(features: Array[Double], label: Int)`:** representa uma amostra dos datasets (`f1,f2,f3,f4,label`), serializável para uso direto em `RDD[Ponto]`.
- **`EstatisticasClasse(contagem: Long, medias: Array[Double], variancias: Array[Double])`:** estatísticas agregadas por classe no treinamento do Naive Bayes Gaussiano.
- **`ModeloNB(classes: Array[Int], priors: Map[Int, Double], estatisticas: Map[Int, EstatisticasClasse])`:** modelo serializável retornado por `NaiveBayesFit.fit` e enviado aos Executors via `sc.broadcast` em `NaiveBayesPredict.predict`.
- **`trait Classificador[M]`:** contrato genérico comum a todo o grupo:
  - **Naive Bayes:** implementa `Classificador[ModeloNB]` (`fit` retorna `ModeloNB`; `predict` recebe `ModeloNB` e retorna `RDD[Int]`).
  - **Regressão Logística:** pode implementar `Classificador[ModeloRL]` (ou outro tipo de modelo `M` serializável) sob exatamente a mesma assinatura de entrada (`RDD[Ponto]`) e saída (`RDD[Int]`).

## 2. Utilitários de I/O (`IOUtils.scala`)

- **`carregarPontosCsv(caminho, limite)`:** lê os arquivos CSV em `Dados/` (`dataset_normal.csv` e `dataset_exponencial.csv`), ignorando o cabeçalho e permitindo fatiamento incremental (`10k` a `150k` linhas).
- **`separarTreinoTeste(pontos, proporcaoTreino = 0.8)`:** divide a sequência de `Ponto` em treino e teste (padrão 80/20).
- **`salvarPredicoesCsv(caminhoSaida, reais, preditos)`:** grava o arquivo de saída padronizado no formato `label_real,label_predito`.

## 3. Transparência sobre Uso de IA

Consulte [DECLARACAO_USO_IA.md](DECLARACAO_USO_IA.md) para o registro formal do uso de IA exclusivamente nesses arquivos auxiliares (conforme Seção 5.1 das instruções da disciplina).
