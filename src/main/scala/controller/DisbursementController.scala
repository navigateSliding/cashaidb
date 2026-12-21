// ai-assisted: log-#7
// why: Implement DisbursementController for cash-aid disbursement creation and history table management
// ai-assisted: log-#8
// why: Add editing and deleting for PENDING
//      Add search, and cancellation functionality for disbursements
// ai-assisted: log-#9
// why: Implement inline validation error labels and confirmation alerts
// ai-assisted: log-#10
// why: Implement delayed live search with PauseTransition and error handling
// ai-assisted: log-#11
// why: Refactor event handlers to follow ScalaFX idioms and integrate EnterKeyHandler

package controller

import java.time.LocalDate

import javafx.fxml.FXML
import javafx.scene.control.{
  Button, ComboBox, DatePicker, Label, TableCell, TableColumn, TableView, TextField
}

import scalafx.Includes.*
import scalafx.animation.PauseTransition
import scalafx.beans.property.{ObjectProperty, StringProperty}
import scalafx.collections.ObservableBuffer
import scalafx.scene.control.{Alert, Button as SfxButton, ButtonType}
import scalafx.scene.control.Alert.AlertType

import scalafx.util.Duration

import model.{
  Disbursement, DisbursementRepository, DuplicateMonthlyAidException,
  Recipient, RecipientRepository
}

/** Item model for TableView representation combining Disbursement and Recipient Name. */
case class DisbursementItem(
    disbursement: Disbursement,
    recipientName: String
):
  val idProperty            = disbursement.idProperty
  val recipientNameProperty = StringProperty(recipientName)
  val amountProperty        = ObjectProperty[String](f"${disbursement.amount}%.2f")
  val dateProperty          = StringProperty(disbursement.disbursedDate.toString)
  val statusProperty        = disbursement.statusProperty
end DisbursementItem

/** Controller for DisbursementView.fxml.
  *
  * All `@FXML` fields are raw JavaFX types (required by FXMLLoader).
  * Controller logic interacts with them DIRECTLY; `scalafx.Includes.*`
  * implicit conversions wrap them on-the-fly so idiomatic ScalaFX
  * properties, bindings, and event handlers can be used natively.
  */
class DisbursementController:

  // ── FXML-injected fields (raw JavaFX types required by FXMLLoader) ──
  @FXML private var searchField:         TextField                       = _
  @FXML private var searchCategoryCombo: ComboBox[String]                = _

  @FXML private var recipientCombo:      ComboBox[Recipient]             = _
  @FXML private var amountField:         TextField                       = _
  @FXML private var datePicker:          DatePicker                      = _

  @FXML private var recipientErrorLabel: Label                           = _
  @FXML private var amountErrorLabel:    Label                           = _
  @FXML private var dateErrorLabel:      Label                           = _

  @FXML private var addButton:           Button                          = _
  @FXML private var saveButton:          Button                          = _
  @FXML private var deleteButton:        Button                          = _
  @FXML private var clearButton:         Button                          = _

  @FXML private var disbursementTable:   TableView[DisbursementItem]     = _
  @FXML private var idColumn:            TableColumn[DisbursementItem, Int]    = _
  @FXML private var recipientNameColumn: TableColumn[DisbursementItem, String] = _
  @FXML private var amountColumn:        TableColumn[DisbursementItem, String] = _
  @FXML private var dateColumn:          TableColumn[DisbursementItem, String] = _
  @FXML private var statusColumn:        TableColumn[DisbursementItem, String] = _
  @FXML private var actionColumn:        TableColumn[DisbursementItem, String] = _

  // ── Validation StringProperties ────────────────────────────────────
  private val recipientError = StringProperty("")
  private val amountError    = StringProperty("")
  private val dateError      = StringProperty("")

  // ── Data Buffers (ScalaFX observable bindings for TableView) ──────
  private val masterTableData    = ObservableBuffer[DisbursementItem]()
  private val displayedTableData = ObservableBuffer[DisbursementItem]()

  // ── Eligible recipients cache: immutable List held in ObjectProperty ──
  // Private: Preventing external controller from the bypassing validated form flow
  private val eligibleRecipientsProp = ObjectProperty(List.empty[Recipient])
  private def eligibleRecipients: List[Recipient] = eligibleRecipientsProp.value
  private def eligibleRecipients_=(recipients: List[Recipient]): Unit =
    eligibleRecipientsProp.value = recipients

  // ── Debounced search ──────────────────────────────────────────────
  private val searchPause = new PauseTransition(Duration(350))

  @FXML
  def initialize(): Unit =
    // Default date is today
    datePicker.value = LocalDate.now()

    // Bind inline error labels to StringProperties
    if recipientErrorLabel != null then recipientErrorLabel.text <== recipientError
    if amountErrorLabel != null then amountErrorLabel.text <== amountError
    if dateErrorLabel != null then dateErrorLabel.text <== dateError

    // Field listeners for real-time validation
    recipientCombo.value.addListener((_, _, _) => validateRecipient())
    amountField.text.addListener((_, _, _) => validateAmount())
    datePicker.value.addListener((_, _, _) => validateDate())

    // Search category dropdown setup
    searchCategoryCombo.items = ObservableBuffer("Recipient Name", "Status", "Amount")
    searchCategoryCombo.selectionModel.value.selectFirst()
    searchCategoryCombo.value.addListener((_, _, _) =>
      searchPause.stop()
      filterDisbursements(searchField.text.value)
    )

    // Load eligible recipients dropdown
    reloadEligibleRecipients()
    recipientCombo.onShowing = _ => reloadEligibleRecipients()

    // Initial button disable state
    saveButton.disable   = true
    deleteButton.disable = true

    // Table Cell Value Factories
    idColumn.cellValueFactory            = d => ObjectProperty[Int](d.value.idProperty.value)
    recipientNameColumn.cellValueFactory = _.value.recipientNameProperty
    amountColumn.cellValueFactory        = _.value.amountProperty
    dateColumn.cellValueFactory          = _.value.dateProperty
    statusColumn.cellValueFactory        = _.value.statusProperty

    // Custom Cell Factory for Status Column
    val statusFactory: scalafx.scene.control.TableColumn[DisbursementItem, String] => scalafx.scene.control.TableCell[DisbursementItem, String] = { _ =>
      new TableCell[DisbursementItem, String]() {
        override def updateItem(item: String, empty: Boolean): Unit =
          super.updateItem(item, empty)
          if empty || item == null then
            setText(null)
            setStyle("")
          else
            setText(item)
            item match
              case "DISTRIBUTED" =>
                setStyle("-fx-text-fill: #2e7d32; -fx-font-weight: bold;")
              case "PENDING" =>
                setStyle("-fx-text-fill: #e65100; -fx-font-weight: bold;")
              case "CANCELLED" =>
                setStyle("-fx-text-fill: #757575; -fx-font-weight: bold; -fx-font-style: italic;")
              case _ =>
                setStyle("")
      }
    }
    statusColumn.cellFactory = statusFactory

    // Custom Cell Factory for Action Column with Yes/No Alert confirmation
    val actionFactory: scalafx.scene.control.TableColumn[DisbursementItem, String] => scalafx.scene.control.TableCell[DisbursementItem, String] = { _ =>
      new TableCell[DisbursementItem, String]() {
        private def currentDisbursementItem: Option[DisbursementItem] =
          Option(getTableRow).flatMap(tr => Option(tr.getItem))

        // ScalaFX Button using onAction property syntax (NOT setOnAction)
        private val distributeBtn = new SfxButton("Distribute") {
          style = "-fx-background-color: #2e7d32; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand; -fx-font-size: 11px;"
          onAction = handle { handleDistribute() }
        }

        private val cancelBtn = new SfxButton("Cancel Aid") {
          style = "-fx-background-color: #d32f2f; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand; -fx-font-size: 11px;"
          onAction = handle { handleCancelAid() }
        }

        private def handleDistribute(): Unit =
          currentDisbursementItem.foreach { rowItem =>
            if rowItem.disbursement.statusProperty.value == "PENDING" then
              val confirm = new Alert(AlertType.Confirmation) {
                title       = "Confirm Disbursement"
                headerText  = "Mark Disbursement as Distributed"
                contentText = s"Are you sure you want to distribute cash-aid to '${rowItem.recipientName}' for amount $$${rowItem.disbursement.amount}?"
                buttonTypes = Seq(ButtonType.Yes, ButtonType.No)
              }
              confirm.showAndWait() match
                case Some(ButtonType.Yes) =>
                  try
                    val now = DisbursementRepository.markAsDistributed(rowItem.disbursement.id)
                    rowItem.disbursement.statusProperty.value = "DISTRIBUTED"
                    rowItem.disbursement.distributedTimestampProperty.value = Some(now)
                    getTableView.refresh()
                  catch
                    case e: Exception =>
                      showError("Distribution Failed", "Could not mark disbursement as distributed.", e.getMessage)
                case _ => ()
          }

        private def handleCancelAid(): Unit =
          currentDisbursementItem.foreach { rowItem =>
            if rowItem.disbursement.statusProperty.value == "DISTRIBUTED" then
              val confirm = new Alert(AlertType.Confirmation) {
                title       = "Confirm Cancellation"
                headerText  = "Cancel Distributed Aid"
                contentText = s"Are you sure you want to cancel disbursement #${rowItem.disbursement.id} for '${rowItem.recipientName}'?\n" +
                              "This maintains history while marking the aid as CANCELLED."
                buttonTypes = Seq(ButtonType.Yes, ButtonType.No)
              }
              confirm.showAndWait() match
                case Some(ButtonType.Yes) =>
                  try
                    DisbursementRepository.cancel(rowItem.disbursement.id)
                    rowItem.disbursement.statusProperty.value = "CANCELLED"
                    getTableView.refresh()
                  catch
                    case e: Exception =>
                      showError("Cancellation Failed", "Could not cancel disbursement.", e.getMessage)
                case _ => ()
          }

        override def updateItem(item: String, empty: Boolean): Unit =
          super.updateItem(item, empty)
          if empty || getTableRow == null || getTableRow.getItem == null then
            setGraphic(null)
          else
            currentDisbursementItem match
              case Some(ri) =>
                ri.disbursement.statusProperty.value match
                  case "PENDING"     => setGraphic(distributeBtn)
                  case "DISTRIBUTED" => setGraphic(cancelBtn)
                  case _             => setGraphic(null)
              case None =>
                setGraphic(null)
      }
    }
    actionColumn.cellFactory = actionFactory

    // Table selection listener
    disbursementTable.selectionModel.value.selectedItem.addListener { (_, _, selected) =>
      if selected != null then
        populateForm(selected)
        val isPending = selected.disbursement.statusProperty.value == "PENDING"
        saveButton.disable   = !isPending
        deleteButton.disable = !isPending
      else
        clearForm()
        saveButton.disable   = true
        deleteButton.disable = true
    }

    // Debounced live search listener
    searchPause.onFinished = _ => filterDisbursements(searchField.text.value)
    searchField.text.addListener((_, _, _) => searchPause.playFromStart())

    disbursementTable.items = displayedTableData

    // Enter-key handler: add new disbursement, or update the selected row if any
    new EnterKeyHandler[DisbursementItem](
      tableView = disbursementTable,
      onAdd     = () => handleCreateDisbursement(),
      onUpdate  = _ => handleSave()
    ).attach(recipientCombo, amountField, datePicker)

    refreshTable()
  end initialize

  // ── FXML Action Handlers ──────────────────────────────────────────

  @FXML
  def handleCreateDisbursement(): Unit =
    if !validateForm() then return

    val selectedRecipient = recipientCombo.value.value
    val amount            = BigDecimal(amountField.text.value.trim)
    val selectedDate      = datePicker.value.value

    try
      DisbursementRepository.createAtomic(selectedRecipient.id, amount, selectedDate) match
        case Right(_) =>
          clearForm()
          refreshTable()
        case Left(ex: DuplicateMonthlyAidException) =>
          new Alert(AlertType.Warning) {
            title       = "Duplicate Monthly Aid Error"
            headerText  = "Disbursement Rejected"
            contentText = ex.getMessage
          }.showAndWait()
    catch
      case e: Exception =>
        showError("Create Disbursement Failed", "Could not create disbursement.", e.getMessage)
  end handleCreateDisbursement

  @FXML
  def handleSave(): Unit =
    val selected = disbursementTable.selectionModel.value.selectedItem.value
    if selected == null || selected.disbursement.statusProperty.value != "PENDING" then return

    if !validateForm() then return

    val selectedRecipient = recipientCombo.value.value
    val amount            = BigDecimal(amountField.text.value.trim)
    val selectedDate      = datePicker.value.value

    try
      DisbursementRepository.update(selected.disbursement.id, selectedRecipient.id, amount, selectedDate)
      clearForm()
      disbursementTable.selectionModel.value.clearSelection()
      refreshTable()
    catch
      case e: Exception =>
        showError("Update Disbursement Failed", "Could not update disbursement.", e.getMessage)
  end handleSave

  @FXML
  def handleDelete(): Unit =
    val selected = disbursementTable.selectionModel.value.selectedItem.value
    if selected == null || selected.disbursement.statusProperty.value != "PENDING" then return

    val confirm = new Alert(AlertType.Confirmation) {
      title       = "Confirm Delete"
      headerText  = "Delete Pending Disbursement"
      contentText = s"Are you sure you want to delete pending disbursement #${selected.disbursement.id} for '${selected.recipientName}'?"
      buttonTypes = Seq(ButtonType.Yes, ButtonType.No)
    }
    confirm.showAndWait() match

      case Some(ButtonType.Yes) =>
        try
          DisbursementRepository.delete(selected.disbursement.id)
          clearForm()
          disbursementTable.selectionModel.value.clearSelection()
          refreshTable()
        catch
          case e: Exception =>
            showError("Delete Disbursement Failed", "Could not delete disbursement.", e.getMessage)
      case _ => ()

  @FXML
  def handleClear(): Unit =
    clearForm()
    disbursementTable.selectionModel.value.clearSelection()

  // ── Private Helpers ───────────────────────────────────────────────

  private def showError(header: String, content: String, detail: String): Unit =
    new Alert(AlertType.Error) {
      title       = "Error"
      this.headerText  = header
      this.contentText = s"$content\n\nDetails: $detail"
    }.showAndWait()

  private def populateForm(item: DisbursementItem): Unit =
    eligibleRecipients.find(_.id == item.disbursement.recipientId).foreach { r =>
      recipientCombo.selectionModel.value.select(r)
    }
    amountField.text = item.disbursement.amount.toString
    datePicker.value = item.disbursement.disbursedDate
    clearErrorProperties()

  private def reloadEligibleRecipients(): Unit =
    try
      val current = recipientCombo.value.value
      eligibleRecipients = RecipientRepository.findEligible()
      recipientCombo.items = ObservableBuffer.from(eligibleRecipients)
      if current != null then
        eligibleRecipients.find(_.id == current.id).foreach(r => recipientCombo.selectionModel.value.select(r))
    catch
      case e: Exception =>
        showError("Data Load Failed", "Could not load eligible recipients.", e.getMessage)

  private def refreshTable(): Unit =
    try
      masterTableData.clear()
      val list = DisbursementRepository.findAllWithRecipientName()
      list.foreach { (disbursement, recipientName) =>
        masterTableData += DisbursementItem(disbursement, recipientName)
      }
      filterDisbursements(searchField.text.value)
    catch
      case e: Exception =>
        showError("Data Load Failed", "Could not load disbursements.", e.getMessage)

  private def filterDisbursements(query: String): Unit =
    val queryLowerCase = if query == null then "" else query.trim.toLowerCase
    val category = Option(searchCategoryCombo.value.value).getOrElse("Recipient Name")
    displayedTableData.clear()
    if queryLowerCase.isEmpty then
      displayedTableData ++= masterTableData
    else
      displayedTableData ++= masterTableData.filter { item =>
        category match
          case "Recipient Name" => item.recipientName.toLowerCase.contains(queryLowerCase)
          case "Status"         => item.disbursement.status.toLowerCase.contains(queryLowerCase)
          case "Amount"         => item.disbursement.amount.toString.contains(queryLowerCase)
          case _                => item.recipientName.toLowerCase.contains(queryLowerCase)
      }

  private def clearForm(): Unit =
    recipientCombo.selectionModel.value.clearSelection()
    amountField.text = ""
    datePicker.value = LocalDate.now()
    clearErrorProperties()

  private def clearErrorProperties(): Unit =
    recipientError.value = ""
    amountError.value    = ""
    dateError.value      = ""

  private def validateRecipient(): Boolean =
    if recipientCombo.value.value == null then
      recipientError.value = "Please select an eligible recipient."
      false
    else
      recipientError.value = ""
      true

  private def validateAmount(): Boolean =
    val text = amountField.text.value
    if text == null || text.trim.isEmpty then
      amountError.value = "Amount is required."
      false
    else
      try
        val amt = BigDecimal(text.trim)
        if amt < 0 then
          amountError.value = "Amount must be a positive number."
          false
        else
          amountError.value = ""
          true
      catch
        case _: NumberFormatException =>
          amountError.value = "Amount must be a valid number."
          false

  private def validateDate(): Boolean =
    val d = datePicker.value.value
    if d == null then
      dateError.value = "Please select a disbursement date."
      false
    else if d.isBefore(LocalDate.now()) then
      dateError.value = "Disbursement date cannot be in the past."
      false
    else
      dateError.value = ""
      true

  private def validateForm(): Boolean =
    val v1 = validateRecipient()
    val v2 = validateAmount()
    val v3 = validateDate()
    v1 && v2 && v3

end DisbursementController
