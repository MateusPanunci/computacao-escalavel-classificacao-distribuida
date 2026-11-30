import org.apache.spark.SparkContext
import org.apache.spark.rdd.RDD
import org.apache.spark.sql.SparkSession
import scala.math.{Pi, log}


object NaiveBayesPredict{


	def preverInstancia(features: Array[Double], modelo: ModeloNB): Int = {
    modelo.classes.maxBy { classe =>
		val logPior = log(modelo.prior(classe) + EPSILON)
		val Est = modelo.estatisticas(classe)
		val mu = est..medias
		val sigma2 = est.variancias
		
	}


}


