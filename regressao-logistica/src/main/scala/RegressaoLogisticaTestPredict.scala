import java.io.{File, FileWriter, PrintWriter, StringWriter}
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import org.apache.spark.sql.SparkSession

// Codigo de teste e log gerado utilizando IA como permitido pela disciplina.
// Valida o predict isoladamente e registra o histórico de testes.
object TestePredict {

  val CAMINHO_HISTORICO = "saida/historico_testes.txt"

  def registrarHistorico(status: String, detalhes: String, executor: String = "TestePredict"): Unit = {
    val arquivo = new File(CAMINHO_HISTORICO)
    Option(arquivo.getParentFile).foreach(_.mkdirs())
    val agora = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
    val writer = new PrintWriter(new FileWriter(arquivo, true))
    try {
      writer.println("============================================================")
      writer.println(s"Data/Hora : $agora")
      writer.println(s"Executor  : $executor")
      writer.println(s"Status    : $status")
      writer.println("------------------------------------------------------------")
      writer.println(detalhes.trim)
      writer.println("============================================================\n")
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

      // Modelo fixo de referência para validar o predict sem depender do fit
      val modeloReferencia = ModeloRL(
        pesos = Array(1.0, 1.0, 1.0, 1.0),
        intercepto = 0.0
      )

      val dados = IOUtils.carregarPontosCsv("../Dados/dataset_normal.csv", Some(10000))
      val dadosRdd = sc.parallelize(dados).cache()

      val predSeq = RegressaoLogisticaSequencial.predictSequencial(dados, modeloReferencia)
      val predPar = RegressaoLogisticaPredict.predictParalelo(sc, dadosRdd, modeloReferencia).collect().toSeq

      val divergencias = predSeq.zip(predPar).count { case (s, p) => s != p }
      val acuraciaSeq = RegressaoLogisticaPredict.calcularAcuraciaSequencial(dados, predSeq)
      val acuraciaPar = RegressaoLogisticaPredict.calcularAcuraciaParalela(sc, dadosRdd, modeloReferencia)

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
