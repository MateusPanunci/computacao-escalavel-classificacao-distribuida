// Versão sem Spark: uma única thread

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

    // Classifica cada ponto de teste, via map, usando o modelo treinado
    def predictSequencial(dados: Seq[Ponto], modelo: ModeloRL): Seq[Int] = {
        dados.map(ponto => FuncoesRL.classificar(modelo, ponto.features))
    }
}