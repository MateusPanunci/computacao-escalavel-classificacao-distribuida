import org.apache.spark.SparkContext
import org.apache.spark.rdd.RDD

// Somas acumuladas de uma classe. Aqui ficam a quantidade de pontos, soma e soma dos quadrados de cada feature.
case class Somas(
  contagem: Long,
  soma: Array[Double],
  somaQuadrados: Array[Double]
) extends Serializable

// Calcula média, variância e 'prior' de cada classe.
object NaiveBayesFit {

  def somasDoPonto(ponto: Ponto): Somas =
    Somas(1L, ponto.features, ponto.features.map(x => x * x))

  def somar(a: Somas, b: Somas): Somas =
    Somas(
      a.contagem + b.contagem,
      a.soma.zip(b.soma).map { case (x, y) => x + y },
      a.somaQuadrados.zip(b.somaQuadrados).map { case (x, y) => x + y }
    )

  def montarModelo(somasPorClasse: Map[Int, Somas]): ModeloNB = {
    val totalPontos = somasPorClasse.values.map(_.contagem).sum.toDouble

    val estatisticas = somasPorClasse.map { case (classe, s) =>
      val medias = s.soma.map(_ / s.contagem)
      // variância = média dos quadrados - quadrado da média
      // max(0, ...) existe pois arredondamento pode gerar variância negativa.
      val variancias = s.somaQuadrados.zip(medias).map { case (somaQuad, media) =>
        math.max(0.0, somaQuad / s.contagem - media * media)
      }
      classe -> EstatisticasClasse(s.contagem, medias, variancias)
    }

    val priors = somasPorClasse.map { case (classe, s) => classe -> s.contagem / totalPontos }

    ModeloNB(somasPorClasse.keys.toArray.sorted, priors, estatisticas)
  }

  def fitSequencial(treino: Seq[Ponto]): ModeloNB = {
    val somasPorClasse = treino
      .groupBy(_.label)
      .map { case (classe, pontos) => classe -> pontos.map(somasDoPonto).reduce(somar) }

    montarModelo(somasPorClasse)
  }

  // Cada partição soma seus pontos por classe e o reduceByKey junta os resultados parciais.
  def fitParalelo(sc: SparkContext, treinoRdd: RDD[Ponto]): ModeloNB = {
    val somasPorClasse = treinoRdd
      .map(ponto => (ponto.label, somasDoPonto(ponto)))
      .reduceByKey(somar)
      .collectAsMap()
      .toMap

    montarModelo(somasPorClasse)
  }
}
