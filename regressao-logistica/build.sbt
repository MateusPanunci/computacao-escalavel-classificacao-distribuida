// Projeto sbt da Regressão Logística paralela (base: Materiais Referência/AulaSparkDemo.zip)
name := "regressao-logistica-paralela"

version := "0.1"

scalaVersion := "2.12.18"

libraryDependencies ++= Seq(
  "org.apache.spark" %% "spark-sql" % "3.5.0",
  "org.slf4j" % "slf4j-simple" % "2.0.9"
)

// Contrato.scala e IOUtils.scala ficam em io-e-contrato/ (compartilhados com a outra dupla)
// e são compilados junto com src/main/scala sem precisar mover os arquivos.
Compile / unmanagedSourceDirectories += baseDirectory.value / ".." / "io-e-contrato"

// Roda o Spark numa JVM separada: evita conflito de classloader com o sbt
// e permite passar memória fixa e as flags exigidas pelo Java 17/21.
run / fork := true
run / connectInput := true
run / baseDirectory := baseDirectory.value
// Se houver OpenJDK 21 instalado (ex.: quando o padrão do sistema é JDK 25),
// usa o JDK 21 automaticamente no fork da execução para compatibilidade com o Spark 3.5.0.
run / javaHome := {
  val jdk21 = file("/usr/lib/jvm/java-1.21.0-openjdk-amd64")
  if (jdk21.exists()) Some(jdk21) else None
}
// Saída do programa direto no terminal (sem o prefixo [info]/[error] do sbt).
run / outputStrategy := Some(StdoutOutput)
javaOptions ++= Seq(
  "-Xms2g",
  "-Xmx2g",
  "-Djava.security.manager=allow",
  // Só avisos e erros do Spark no log (o padrão INFO polui a saída).
  "-Dorg.slf4j.simpleLogger.defaultLogLevel=warn",
  // No Windows o Hadoop reclama da falta de HADOOP_HOME/winutils; é inofensivo
  // porque não gravamos arquivos via Hadoop, então o aviso é silenciado.
  "-Dorg.slf4j.simpleLogger.log.org.apache.hadoop.util.Shell=error",
  "-Dorg.slf4j.simpleLogger.log.org.apache.hadoop.util.NativeCodeLoader=error",
  "-Dfile.encoding=UTF-8",
  "-Dsun.stdout.encoding=UTF-8",
  "--add-opens=java.base/java.lang=ALL-UNNAMED",
  "--add-opens=java.base/java.lang.invoke=ALL-UNNAMED",
  "--add-opens=java.base/java.io=ALL-UNNAMED",
  "--add-opens=java.base/java.net=ALL-UNNAMED",
  "--add-opens=java.base/java.nio=ALL-UNNAMED",
  "--add-opens=java.base/java.util=ALL-UNNAMED",
  "--add-opens=java.base/java.util.concurrent=ALL-UNNAMED",
  "--add-opens=java.base/sun.nio.ch=ALL-UNNAMED",
  "--add-opens=java.base/sun.nio.cs=ALL-UNNAMED",
  "--add-opens=java.base/sun.security.action=ALL-UNNAMED",
  "--add-opens=java.base/sun.util.calendar=ALL-UNNAMED"
)
