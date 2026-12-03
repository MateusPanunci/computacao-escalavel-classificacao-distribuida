import org.apache.spark.SparkContext
import org.apache.spark.rdd.RDD

case class Ponto(
  features: Array[Double],
  label: Int
) extends Serializable

case class EstatisticasClasse(
  contagem: Long,
  medias: Array[Double],
  variancias: Array[Double]
) extends Serializable

case class ModeloNB(
  classes: Array[Int],
  priors: Map[Int, Double],
  estatisticas: Map[Int, EstatisticasClasse]
) extends Serializable

case class ModeloRL(
  pesos: Array[Double],
  intercepto: Double
) extends Serializable

trait Classificador[M] {
  def fit(sc: SparkContext, treino: RDD[Ponto]): M
  def predict(sc: SparkContext, dados: RDD[Ponto], modelo: M): RDD[Int]
}
