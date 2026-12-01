import java.io.{File, FileWriter, PrintWriter, StringWriter}
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import org.apache.spark.sql.SparkSession

// Codigo de teste e log gerado utilizando IA como permitido pela disciplina.
// O objetivo é auxiliar na validação e registrar histórico de falhas/sucessos.
object TestePredict {

  val CAMINHO_HISTORICO = "saida/historico_testes.txt"

  def registrarHistorico(status: String, detalhes: String, executor: String = "TestePredict"): Unit = {
    val arquivo = new File(CAMINHO_HISTORICO)
    Option(arquivo.getParentFile).foreach(_.mkdirs())
    val agora = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
    val writer = new PrintWriter(new FileWriter(arquivo, true))
    try {
      writer.println(s"============================================================")
      writer.println(s"Data/Hora : $agora")
      writer.println(s"Executor  : $executor")
      writer.println(s"Status    : $status")
      writer.println(s"------------------------------------------------------------")
      writer.println(detalhes.trim)
      writer.println(s"============================================================\n")
    } finally {
      writer.close()
    }
  }

  def main(args: Array[String]): Unit = {
    val nucleos = if (args.nonEmpty) args(0) else "*"
    var sparkOpt: Option[SparkSession] = None

    try {
      val spark = SparkSession.builder()
        .appName("TestePredict")
        .master(s"local[$nucleos]")
        .getOrCreate()
      sparkOpt = Some(spark)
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
      val dados = IOUtils.carregarPontosCsv("../Dados/dataset_normal.csv", Some(10000))
      val dadosRdd = sc.parallelize(dados).cache()

      // 3. Chama os métodos do objeto NaiveBayesPredict
      val predSeq = NaiveBayesPredict.predictSequencial(dados, modeloReferencia)
      val predPar = NaiveBayesPredict.predictParalelo(sc, dadosRdd, modeloReferencia).collect().toSeq

      // 4. Compara resultados e calcula acurácia (sequencial e paralela)
      val divergencias = predSeq.zip(predPar).count { case (s, p) => s != p }
      val acuraciaSeq = NaiveBayesPredict.calcularAcuraciaSequencial(dados, predSeq)
      val acuraciaPar = NaiveBayesPredict.calcularAcuraciaParalela(sc, dadosRdd, modeloReferencia)

      IOUtils.salvarPredicoesCsv("saida/predicoes_teste.csv", dados.map(_.label), predPar)

      val resumo =
        f"""Total de pontos testados: ${dados.length}
           |Master Spark: ${sc.master} (partições: ${dadosRdd.getNumPartitions})
           |Divergências (Sequencial vs Paralelo): $divergencias
           |Acurácia Sequencial: ${acuraciaSeq * 100}%.2f%%
           |Acurácia Paralela:   ${acuraciaPar * 100}%.2f%%
           |Predições idênticas: ${predSeq == predPar}
           |Arquivo salvo em:    saida/predicoes_teste.csv""".stripMargin

      println(resumo)
      val status = if (divergencias == 0) "SUCESSO" else "ALERTA (DIVERGENCIA SEQ vs PAR)"
      registrarHistorico(status, resumo)

    } catch {
      case e: Throwable =>
        val sw = new StringWriter()
        e.printStackTrace(new PrintWriter(sw))
        val erroMsg = s"Exceção: ${e.getClass.getName}: ${e.getMessage}\n$sw"
        System.err.println(erroMsg)
        registrarHistorico("FALHA (RUNTIME)", erroMsg)
        sys.exit(1)
    } finally {
      sparkOpt.foreach(_.stop())
    }
  }
}
