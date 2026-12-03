// Implementação da predição paralela e cálculo de acurácia
import org.apache.spark.SparkContext
import org.apache.spark.rdd.RDD

object RegressaoLogisticaPredict {

    // Classifica os pontos em paralelo usando broadcast do modelo (sem shuffle)
    def predictParalelo(
        sc: SparkContext,
        dados: RDD[Ponto],
        modelo: ModeloRL
    ): RDD[Int] = {
        val modeloBC = sc.broadcast(modelo)
        
        // Fala para cada partição pegar cada ponto de dados dela e aplicar a função classificar vinda de FuncoesRL.scala 
        dados.mapPartitions { particao =>
            val modeloLocal = modeloBC.value
            particao.map(ponto => FuncoesRL.classificar(modeloLocal, ponto.features))
        }
    }

    // Calcula a acurácia da RL sequencial 
    def calcularAcuraciaSequencial(dados: Seq[Ponto], predicoes: Seq[Int]): Double = {
        require(dados.length == predicoes.length && dados.nonEmpty)
        val acertos = dados.zip(predicoes).count { case (ponto, pred) => ponto.label == pred }

        acertos.toDouble / dados.length
    }

    // Calcula acurácia em paralelo agregando (acertos, total) por partição
    def calcularAcuraciaParalela(
        sc: SparkContext,
        dados: RDD[Ponto],
        modelo: ModeloRL
    ): Double = {
        val modeloBC = sc.broadcast(modelo)

        try {
            val (acertos, total) = dados.mapPartitions { particao =>
                val modeloLocal = modeloBC.value
                var acertosLocais = 0L
                var totalLocal = 0L

                // Para cada partição, soma em acertosLocais se acertar o rótulo e acrescenta 1 no contador totalLocal 
                particao.foreach { ponto =>
                    if (FuncoesRL.classificar(modeloLocal, ponto.features) == ponto.label) {
                        acertosLocais += 1L
                    }
                    totalLocal += 1L
                }

                Iterator.single((acertosLocais, totalLocal)) // Retorno do MapPartitions precisa ser do tipo Iterator
            }.reduce { case ((a1, t1), (a2, t2)) => (a1 + a2, t1 + t2) }

            acertos.toDouble / total

        } finally {
            modeloBC.unpersist() // Libera o modelo da memória dos executores 
        }
    }
}
