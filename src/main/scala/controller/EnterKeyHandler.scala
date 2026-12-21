// ai-assisted: log-#11
// why: Reusable Enter key press handler for form creation or updating across tabs

package controller

import javafx.scene.Node
import javafx.scene.input.{KeyCode, KeyEvent}

import scalafx.Includes.*
import scalafx.scene.control.TableView

/** Reusable handler that converts Enter-key presses on registered input nodes
  * into either an "add" or "update" action depending on whether a row is
  * currently selected in the associated `tableView`.
  *
  * - If no row is selected → `onAdd()` is invoked (create new entity).
  * - If a row is selected  → `onUpdate(selectedItem)` is invoked (update existing).
  *
  * Designed to be instantiated once per CRUD controller and `attach`ed to
  * the relevant input nodes (TextFields, ComboBoxes, CheckBoxes,
  * DatePickers, etc.) to provide "press Enter to submit" semantics.
  *
  * Honours prior `consume()` calls: if an input node's internal handler has
  * already consumed the Enter event (e.g. ComboBox popup selection), this
  * handler will not trigger.
  */
class EnterKeyHandler[T](
  tableView: TableView[T],
  onAdd: () => Unit,
  onUpdate: T => Unit
):

  /** Register one or more input nodes for Enter-key handling. */
  def attach(nodes: Node*): Unit =
    nodes.foreach { node =>
      node.addEventHandler(KeyEvent.KEY_PRESSED, (e: KeyEvent) =>
        if e.getCode == KeyCode.ENTER && !e.isConsumed then
          e.consume()
          val selected = tableView.selectionModel.value.selectedItem.value
          if selected == null then onAdd()
          else onUpdate(selected)
      )
    }
end EnterKeyHandler