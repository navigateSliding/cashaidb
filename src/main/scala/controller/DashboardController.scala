// ai-assisted: log-#9
// why: Implement DashboardController for calculating and displaying live KPI summary metrics
// ai-assisted: log-#11
// why: Refactor controller logic to follow ScalaFX idioms

package controller

import javafx.fxml.FXML
import javafx.scene.control.Label

import scalafx.Includes.*
import scalafx.scene.control.Alert
import scalafx.scene.control.Alert.AlertType

import model.{DisbursementRepository, RecipientRepository, VillageRepository}

/** Controller for dashboard.fxml.
  * Displays 5 key performance indicator (KPI) summary cards.
  *
  * `@FXML` fields are raw JavaFX types (required by FXMLLoader); they are
  * interacted with directly so that `scalafx.Includes.*` implicit
  * conversions wrap them on-the-fly for ScalaFX idiomatic access.
  */
class DashboardController:

  @FXML private var totalRecipientsLabel:      Label = _
  @FXML private var eligibleRecipientsLabel:   Label = _
  @FXML private var totalVillagesLabel:        Label = _
  @FXML private var totalDisbursedLabel:       Label = _
  @FXML private var pendingDisbursementsLabel: Label = _

  @FXML
  def initialize(): Unit =
    refreshData()

  // ai-assisted: log-#10
  // why: Add try/catch and ScalaFX error alert dialogs instead of crashing
  /** Fetches aggregate KPI metrics from repositories and updates the dashboard UI labels.
    * All DB operations wrapped in try/catch to prevent app crash.
    */
  def refreshData(): Unit =
    try
      val totalRecipients    = RecipientRepository.countAll()
      val eligibleRecipients = RecipientRepository.countEligible()
      val totalVillages      = VillageRepository.countAll()
      val totalDisbursed     = DisbursementRepository.totalDisbursedAmount()
      val pendingCount       = DisbursementRepository.countPending()

      if totalRecipientsLabel != null then
        totalRecipientsLabel.text = totalRecipients.toString
      if eligibleRecipientsLabel != null then
        eligibleRecipientsLabel.text = eligibleRecipients.toString
      if totalVillagesLabel != null then
        totalVillagesLabel.text = totalVillages.toString
      if totalDisbursedLabel != null then
        totalDisbursedLabel.text = f"$$$totalDisbursed%,.2f"
      if pendingDisbursementsLabel != null then
        pendingDisbursementsLabel.text = pendingCount.toString
    catch
      case e: Exception =>
        new Alert(AlertType.Error) {
          title       = "Dashboard Error"
          headerText  = "Could Not Load Dashboard Data"
          contentText = s"An error occurred while fetching KPI metrics.\n\nDetails: ${e.getMessage}"
        }.showAndWait()
  end refreshData

end DashboardController