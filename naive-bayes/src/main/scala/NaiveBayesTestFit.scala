import java.io.{PrintWriter, StringWriter}
import org.apache.spark.sql.SparkSession

// Codigo de teste gerado utilizando IA como permitido pela disciplina.
object TesteFit {

  val TOLERANCIA = 1e-6
  val DATASETS = Seq("normal", "exponencial")

  // Priors, médias e variâncias de todas as classes em uma única lista.
  def valores(modelo: ModeloNB): Seq[Double] =
    modelo.classes.toSeq.flatMap { c =>
      val e = modelo.estatisticas(c)
      Seq(modelo.priors(c)) ++ e.medias ++ e.variancias
    }

  def descrever(modelo: ModeloNB): String =
    modelo.classes.map { c =>
      val e = modelo.estatisticas(c)
      s"  classe $c: prior=${modelo.priors(c)} medias=${e.medias.mkString(", ")} variancias=${e.variancias.mkString(", ")}"
    }.mkString("\n")

  def main(args: Array[String]): Unit = {
    val nucleos = if (args.nonEmpty) args(0) else "*"
    var sparkOpt: Option[SparkSession] = None

    try {
      val spark = SparkSession.builder()
        .appName("TesteFit")
        .master(s"local[$nucleos]")
        .getOrCreate()
      sparkOpt = Some(spark)
      val sc = spark.sparkContext
      sc.setLogLevel("WARN")

      var tudoOk = true
      val resumos = DATASETS.map { nome =>
        val dados = IOUtils.carregarPontosCsv(s"../Dados/dataset_$nome.csv", Some(150000))
        val (treino, teste) = IOUtils.separarTreinoTeste(dados)
        val treinoRdd = sc.parallelize(treino).cache()
        val testeRdd = sc.parallelize(teste).cache()

        val modeloSeq = NaiveBayesFit.fitSequencial(treino)
        val modeloPar = NaiveBayes.fit(sc, treinoRdd)
        val difModelo = valores(modeloSeq).zip(valores(modeloPar))
          .map { case (x, y) => math.abs(x - y) }.max

        val predSeq = NaiveBayesPredict.predictSequencial(teste, modeloSeq)
        val predPar = NaiveBayes.predict(sc, testeRdd, modeloPar).collect().toSeq
        val divergencias = predSeq.zip(predPar).count { case (s, p) => s != p }
        val acuraciaSeq = NaiveBayesPredict.calcularAcuraciaSequencial(teste, predSeq)
        val acuraciaPar = NaiveBayesPredict.calcularAcuraciaParalela(sc, testeRdd, modeloPar)

        val arquivoSaida = s"saida/predicoes_fit_$nome.csv"
        IOUtils.salvarPredicoesCsv(arquivoSaida, teste.map(_.label), predPar)

        tudoOk = tudoOk && difModelo < TOLERANCIA && divergencias == 0

        val resumo =
          f"""Dataset: dataset_$nome.csv (treino=${treino.length}, teste=${teste.length})
             |Master Spark: ${sc.master} (partições: ${treinoRdd.getNumPartitions})
             |Maior diferença modelo (Sequencial vs Paralelo): $difModelo%.3e
             |Divergências predição (Sequencial vs Paralelo): $divergencias
             |Acurácia Sequencial: ${acuraciaSeq * 100}%.2f%%
             |Acurácia Paralela:   ${acuraciaPar * 100}%.2f%%
             |Modelo treinado (paralelo):
             |${descrever(modeloPar)}
             |Arquivo salvo em:    $arquivoSaida""".stripMargin

        treinoRdd.unpersist()
        testeRdd.unpersist()
        resumo
      }

      val resumo = resumos.mkString("\n\n")
      println(resumo)
      val status = if (tudoOk) "SUCESSO" else "ALERTA (DIVERGENCIA SEQ vs PAR)"
      TestePredict.registrarHistorico(status, resumo, "TesteFit")

    } catch {
      case e: Throwable =>
        val sw = new StringWriter()
        e.printStackTrace(new PrintWriter(sw))
        val erroMsg = s"Exceção: ${e.getClass.getName}: ${e.getMessage}\n$sw"
        System.err.println(erroMsg)
        TestePredict.registrarHistorico("FALHA (RUNTIME)", erroMsg, "TesteFit")
        sys.exit(1)
    } finally {
      sparkOpt.foreach(_.stop())
    }
  }
}
