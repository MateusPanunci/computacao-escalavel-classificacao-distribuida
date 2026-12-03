import java.io.{File, PrintWriter}
import org.apache.spark.SparkContext
import org.apache.spark.sql.SparkSession

// Codigo de automação dos testes de escalabilidade gerado utilizando IA como permitido pela disciplina.
// Uso:
//   sbt "runMain RunnerBenchmark <nucleos> <repeticoes>"   (padrão: * e 5)
//   sbt "runMain RunnerBenchmark sequencial <repeticoes>"  (referência sequencial sem Spark)
object RunnerBenchmark {

  val DATASETS = Seq("normal", "exponencial")
  val TAMANHOS = 10000 to 150000 by 10000
  // 30 execuções de aquecimento (com 150k pontos) antes de medir. Valor escolhido observando
  // as curvas: com 1 ou 10 aquecimentos os menores tamanhos ainda saíam mais lentos (JVM fria);
  // com 30 os tempos passaram a crescer com o tamanho do dataset.
  val AQUECIMENTOS = 30

  def mediana(valores: Seq[Double]): Double = {
    val ordenados = valores.sorted
    ordenados(ordenados.length / 2)
  }

  def milissegundosDesde(inicio: Long): Double = (System.nanoTime() - inicio) / 1e6

  // Duas casas decimais, sempre com ponto (o CSV não pode usar vírgula decimal).
  def arredondar(valor: Double): Double = math.round(valor * 100) / 100.0

  // Mede fit e predict de um algoritmo que segue a interface comum (Contrato.scala).
  // Retorna (tempo do fit, tempo do predict) em milissegundos.
  def medirUmaVez[M](sc: SparkContext, algoritmo: Classificador[M], treino: Seq[Ponto], teste: Seq[Ponto]): (Double, Double) = {
    // Leitura e envio dos dados ao Spark ficam fora do cronômetro.
    // localCheckpoint (em vez de cache) guarda os dados nos executores e evita
    // que o parallelize reenvie todos os pontos junto com cada tarefa medida.
    val treinoRdd = sc.parallelize(treino).localCheckpoint()
    val testeRdd = sc.parallelize(teste).localCheckpoint()
    treinoRdd.count()
    testeRdd.count()

    val inicioFit = System.nanoTime()
    val modelo = algoritmo.fit(sc, treinoRdd)
    val tempoFit = milissegundosDesde(inicioFit)

    // O Spark é preguiçoso: o count() força a predição a realmente executar.
    val inicioPredict = System.nanoTime()
    algoritmo.predict(sc, testeRdd, modelo).count()
    val tempoPredict = milissegundosDesde(inicioPredict)

    treinoRdd.unpersist()
    testeRdd.unpersist()
    (tempoFit, tempoPredict)
  }

  // Mede fit e predict na implementação sequencial (1 thread, sem Spark).
  def medirSequencialUmaVez(treino: Seq[Ponto], teste: Seq[Ponto]): (Double, Double) = {
    val inicioFit = System.nanoTime()
    val modelo = RegressaoLogisticaSequencial.fitSequencial(treino)
    val tempoFit = milissegundosDesde(inicioFit)

    val inicioPredict = System.nanoTime()
    val predicoes = RegressaoLogisticaSequencial.predictSequencial(teste, modelo)
    val tempoPredict = milissegundosDesde(inicioPredict)
    require(predicoes.length == teste.length)

    (tempoFit, tempoPredict)
  }

  def executarSequencial(repeticoes: Int): Unit = {
    val nomeAlgoritmo = "regressao_logistica_sequencial"
    for (nome <- DATASETS) {
      val todosPontos = IOUtils.carregarPontosCsv(s"../Dados/dataset_$nome.csv", Some(TAMANHOS.max))

      val (treinoAquec, testeAquec) = IOUtils.separarTreinoTeste(todosPontos)
      (1 to AQUECIMENTOS).foreach(_ => medirSequencialUmaVez(treinoAquec, testeAquec))

      val arquivoSaida = new File(s"saida/tempos_${nomeAlgoritmo}_$nome.csv")
      arquivoSaida.getParentFile.mkdirs()
      val writer = new PrintWriter(arquivoSaida)
      writer.println("algoritmo,dataset,pontos,nucleos,repeticoes,tempo_fit_ms,tempo_predict_ms,tempo_total_ms")

      try {
        for (tamanho <- TAMANHOS) {
          val (treino, teste) = IOUtils.separarTreinoTeste(todosPontos.take(tamanho))
          val medicoes = (1 to repeticoes).map(_ => medirSequencialUmaVez(treino, teste))

          val tempoFit = mediana(medicoes.map(_._1))
          val tempoPredict = mediana(medicoes.map(_._2))
          val tempoTotal = mediana(medicoes.map { case (fit, predict) => fit + predict })

          writer.println(s"$nomeAlgoritmo,$nome,$tamanho,1,$repeticoes," +
            s"${arredondar(tempoFit)},${arredondar(tempoPredict)},${arredondar(tempoTotal)}")
          println(f"[SEQ] $nome%-12s $tamanho%7d pontos | fit $tempoFit%9.2f ms | predict $tempoPredict%9.2f ms | total $tempoTotal%9.2f ms")
        }
      } finally {
        writer.close()
      }
      println(s"Tempos sequenciais salvos em: ${arquivoSaida.getPath}\n")
    }
  }

  def main(args: Array[String]): Unit = {
    val nucleos = if (args.length > 0) args(0) else "*"
    val repeticoes = if (args.length > 1) args(1).toInt else 5

    if (nucleos.equalsIgnoreCase("sequencial")) {
      executarSequencial(repeticoes)
      return
    }

    val nomeAlgoritmo = "regressao_logistica"
    val algoritmo = RegressaoLogistica

    val spark = SparkSession.builder()
      .appName("RunnerBenchmark")
      .master(s"local[$nucleos]")
      .getOrCreate()
    val sc = spark.sparkContext
    sc.setLogLevel("WARN")

    try {
      for (nome <- DATASETS) {
        val todosPontos = IOUtils.carregarPontosCsv(s"../Dados/dataset_$nome.csv", Some(TAMANHOS.max))

        // Aquecimento da JVM: as primeiras execuções são mais lentas (o código ainda
        // não foi otimizado pelo JIT) e não entram no resultado.
        val (treinoAquec, testeAquec) = IOUtils.separarTreinoTeste(todosPontos)
        (1 to AQUECIMENTOS).foreach(_ => medirUmaVez(sc, algoritmo, treinoAquec, testeAquec))

        val arquivoSaida = new File(s"saida/tempos_${nomeAlgoritmo}_$nome.csv")
        arquivoSaida.getParentFile.mkdirs()
        val writer = new PrintWriter(arquivoSaida)
        writer.println("algoritmo,dataset,pontos,nucleos,repeticoes,tempo_fit_ms,tempo_predict_ms,tempo_total_ms")

        try {
          for (tamanho <- TAMANHOS) {
            val (treino, teste) = IOUtils.separarTreinoTeste(todosPontos.take(tamanho))
            val medicoes = (1 to repeticoes).map(_ => medirUmaVez(sc, algoritmo, treino, teste))

            val tempoFit = mediana(medicoes.map(_._1))
            val tempoPredict = mediana(medicoes.map(_._2))
            val tempoTotal = mediana(medicoes.map { case (fit, predict) => fit + predict })

            writer.println(s"$nomeAlgoritmo,$nome,$tamanho,${sc.defaultParallelism},$repeticoes," +
              s"${arredondar(tempoFit)},${arredondar(tempoPredict)},${arredondar(tempoTotal)}")
            println(f"$nome%-12s $tamanho%7d pontos | fit $tempoFit%9.2f ms | predict $tempoPredict%9.2f ms | total $tempoTotal%9.2f ms")
          }
        } finally {
          writer.close()
        }
        println(s"Tempos salvos em: ${arquivoSaida.getPath}\n")
      }
    } finally {
      spark.stop()
    }
  }
}
