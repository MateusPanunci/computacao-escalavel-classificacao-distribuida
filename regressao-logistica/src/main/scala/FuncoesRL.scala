// Ferramentas que o fit e o predict tem em comum. O ModeloRL está edfinido no Contrato.scala

object FuncoesRL {

    //Modelo de partida do treino. Pesos zerados e intercepto zerado também
    def zerado(numFeatures: Int): ModeloRL =
        ModeloRL(Array.fill(numFeatures)(0.0), 0.0)
    
    //Usado em [?], faz produto escalar de dois vetores por posição e já soma tudo
    def produtoEscalar(a: Array[Double], b: Array[Double]): Double = {
        var soma = 0.0
        var i = 0

        while(i<a.length) {
            soma += a(i) * b(i)
            i +=1
        }
        soma
    }

    //Func. sigmoid (transforma tudo entre probabilidade, entre 0 e 1)
    def sigmoide(z: Double): Double = {
        if (z >= 0) 1.0 / (1.0 + math.exp(-z))
        else {
            //Para não estourar os nodes: é a mesma conta, mas mais segura p/ números muito negativos
            val ez = math.exp(z)
            ez / (1.0 + ez)
        }
    }

    //Prob: ProdutoEscalar depois sigmoid: entrega prob. prevista e compara com classe real
    def probabilidade(modelo: ModeloRL, features: Array[Double]): Double = {
        sigmoide(produtoEscalar(modelo.pesos, features) + modelo.intercepto)
    }

    //Usado pela predict. Classe OU é 0 OU é 1
    def classificar(modelo: ModeloRL, features: Array[Double]): Int = {
        if(probabilidade(modelo, features) >= 0.5) 1 else 0
    }
}