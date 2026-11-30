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

	  def calcularAcuraciaSequencial(dados: Seq[Ponto], preditos: Seq[Int]): Double = {
		require(dados.length == preditos.length && dados.nonEmpty)
		val acertos = dados.zip(preditos).count { case (ponto, pred) => ponto.label == pred }
		acertos.toDouble / dados.length
	}


	def calcularAcuraciaParalela(
		sc: SparkContext,
		dadosRdd: RDD[Ponto],
		modelo: ModeloNB
	): Double = {
		val modeloBc = sc.broadcast(modelo)
		try {
		val (acertos, total) = dadosRdd
			.map { ponto =>
			val pred = preverInstancia(ponto.features, modeloBc.value)
			val hit = if (pred == ponto.label) 1L else 0L
			(hit, 1L)
			}
			.reduce { case ((a1, t1), (a2, t2)) => (a1 + a2, t1 + t2) }

		acertos.toDouble / total
		} finally {
		modeloBc.unpersist()
		}
	}


	def main(args: Array[String]): Unit = {
		val caminhoCsv = args(0)
		val limite = Some(args(1).toInt)
		val particoes = args(2).toInt

		val spark = SparkSession.builder()
			.appName("EstudandoSparkScalaNaiveBayes")
			.getOrCreate()

		val sc = spark.sparkContext

		val pontos = IOUtils.carregarPontosCsv(caminhoCsv, limite)
		val (_, teste) = IOUtils.separarTreinoTeste(pontos, 0.8)

		val modeloReferencia = ModeloNB(
			classes = Array(0, 1),
			priors = Map(0 -> 0.5, 1 -> 0.5),
			estatisticas = Map(
			0 -> EstatisticasClasse(0L, Array(-1.5, -1.5, -1.5, -1.5), Array(1.44, 1.44, 1.44, 1.44)),
			1 -> EstatisticasClasse(0L, Array(1.5, 1.5, 1.5, 1.5), Array(1.44, 1.44, 1.44, 1.44))
			)
		)

		val predSeq = predictSequencial(teste, modeloReferencia)
		val accSeq = calcularAcuraciaSequencial(teste, predSeq)

		val testeRdd = sc.parallelize(teste, numSlices = 0)

		val predPar = predictParalelo(sc, testeRdd.repartition(10), modeloReferencia).collect().toSeq

		testeRdd.unpersist()
		val accPar = calcularAcuraciaParalela(sc, testeRdd, modeloReferencia)

		println(f"Amostras de teste: ${teste.length}")
		println(f"Acuracia sequencial: ${(accSeq.toInt / 100) * 100}%.2f%%")
		println(f"Acuracia paralela:   ${(accPar.toInt / 100) * 100}%.2f%%")
		println(s"Predicoes identicas: ${predSeq == predPar}")

		spark.stop()
		println(s"Total no RDD: ${testeRdd.count()}")
	}

}


