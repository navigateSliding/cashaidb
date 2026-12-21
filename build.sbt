val scala3Version = "3.3.4"

// Detect OS for JavaFX native classifier
val osName: String = System.getProperty("os.name") match
  case n if n.startsWith("Linux")   => "linux"
  case n if n.startsWith("Mac")     => "mac"
  case n if n.startsWith("Windows") => "win"
  case other => throw new Exception(s"Unknown platform: $other")

val javaFXVersion = "21.0.5"
val javaFXModules = Seq("base", "controls", "fxml", "graphics")

lazy val root = (project in file("."))
  .settings(
    name         := "CashAidDistribution",
    scalaVersion := scala3Version,

    scalacOptions ++= Seq("-Wunused:all"),

    // ── Dependencies ──────────────────────────────────────────────
    libraryDependencies ++= Seq(
      // ScalaFX
      "org.scalafx"      %% "scalafx"           % "21.0.0-R32",

      // ScalikeJDBC
      "org.scalikejdbc"  %% "scalikejdbc"       % "4.3.5",

      // Apache Derby (embedded)
      "org.apache.derby"  % "derby"             % "10.17.1.0",
      "org.apache.derby"  % "derbytools"        % "10.17.1.0",

      // Logging (required by ScalikeJDBC)
      "ch.qos.logback"    % "logback-classic"   % "1.5.6"
    ),

    // JavaFX platform-specific modules
    libraryDependencies ++= javaFXModules.map { m =>
      ("org.openjfx" % s"javafx-$m" % javaFXVersion).classifier(osName)
    },

    // ── Runtime ───────────────────────────────────────────────────
    fork := true,

    // ── Assembly ──────────────────────────────────────────────────
    assembly / mainClass := Some("MainApp"),

    assembly / assemblyMergeStrategy := {
      case PathList("META-INF", "versions", _*)      => MergeStrategy.first
      case PathList("META-INF", "services", _*)      => MergeStrategy.concat
      case PathList("META-INF", _*)                   => MergeStrategy.discard
      case "module-info.class"                        => MergeStrategy.discard
      case x if x.endsWith(".class")                  => MergeStrategy.first
      case x =>
        val oldStrategy = (assembly / assemblyMergeStrategy).value
        oldStrategy(x)
    }
  )
