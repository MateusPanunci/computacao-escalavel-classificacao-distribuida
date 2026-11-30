import org.apache.spark.sql.SparkSession

// Codigo teste gerado utilizando IA como permitido pelo professor. 
//O objetivo é auxiliar na implementação do algoritmo Naive Bayes,


object TestePredict {
  def main(args: Array[String]): Unit = {
    val nucleos = if (args.nonEmpty) args(0) else "*"

    val spark = SparkSession.builder()
      .appName("TestePredict")
      .master(s"local[$nucleos]")
      .getOrCreate()
    val sc = spark.sparkContext
    sc.setLogLevel("WARN")

    // 1. ModeloNB fixo com os parâmetros teóricos do dataset_normal.csv
    val modeloReferencia = ModeloNB(
      classes = Array(0, 1),
      priors = Map(0 -> 0.5, 1 -> 0.5),
      estatisticas = Map(
        0 -> EstatisticasClasse(5000L, Array(-1.5, -1.5, -1.5, -1.5), Array(1.44, 1.44, 1.44, 1.44)),
        1 -> EstatisticasClasse(5000L, Array( 1.5,  1.5,  1.5,  1.5), Array(1.44, 1.44, 1.44, 1.44))
      )
    )

    // 2. Carrega 10.000 pontos do dataset_normal.csv
    val dados = IOUtils.carregarPontosCsv("Dados/dataset_normal.csv", Some(10000))
    val dadosRdd = sc.parallelize(dados).cache()

    // 3. Chama os métodos do seu objeto NaiveBayesPredict
    val predSeq = NaiveBayesPredict.predictSequencial(dados, modeloReferencia)
    val predPar = NaiveBayesPredict.predictParalelo(sc, dadosRdd, modeloReferencia).collect().toSeq

    // 4. Compara resultados e calcula acurácia
    val divergencias = predSeq.zip(predPar).count { case (s, p) => s != p }
    val acuraciaSeq = NaiveBayesPredict.calcularAcuraciaPasso2(dados, predSeq)
    val acuraciaPar = NaiveBayesPredict.calcularAcuraciaPasso2(dados, predPar)

    println(s"Total de pontos testados: ${dados.length}")
    println(s"Divergências (Sequencial vs Paralelo): $divergencias")
    println(f"Acurácia Sequencial: ${acuraciaSeq * 100}%.2f%%")
    println(f"Acurácia Paralela:   ${acuraciaPar * 100}%.2f%%")


    IOUtils.salvarPredicoesCsv("saida/predicoes_teste.csv", dados.map(_.label), predPar)
    println("Arquivo salvo em: saida/predicoes_teste.csv")
    
    spark.stop()
  }
}