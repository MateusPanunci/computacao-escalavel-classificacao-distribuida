import java.io.{BufferedWriter, File, FileWriter}
import scala.io.Source

object IOUtils {

  def carregarPontosCsv(caminho: String, limite: Option[Int] = None): Seq[Ponto] = {
    val source = Source.fromFile(caminho, "UTF-8")
    try {
      val linhasDados = source.getLines().drop(1)
      val selecionadas = limite match {
        case Some(n) => linhasDados.take(n)
        case None    => linhasDados
      }

      selecionadas
        .map(_.trim)
        .filter(_.nonEmpty)
        .map { linha =>
          val cols = linha.split(",")
          val features = cols.init.map(_.toDouble)
          val label = cols.last.toInt
          Ponto(features, label)
        }
        .toVector
    } finally {
      source.close()
    }
  }

  def separarTreinoTeste(
    pontos: Seq[Ponto],
    proporcaoTreino: Double = 0.8
  ): (Seq[Ponto], Seq[Ponto]) = {
    val corte = (pontos.length * proporcaoTreino).toInt
    pontos.splitAt(corte)
  }

  def salvarPredicoesCsv(
    caminhoSaida: String,
    reais: Seq[Int],
    preditos: Seq[Int]
  ): Unit = {
    val arquivo = new File(caminhoSaida)
    Option(arquivo.getParentFile).foreach(_.mkdirs())
    val writer = new BufferedWriter(new FileWriter(arquivo))
    try {
      writer.write("label_real,label_predito\n")
      reais.zip(preditos).foreach { case (real, pred) =>
        writer.write(s"$real,$pred\n")
      }
    } finally {
      writer.close()
    }
  }
}
