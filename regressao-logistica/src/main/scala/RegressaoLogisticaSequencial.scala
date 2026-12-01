// Versão sem Spark: uma única thread
// Predict a ser implementado.

object RegressaoLogisticaSequencial {
    
    def fitSequencial(treino: Seq[Ponto]): ModeloRL = {
        val n = treino.length.toDouble
        val numFeatures = treino.head.features.length

        var modelo = FuncoesRL.zerado(numFeatures)

        for(_ <- 1 to RegressaoLogisticaFit.ITERACOES) {
            val gradiente = RegressaoLogisticaFit.gradienteDaParticao(treino.iterator, modelo, numFeatures)
            modelo = RegressaoLogisticaFit.atualizar(modelo, gradiente, n)
        }
        modelo
    }

    //TODO: classificar cada ponto com o def classificar do FuncoesRL.scala
    def predictSequencial(dados: Seq[Ponto], modelo: ModeloRL): Seq[Int] = ???
}