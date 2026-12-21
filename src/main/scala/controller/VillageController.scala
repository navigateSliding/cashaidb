// ai-assisted: log-#6
// why: Implement VillageController for village CRUD, search, and reactive recipient list
// ai-assisted: log-#9
// why: Implement inline field error validation and delete confirmation alerts
// ai-assisted: log-#10
// why: Add delayed live search, dropdown categories, and case-insensitive village name uniqueness check
// ai-assisted: log-#11
// why: Refactor event handlers to follow ScalaFX idioms and integrate EnterKeyHandler

package controller

import javafx.fxml.FXML
import javafx.scene.control.{
  Button, ComboBox, Label, TableColumn, TableView, TextField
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

/** Controller for VillageView.fxml.
  *
  * All `@FXML` fields are raw JavaFX types (required by FXMLLoader).
  * Controller logic interacts with them DIRECTLY; `scalafx.Includes.*`
  * implicit conversions wrap them on-the-fly so idiomatic ScalaFX
  * properties, bindings, and event handlers can be used natively.
  */
class VillageController:

  // ── FXML-injected fields (raw JavaFX types required by FXMLLoader) ──
  @FXML private var searchField:           TextField           = _
  @FXML private var searchCategoryCombo:   ComboBox[String]    = _

  @FXML private var villageTable:          TableView[Village]           = _
  @FXML private var idColumn:              TableColumn[Village, Int]    = _
  @FXML private var nameColumn:            TableColumn[Village, String] = _
  @FXML private var regionColumn:          TableColumn[Village, String] = _

  @FXML private var nameField:             TextField = _
  @FXML private var regionField:           TextField = _

  @FXML private var nameErrorLabel:        Label     = _
  @FXML private var regionErrorLabel:      Label     = _

  @FXML private var addButton:             Button    = _
  @FXML private var saveButton:            Button    = _
  @FXML private var deleteButton:          Button    = _
  @FXML private var clearButton:           Button    = _

  @FXML private var recipientsHeaderLabel: Label     = _

  @FXML private var recipientTable:        TableView[Recipient]           = _
  @FXML private var recIdColumn:           TableColumn[Recipient, Int]    = _
  @FXML private var recNameColumn:         TableColumn[Recipient, String] = _
  @FXML private var recNationalIdColumn:   TableColumn[Recipient, String] = _
  @FXML private var recEligibleColumn:     TableColumn[Recipient, String] = _

  // ── Validation StringProperties ────────────────────────────────────
  private val nameError   = StringProperty("")
  private val regionError = StringProperty("")

  // ── Observable buffers ────────────────────────────────────────────
  private val masterVillageData    = ObservableBuffer[Village]()
  private val displayedVillageData = ObservableBuffer[Village]()
  private val recipientData        = ObservableBuffer[Recipient]()

  // ── Debounced search ──────────────────────────────────────────────
  private val searchPause = new PauseTransition(Duration(350))

  @FXML
  def initialize(): Unit =

    if nameErrorLabel != null then nameErrorLabel.text <== nameError
    if regionErrorLabel != null then regionErrorLabel.text <== regionError

    nameField.text.addListener((_, _, _) => validateName())
    regionField.text.addListener((_, _, _) => validateRegion())
    searchCategoryCombo.items = ObservableBuffer("Name", "Region")
    searchCategoryCombo.selectionModel.value.selectFirst()
    searchCategoryCombo.value.addListener((_, _, _) =>
      searchPause.stop()
      filterVillages(searchField.text.value)
    )

    // Upper TableView Cell Value Factories
    idColumn.cellValueFactory     = d => ObjectProperty[Int](d.value.id)
    nameColumn.cellValueFactory   = _.value.nameProperty
    regionColumn.cellValueFactory = _.value.regionProperty

    // Lower TableView Cell Value Factories
    recIdColumn.cellValueFactory         = d => ObjectProperty[Int](d.value.id)
    recNameColumn.cellValueFactory       = _.value.nameProperty
    recNationalIdColumn.cellValueFactory = _.value.nationalIdProperty
    recEligibleColumn.cellValueFactory = d =>
      StringProperty(if d.value.isEligible then "Yes" else "No")

    villageTable.items   = displayedVillageData
    recipientTable.items = recipientData

    // Reactive selection listener
    villageTable.selectionModel.value.selectedItem.addListener { (_, _, selectedVillage) =>
      if selectedVillage != null then
        populateForm(selectedVillage)
        loadRecipientsForVillage(selectedVillage)
      else
        clearForm()
        clearRecipientsTable()
    }

    // Disable Save / Delete until a village is selected
    saveButton.disable   <== villageTable.selectionModel.value.selectedItem.isNull
    deleteButton.disable <== villageTable.selectionModel.value.selectedItem.isNull

    // Debounced live search
    searchPause.onFinished = _ => filterVillages(searchField.text.value)
    searchField.text.addListener((_, _, _) => searchPause.playFromStart())

    // Enter-key handler: add new village, or update the selected row if any
    new EnterKeyHandler[Village](
      tableView = villageTable,
      onAdd     = () => handleAdd(),
      onUpdate  = _ => handleSave()
    ).attach(nameField, regionField)

    refreshTable()
  end initialize

  // ── FXML Action Handlers ──────────────────────────────────────────

  @FXML
  def handleAdd(): Unit =
    if !validateForm(isNewVillage = true) then return

    val newVillage = Village(
      id     = 0, // DB generates
      name   = nameField.text.value.trim,
      region = regionField.text.value.trim
    )
    try
      VillageRepository.insert(newVillage)
      clearForm()
      refreshTable()
    catch
      case e: Exception =>
        showError("Add Village Failed", "Could not add village.", e.getMessage)
  end handleAdd

  @FXML
  def handleSave(): Unit =
    val selected = villageTable.selectionModel.value.selectedItem.value
    if selected == null then return
    if !validateForm(isNewVillage = false, editingId = Some(selected.id)) then return

    val updated = Village(
      id     = selected.id,
      name   = nameField.text.value.trim,
      region = regionField.text.value.trim
    )
    try
      VillageRepository.update(updated)
      clearForm()
      refreshTable()
    catch
      case e: Exception =>
        showError("Update Village Failed", "Could not update village.", e.getMessage)
  end handleSave

  @FXML
  def handleDelete(): Unit =
    val selected = villageTable.selectionModel.value.selectedItem.value
    if selected == null then return

    try
      // Check if recipients are linked to this village
      val existingRecipients = RecipientRepository.findByVillageId(selected.id)
      if existingRecipients.nonEmpty then
        new Alert(AlertType.Warning) {
          title       = "Cannot Delete Village"
          headerText  = "Registered Recipients Found"
          contentText = s"Village '${selected.name}' has ${existingRecipients.size} registered recipient(s).\n" +
                        "Please reassign or remove recipients before deleting this village."
        }.showAndWait()
        return
      end if

      val confirm = new Alert(AlertType.Confirmation) {
        title       = "Confirm Delete"
        headerText  = "Delete Village"
        contentText = s"Are you sure you want to delete village '${selected.name}'?"
        buttonTypes = Seq(ButtonType.Yes, ButtonType.No)
      }
      confirm.showAndWait() match
        case Some(ButtonType.Yes) =>
          VillageRepository.delete(selected.id)
          clearForm()
          refreshTable()
        case _ => ()
    catch
      case e: Exception =>
        showError("Delete Village Failed", "Could not delete village.", e.getMessage)
  end handleDelete

  @FXML
  def handleClear(): Unit =
    clearForm()
    villageTable.selectionModel.value.clearSelection()

  // ── Private Helpers ───────────────────────────────────────────────

  private def showError(header: String, content: String, detail: String): Unit =
    new Alert(AlertType.Error) {
      title       = "Error"
      this.headerText  = header
      this.contentText = s"$content\n\nDetails: $detail"
    }.showAndWait()

  private def refreshTable(): Unit =
    try
      masterVillageData.clear()
      masterVillageData ++= VillageRepository.findAll()
      filterVillages(searchField.text.value)
    catch
      case e: Exception =>
        showError("Data Load Failed", "Could not load villages.", e.getMessage)

  private def filterVillages(query: String): Unit =
    val queryLowerCase = if query == null then "" else query.trim.toLowerCase
    val category = Option(searchCategoryCombo.value.value).getOrElse("Name")
    displayedVillageData.clear()
    if queryLowerCase.isEmpty then
      displayedVillageData ++= masterVillageData
    else
      displayedVillageData ++= masterVillageData.filter { v =>
        category match
          case "Name"   => v.name.toLowerCase.contains(queryLowerCase)
          case "Region" => v.region.toLowerCase.contains(queryLowerCase)
          case _        => v.name.toLowerCase.contains(queryLowerCase)
      }

  private def populateForm(v: Village): Unit =
    nameField.text   = v.name
    regionField.text = v.region
    clearErrorProperties()

  private def clearForm(): Unit =
    nameField.text   = ""
    regionField.text = ""
    clearErrorProperties()

  private def clearErrorProperties(): Unit =
    nameError.value   = ""
    regionError.value = ""

  private def loadRecipientsForVillage(v: Village): Unit =
    try
      recipientsHeaderLabel.text = s"Registered Recipients in ${v.name} (Region: ${v.region})"
      recipientData.clear()
      recipientData ++= RecipientRepository.findByVillageId(v.id)
    catch
      case e: Exception =>
        showError("Data Load Failed", "Could not load recipients for village.", e.getMessage)

  private def clearRecipientsTable(): Unit =
    recipientsHeaderLabel.text = "Registered Recipients in Selected Village (Select a village above)"
    recipientData.clear()

  private def validateName(): Boolean =
    val text = nameField.text.value
    if text == null || text.trim.isEmpty then
      nameError.value = "Village name cannot be blank."
      false
    else
      nameError.value = ""
      true

  private def validateRegion(): Boolean =
    val text = regionField.text.value
    if text == null || text.trim.isEmpty then
      regionError.value = "Region cannot be blank."
      false
    else
      regionError.value = ""
      true

  /** Check village name uniqueness against DB (case-insensitive).
    * For new villages, any match is a duplicate.
    * For edits, a match with a different id is a duplicate.
    */
  private def checkVillageNameUnique(isNewVillage: Boolean, editingId: Option[Int]): Boolean =
    val name = nameField.text.value.trim
    try
      VillageRepository.findByName(name) match
        case Some(_) if isNewVillage =>
          nameError.value = "A village with this name already exists."
          false
        case Some(existing) if !isNewVillage && editingId.exists(_ != existing.id) =>
          nameError.value = "A village with this name already exists."
          false
        case _ =>
          nameError.value = ""
          true
    catch
      case e: Exception =>
        showError("Validation Failed", "Could not validate village name uniqueness.", e.getMessage)
        false

  private def validateForm(isNewVillage: Boolean = true, editingId: Option[Int] = None): Boolean =
    val v1 = validateName()
    val v2 = validateRegion()
    val v3 = if v1 then checkVillageNameUnique(isNewVillage, editingId) else false
    v1 && v2 && v3

end VillageController