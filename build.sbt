
name := "jms-testkit"

organization := "io.github.sullis"

scalaVersion := "2.12.21"

crossScalaVersions := Seq(scalaVersion.value, "2.11.12", "2.13.18", "3.7.3")

scalacOptions ++= {
      CrossVersion.partialVersion(scalaVersion.value) match {
        case Some((3, _)) =>
          Seq("-source:3.0-migration", "-explain", "-explain-types")
        case _ =>
          Nil
      }
    }

javacOptions ++= Seq("-source", "17", "-target", "17")

parallelExecution := true

// run tests in a fresh JVM so embedded Artemis brokers never accumulate in the sbt server
Test / fork := true

val artemisVersion = "2.58.0"

libraryDependencies ++= Seq(
  "org.apache.artemis" % "artemis-server"     % artemisVersion,
  "org.apache.artemis" % "artemis-jms-client" % artemisVersion,
  "org.scalatest" %% "scalatest" % "3.2.20" % Test,
  "org.testng" % "testng" % "7.13.0" % Test,
  "com.google.guava" % "guava" % "33.7.2-jre" % Test,
  "ch.qos.logback" % "logback-classic" % "1.5.34" % Test,
  "ch.qos.logback" % "logback-core" % "1.5.34" % Test
)


Test / publishArtifact := false

pomIncludeRepository := { _ => false }

licenses := Seq("APL2" -> uri("http://www.apache.org/licenses/LICENSE-2.0.txt"))

homepage := Some(uri("https://github.com/sullis/jms-testkit"))

pomExtra := (
  <developers>
    <developer>
      <id>sullis</id>
      <name>Sean C. Sullivan</name>
      <url>https://github.com/sullis</url>
    </developer>
  </developers>
)
