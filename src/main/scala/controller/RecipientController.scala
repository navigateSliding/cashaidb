// ai-assisted: log-#4
// why: Implement RecipientController for managing recipient CRUD operations and search filtering
// ai-assisted: log-#9
// why: To implement inline error validation and delete confirmation alerts
// ai-assisted: log-#10
// why: Add delayed search, category filtering dropdown, and national ID uniqueness check
// ai-assisted: log-#11
// why: Refactor event handlers to follow ScalaFX idioms and integrate EnterKeyHandler.

package controller

import javafx.fxml.FXML
import javafx.scene.control.{
  Button, CheckBox, ComboBox, Label, TableColumn, TableView, TextField
}

import scalafx.Includes.*
import scalafx.animation.PauseTransition
import scalafx.beans.property.{ObjectProperty, StringProperty}
import scalafx.collections.ObservableBuffer
import scalafx.scene.control.Alert
import scalafx.scene.control.Alert.AlertType
import scalafx.scene.control.ButtonType
import scalafx.util.Duration

import model.{Recipient, RecipientRepository, Village, VillageRepository}

/** Controller for RecipientView.fxml.
  *
  * All `@FXML` fields are raw JavaFX types (required by FXMLLoader).
  * Controller logic interacts with them DIRECTLY; `scalafx.Includes.*`
  * implicit conversions wrap them on-the-fly so idiomatic ScalaFX
  * properties, bindings, and event handlers can be used natively.
  */
class RecipientController:

  // ── FXML-injected fields (raw JavaFX types required by FXMLLoader) ──
  @FXML private var searchField:          TextField           = _
  @FXML private var searchCategoryCombo:  ComboBox[String]    = _

  @FXML private var recipientTable:       TableView[Recipient]            = _
  @FXML private var idColumn:             TableColumn[Recipient, Int]     = _
  @FXML private var nameColumn:           TableColumn[Recipient, String]  = _
  @FXML private var nationalIdColumn:     TableColumn[Recipient, String]  = _
  @FXML private var villageColumn:        TableColumn[Recipient, String]  = _
  @FXML private var eligibleColumn:       TableColumn[Recipient, String]  = _

  @FXML private var nameField:            TextField         = _
  @FXML private var nationalIdField:      TextField         = _
  @FXML private var villageCombo:         ComboBox[Village] = _
  @FXML private var eligibleCheck:        CheckBox          = _

  @FXML private var nameErrorLabel:       Label             = _
  @FXML private var nationalIdErrorLabel: Label             = _
  @FXML private var villageErrorLabel:    Label             = _

  @FXML private var addButton:            Button            = _
  @FXML private var saveButton:           Button            = _
  @FXML private var deleteButton:         Button            = _
  @FXML private var clearButton:          Button            = _

  // ── Validation StringProperties ────────────────────────────────────
  private val nameError       = StringProperty("")
  private val nationalIdError = StringProperty("")
  private val villageError    = StringProperty("")

  // ── Observable buffers for TableView ──────────────────────────────
  private val masterData    = ObservableBuffer[Recipient]()
  private val displayedData = ObservableBuffer[Recipient]()

  // ── Villages cache: immutable List held in ObjectProperty ─────────
  private val villagesProp = ObjectProperty(List.empty[Village])
  private def villages: List[Village] = villagesProp.value
  private def villages_=(vs: List[Village]): Unit = villagesProp.value = vs

  // ── Debounced search ──────────────────────────────────────────────
  private val searchPause = new PauseTransition(Duration(350))

  @FXML
  def initialize(): Unit =
    // ai-assisted: log-#6
    // why: Bind error labels and lookup villages for recipient view integration
    // Bind inline error labels to StringProperties
    if nameErrorLabel != null then nameErrorLabel.text <== nameError
    if nationalIdErrorLabel != null then nationalIdErrorLabel.text <== nationalIdError
    if villageErrorLabel != null then villageErrorLabel.text <== villageError

    // Real-time validation listeners (ScalaFX property accessors)
    nameField.text.addListener((_, _, _) => validateName())
    nationalIdField.text.addListener((_, _, _) => validateNationalId())
    villageCombo.value.addListener((_, _, _) => validateVillage())

    // Load village lookup data & attach onShowing handler for live refresh
    reloadVillages()
    villageCombo.onShowing = _ => reloadVillages()

    // Search category dropdown
    searchCategoryCombo.items = ObservableBuffer("Name", "National ID", "Village")
    searchCategoryCombo.selectionModel.value.selectFirst()
    searchCategoryCombo.value.addListener((_, _, _) =>

      searchPause.stop()
      filterRecipients(searchField.text.value)
    )

    // Cell value factories (ScalaFX style)
    idColumn.cellValueFactory         = d => ObjectProperty[Int](d.value.id)
    nameColumn.cellValueFactory       = _.value.nameProperty
    nationalIdColumn.cellValueFactory = _.value.nationalIdProperty

    villageColumn.cellValueFactory = { d =>
      val vName = villages.find(_.id == d.value.villageId).map(_.name).getOrElse("Unknown")

      StringProperty(vName)
    }
    eligibleColumn.cellValueFactory = d =>
      StringProperty(if d.value.isEligible then "Yes" else "No")

    // Table selection → form binding (ScalaFX property accessor)
    recipientTable.selectionModel.value.selectedItem.addListener { (_, _, selected) =>
      if selected != null then populateForm(selected)

    }

    // Disable Save / Delete until a row is selected (ScalaFX binding)
    saveButton.disable   <== recipientTable.selectionModel.value.selectedItem.isNull
    deleteButton.disable <== recipientTable.selectionModel.value.selectedItem.isNull

    // Debounced live search
    searchPause.onFinished = _ => filterRecipients(searchField.text.value)
    searchField.text.addListener((_, _, _) => searchPause.playFromStart())

    recipientTable.items = displayedData

    // Enter-key handler: add new recipient, or update the selected row if any
    new EnterKeyHandler[Recipient](
      tableView = recipientTable,
      onAdd     = () => handleAdd(),
      onUpdate  = _ => handleSave()
    ).attach(nameField, nationalIdField, villageCombo, eligibleCheck)

    refreshTable()
  end initialize

  // ── FXML action handlers ──────────────────────────────────────────

  @FXML
  def handleAdd(): Unit =
    if !validateForm(isNewRecipient = true) then return

    val newRecipient = Recipient(
      id         = 0, // DB generates
      name       = nameField.text.value.trim,
      nationalId = nationalIdField.text.value.trim,
      villageId  = villageCombo.value.value.id,
      isEligible = eligibleCheck.selected.value
    )
    try
      RecipientRepository.insert(newRecipient)
      clearForm()
      refreshTable()
    catch
      case e: Exception =>
        showError("Add Recipient Failed", "Could not add recipient.", e.getMessage)
  end handleAdd

  @FXML
  def handleSave(): Unit =
    val selected = recipientTable.selectionModel.value.selectedItem.value
    if selected == null then return
    if !validateForm(isNewRecipient = false, editingId = Some(selected.id)) then return

    val updated = Recipient(
      id         = selected.id,
      name       = nameField.text.value.trim,
      nationalId = nationalIdField.text.value.trim,
      villageId  = villageCombo.value.value.id,
      isEligible = eligibleCheck.selected.value
    )
    try
      RecipientRepository.update(updated)
      clearForm()
      recipientTable.selectionModel.value.clearSelection()
      refreshTable()
    catch
      case e: Exception =>
        showError("Update Recipient Failed", "Could not update recipient.", e.getMessage)
  end handleSave

  @FXML
  def handleDelete(): Unit =
    val selected = recipientTable.selectionModel.value.selectedItem.value
    if selected == null then return

    val confirm = new Alert(AlertType.Confirmation) {
      title       = "Confirm Delete"
      headerText  = "Delete Recipient"
      contentText = s"Are you sure you want to delete '${selected.name}'?"
      buttonTypes = Seq(ButtonType.Yes, ButtonType.No)
    }
    confirm.showAndWait() match

      case Some(ButtonType.Yes) =>
        try
          RecipientRepository.delete(selected.id)
          clearForm()
          refreshTable()
        catch
          case e: Exception =>
            showError("Delete Recipient Failed", "Could not delete recipient.", e.getMessage)
      case _ => ()

  @FXML
  def handleClear(): Unit =
    clearForm()
    recipientTable.selectionModel.value.clearSelection()

  // ── Private helpers ───────────────────────────────────────────────

  private def showError(header: String, content: String, detail: String): Unit =
    new Alert(AlertType.Error) {
      title       = "Error"
      this.headerText  = header
      this.contentText = s"$content\n\nDetails: $detail"
    }.showAndWait()

  // ai-assisted: log-#6
  // why: Add method for reloading village lookup dropdown from repository
  /** Reload villages from DB to keep dropdown up-to-date. */
  private def reloadVillages(): Unit =
    try
      val currentSelection = villageCombo.value.value
      villages = VillageRepository.findAll()
      villageCombo.items = ObservableBuffer.from(villages)
      if currentSelection != null then
        villages.find(_.id == currentSelection.id).foreach(v => villageCombo.selectionModel.value.select(v))
    catch
      case e: Exception =>
        showError("Data Load Failed", "Could not load villages.", e.getMessage)

  private def refreshTable(): Unit =
    try
      masterData.clear()
      masterData ++= RecipientRepository.findAll()
      filterRecipients(searchField.text.value)
    catch
      case e: Exception =>
        showError("Data Load Failed", "Could not load recipients.", e.getMessage)

  private def filterRecipients(query: String): Unit =
    val queryLowerCase = if query == null then "" else query.trim.toLowerCase
    val category = Option(searchCategoryCombo.value.value).getOrElse("Name")
    displayedData.clear()
    if queryLowerCase.isEmpty then
      displayedData ++= masterData
    else
      displayedData ++= masterData.filter { r =>
        category match
          case "Name"        => r.name.toLowerCase.contains(queryLowerCase)
          case "National ID" => r.nationalId.toLowerCase.contains(queryLowerCase)
          case "Village"     =>
            val vName = villages.find(_.id == r.villageId).map(_.name).getOrElse("")
            vName.toLowerCase.contains(queryLowerCase)
          case _ => r.name.toLowerCase.contains(queryLowerCase)
      }

  private def populateForm(r: Recipient): Unit =
    nameField.text         = r.name
    nationalIdField.text   = r.nationalId
    eligibleCheck.selected = r.isEligible
    villages.find(_.id == r.villageId).foreach { v =>
      villageCombo.selectionModel.value.select(v)
    }
    clearErrorProperties()

  private def clearForm(): Unit =
    nameField.text         = ""
    nationalIdField.text   = ""
    villageCombo.selectionModel.value.clearSelection()
    eligibleCheck.selected = true
    clearErrorProperties()

  private def clearErrorProperties(): Unit =
    nameError.value       = ""
    nationalIdError.value = ""
    villageError.value    = ""

  private def validateName(): Boolean =
    val text = nameField.text.value
    if text == null || text.trim.isEmpty then
      nameError.value = "Name cannot be blank."
      false
    else
      nameError.value = ""
      true

  private def validateNationalId(): Boolean =
    val text = nationalIdField.text.value
    if text == null || text.trim.isEmpty then
      nationalIdError.value = "National ID cannot be blank."
      false
    else if !text.trim.matches("^[A-Za-z0-9\\-]+$") then
      nationalIdError.value = "National ID must contain valid characters (letters, numbers, hyphen)."
      false
    else
      nationalIdError.value = ""
      true

  private def validateVillage(): Boolean =
    if villageCombo.value.value == null then
      villageError.value = "Please select a village."
      false
    else
      villageError.value = ""
      true

  /** Check national ID uniqueness against DB.
    * For new recipients, any match is a duplicate.
    * For edits, a match with a different id is a duplicate.
    */
  private def checkNationalIdUnique(isNewRecipient: Boolean, editingId: Option[Int]): Boolean =
    val nid = nationalIdField.text.value.trim
    try
      RecipientRepository.findByNationalId(nid) match
        case Some(_) if isNewRecipient =>
          nationalIdError.value = "A recipient with this National ID already exists."
          false
        case Some(existing) if !isNewRecipient && editingId.exists(_ != existing.id) =>
          nationalIdError.value = "A recipient with this National ID already exists."
          false
        case _ =>
          nationalIdError.value = ""
          true
    catch
      case e: Exception =>
        showError("Validation Failed", "Could not validate National ID uniqueness.", e.getMessage)
        false

  private def validateForm(isNewRecipient: Boolean = true, editingId: Option[Int] = None): Boolean =
    val v1 = validateName()
    val v2 = validateNationalId()
    val v3 = validateVillage()
    val v4 = if v2 then checkNationalIdUnique(isNewRecipient, editingId) else false
    v1 && v2 && v3 && v4

end RecipientController