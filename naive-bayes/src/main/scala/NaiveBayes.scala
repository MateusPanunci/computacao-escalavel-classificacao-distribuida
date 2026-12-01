import org.apache.spark.SparkContext
import org.apache.spark.rdd.RDD

// Interface comum do grupo (Contrato.scala).
object NaiveBayes extends Classificador[ModeloNB] {

  override def fit(sc: SparkContext, treino: RDD[Ponto]): ModeloNB =
    NaiveBayesFit.fitParalelo(sc, treino)

  override def predict(sc: SparkContext, dados: RDD[Ponto], modelo: ModeloNB): RDD[Int] =
    NaiveBayesPredict.predictParalelo(sc, dados, modelo)
}
