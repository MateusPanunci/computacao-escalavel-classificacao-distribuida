// Immplementação completa do fit paralelizado

import org.apache.spark.SparkContext
import org.apache.spark.rdd.RDD

//Mesma ideia da class Somas do NB: resultado parcial
case class Gradiente(
    pesos: Array[Double],
    intercepto: Double
) extends Serializable

object RegressaoLogisticaFit {
    val ITERACOES = 100
    val TAXA_APRENDIZADO = 0.1

    def gradienteDaParticao(
        particao: Iterator[Ponto],
        modelo: ModeloRL,
        numFeatures: Int
    ): Gradiente = {
        val somaPesos = new Array[Double](numFeatures)
        var somaIntercepto = 0.0

        particao.foreach { ponto =>
            val erro = FuncoesRL.probabilidade(modelo, ponto.features) - ponto.label

            var i = 0
            while(i<numFeatures) {
                somaPesos(i) += erro * ponto.features(i)
                i += 1
            }
            
            somaIntercepto += erro        
        }

        Gradiente(somaPesos, somaIntercepto)
    }

    //Reduce usa para combinar o resultado das partições
    def somar(a: Gradiente, b: Gradiente): Gradiente = {
        Gradiente(
            a.pesos.zip(b.pesos).map { case (x, y) => x + y },
            a.intercepto + b.intercepto
        )
    }

    //Atualiza os pesos -> novo = antigo - taxa * (gradiente/n)
    def atualizar(modelo: ModeloRL, gradiente: Gradiente, n: Double): ModeloRL = {
        val novosPesos = modelo.pesos.zip(gradiente.pesos).map { case (peso, grad) =>
            peso - TAXA_APRENDIZADO * (grad / n)
        }
        val novoIntercepto = modelo.intercepto - TAXA_APRENDIZADO*(gradiente.intercepto/n)
        ModeloRL(novosPesos, novoIntercepto)
    }

    //Treino completo e paralelizado
    def fitParalelo(sc: SparkContext, treinoRDD: RDD[Ponto]): ModeloRL = {
        val n = treinoRDD.count().toDouble
        val numFeatures = treinoRDD.first().features.length

        //Começa no chute (tudo zerado)
        var modelo = FuncoesRL.zerado(numFeatures)

        for(_ <- 1 to ITERACOES){
            //Broadcast: cada partição le memoria local, sem precisar buscar ponto a ponto
            //Aqui funciona pois o modelo é pequeno
            val modeloBC = sc.broadcast(modelo)

            //MapReduce
            val gradiente = treinoRDD.mapPartitions { particao =>
                Iterator.single(gradienteDaParticao(particao, modeloBC.value, numFeatures))
            }
            .reduce(somar)

            //Libera memória dos executors
            modeloBC.unpersist()

            //Atualiza ops pesos no Driver
            modelo = atualizar(modelo, gradiente, n)
        }

        modelo
    }

}