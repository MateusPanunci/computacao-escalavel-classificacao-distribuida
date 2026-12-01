import org.apache.spark.sql.SparkSession

// Teste rápido de ambiente (não faz parte do algoritmo):
// confirma que o Spark sobe em local[k], que o Contrato/IOUtils compilam
// e que os CSVs de Dados/ são lidos corretamente.
object VerificarAmbiente {
  def main(args: Array[String]): Unit = {
    val nucleos = if (args.nonEmpty) args(0) else "*"

    val spark = SparkSession.builder()
      .appName("VerificarAmbiente")
      .master(s"local[$nucleos]")
      .getOrCreate()
    val sc = spark.sparkContext
    sc.setLogLevel("WARN")

    val pontos = IOUtils.carregarPontosCsv("../Dados/dataset_normal.csv", Some(10000))
    val rdd = sc.parallelize(pontos).cache()

    println(s"Spark ${spark.version} | master = ${sc.master} | paralelismo padrão = ${sc.defaultParallelism}")
    println(s"Pontos lidos: ${rdd.count()} | partições: ${rdd.getNumPartitions}")
    println(s"Primeiro ponto: ${pontos.head.features.mkString("[", ", ", "]")} -> label ${pontos.head.label}")

    spark.stop()
  }
}
