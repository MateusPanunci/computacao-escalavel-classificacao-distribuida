import org.apache.spark.SparkContext
import org.apache.spark.rdd.RDD

// Interface comum do grupo (Contrato.scala).
object RegressaoLogistica extends Classificador[ModeloRL] {

  override def fit(sc: SparkContext, treino: RDD[Ponto]): ModeloRL =
    RegressaoLogisticaFit.fitParalelo(sc, treino)

  override def predict(sc: SparkContext, dados: RDD[Ponto], modelo: ModeloRL): RDD[Int] =
    RegressaoLogisticaPredict.predictParalelo(sc, dados, modelo)
}
