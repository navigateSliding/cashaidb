// ai-assisted: log-#4
// why: To create an entry point that manages embedded database initialization and primary stage setup

import javafx.fxml.FXMLLoader
import javafx.scene.layout.BorderPane

import scalafx.Includes.*
import scalafx.application.JFXApp3
import scalafx.scene.Scene

import model.Database

/** Application entry point.
  * Initialises the embedded database, loads the shell FXML,
  * and displays the primary stage.
  */
object MainApp extends JFXApp3:

  override def start(): Unit =
    // Initialise the embedded Derby database + tables
    Database.initialize()

    // Load the shell layout
    val loader = new FXMLLoader(getClass.getResource("/view/RootLayout.fxml"))
    val rootPane: BorderPane = loader.load[BorderPane]()

    stage = new JFXApp3.PrimaryStage {
      title = "Cash-Aid Distribution System"
      minWidth  = 900
      minHeight = 600
      scene = new Scene(rootPane)
    }

    // Graceful shutdown
    stage.onCloseRequest = _ => Database.shutdown()
  end start

end MainApp
