// ai-assisted: log-#4
// why: Implement root layout shell controller that manages navigation menu and lazy-load
// ai-assisted: log-#10
// why: Handle tab loading exceptions gracefully with ScalaFX error alerts

package controller

import javafx.fxml.{FXML, FXMLLoader}
import javafx.scene.control.{MenuBar, MenuItem, Tab, TabPane}
import javafx.scene.layout.AnchorPane

import scalafx.Includes.*
import scalafx.application.Platform
import scalafx.beans.property.ObjectProperty
import scalafx.scene.control.Alert
import scalafx.scene.control.Alert.AlertType

/** Controller for the shell layout (RootLayout.fxml).
  * Manages the menu bar and lazy-loads tab content.
  *
  * `@FXML` fields are raw JavaFX types (required by FXMLLoader); they are
  * interacted with directly so that `scalafx.Includes.*` implicit
  * conversions wrap them on-the-fly for ScalaFX idiomatic access.
  */
class RootController:

  // FXML-injected fields (JavaFX types, as required by FXMLLoader)
  @FXML private var menuBar:          MenuBar  = _
  @FXML private var closeMenuItem:    MenuItem = _
  @FXML private var aboutMenuItem:    MenuItem = _
  @FXML private var tabPane:          TabPane  = _
  @FXML private var recipientsTab:    Tab      = _
  @FXML private var villagesTab:      Tab      = _
  @FXML private var disbursementsTab: Tab      = _
  @FXML private var dashboardTab:     Tab      = _

  // ai-assisted: log-#9
  // why: Store DashboardController reference in ObjectProperty for live KPI updates
  // Dashboard controller reference held in ObjectProperty (ScalaFX binding)
  private val dashboardControllerProp = ObjectProperty(Option.empty[DashboardController])
  private def dashboardControllerOpt: Option[DashboardController] = dashboardControllerProp.value
  private def dashboardControllerOpt_=(c: Option[DashboardController]): Unit =
    dashboardControllerProp.value = c

  /** Called automatically by FXMLLoader after injection. */
  @FXML
  def initialize(): Unit =
    // Load the Recipients tab content eagerly (it's the default tab)
    loadTabContent(recipientsTab, "/view/RecipientView.fxml")

    // Lazy-load other tabs when first selected & refresh dashboard on selection
    tabPane.selectionModel.value.selectedItem.addListener { (_, _, newTab) =>
      if newTab != null then
        newTab match
          case t if t == villagesTab && t.content.value == null =>
            // ai-assisted: log-#6
            // why: lazy-load Villages tab view on selection
            loadTabContent(t, "/view/VillageView.fxml")
          case t if t == disbursementsTab && t.content.value == null =>
            // ai-assisted: log-#7
            // why: lazy-load Disbursements tab view on selection
            loadTabContent(t, "/view/DisbursementView.fxml")
          // ai-assisted: log-#9
          // why: Trigger dashboard metric refresh on selection
          case t if t == dashboardTab =>
            if t.content.value == null then
              loadDashboardTab(t)
            else
              dashboardControllerOpt.foreach(_.refreshData())
          case _ => () // already loaded
    }
  end initialize

  // Menu handlers

  @FXML
  def handleClose(): Unit =
    Platform.exit()

  @FXML
  def handleAbout(): Unit =
    new Alert(AlertType.Information) {
      title       = "About Cash-Aid Distribution System"
      headerText  = "Cash-Aid Distribution System v1.0"
      contentText = "A system for managing cash-aid distribution to eligible recipients.\n\n" +
                    "Built with Scala 3, ScalaFX, and DerbyDB."
    }.showAndWait()

  // Helpers

  /** Load an FXML file and set its root as the tab's content.
    * Wrapped in try/catch to prevent app crash on FXML loading errors.
    */
  private def loadTabContent(tab: Tab, fxmlPath: String): Unit =
    try
      val loader = new FXMLLoader(getClass.getResource(fxmlPath))
      val pane: AnchorPane = loader.load[AnchorPane]()
      tab.content = pane
    catch
      case e: Exception =>
        new Alert(AlertType.Error) {
          title       = "Tab Load Error"
          headerText  = s"Could Not Load Tab"
          contentText = s"Failed to load view from: $fxmlPath\n\nDetails: ${e.getMessage}"
        }.showAndWait()

  // ai-assisted: log-#9
  // why: Implement loadDashboardTab helper for initializing dashboard view
  /** Load dashboard FXML and store controller instance for live KPI refresh.
    * Wrapped in try/catch to prevent app crash on FXML loading errors.
    */
  private def loadDashboardTab(tab: Tab): Unit =
    try
      val loader = new FXMLLoader(getClass.getResource("/view/dashboard.fxml"))
      val pane: AnchorPane = loader.load[AnchorPane]()
      tab.content = pane
      val ctrl = loader.getController[DashboardController]()
      dashboardControllerOpt = Option(ctrl)
      if ctrl != null then ctrl.refreshData()
    catch
      case e: Exception =>
        new Alert(AlertType.Error) {
          title       = "Dashboard Load Error"
          headerText  = "Could Not Load Dashboard"
          contentText = s"Failed to load dashboard view.\n\nDetails: ${e.getMessage}"
        }.showAndWait()

end RootController