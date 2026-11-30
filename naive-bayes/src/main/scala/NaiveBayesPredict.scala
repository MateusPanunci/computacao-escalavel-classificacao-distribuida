import org.apache.spark.SparkContext
import org.apache.spark.rdd.RDD
import org.apache.spark.sql.SparkSession
import scala.math.{Pi, log}


object NaiveBayesPredict{
	val EPSILON: Double = 1e-9

	//Realiza a predição de uma instÂncia.
	//Calcula a probabilidade de cada classe retornanado a com maior P.

	def preverInstancia(features: Array[Double], modelo: ModeloNB): Int = {
    modelo.classes.maxBy { classe =>
      val logPrior = log(modelo.priors(classe) + EPSILON)
      val est = modelo.estatisticas(classe)
      val mu = est.medias
      val sigma2 = est.variancias

      var logVerossimilhanca = 0.0
      var i = 0
      while (i < features.length) {
        val v = sigma2(i) + EPSILON
        val diff = features(i) - mu(i)
        logVerossimilhanca += -0.5 * log(2.0 * Pi * v) - ((diff * diff) / (2.0 * v))
        i += 1
      }

      logPrior + logVerossimilhanca
    }
  }

  	//funçaõ que aplica a função preverIsntancia 
	def predictSequencial(dados: Seq[Ponto], modelo: ModeloNB): Seq[Int] = {
		dados.map(ponto => preverInstancia(ponto.features, modelo))
	}

	//Realiza a predição das classes em paralelo
	def predictParalelo(
		sc: SparkContext,
		dadosRdd: RDD[Ponto],
		modelo: ModeloNB
	): RDD[Int] = {
			val modeloBc = sc.broadcast(modelo)
			dadosRdd.mapPartitions { particao =>
			val modeloLocal = modeloBc.value

			particao.map { ponto =>
			preverInstancia(ponto.features, modeloLocal)
			}
		}
	}

	def calcularAcuraciaPasso2(dados: Seq[Ponto], preditos: Seq[Int]): Double = {
		require(dados.length == preditos.length && dados.nonEmpty)

		val acertos = dados.zip(preditos).foldLeft(0) { case (acc, (ponto, pred)) =>
			if (ponto.label == pred) acc + 1 else acc
		}
		acertos.toDouble / dados.length
	}




}


