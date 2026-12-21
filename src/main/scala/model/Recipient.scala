// ai-assisted: log-#4
// why: Defining Village case class with ScalaFX UI property bindings 

package model

import scalafx.beans.property.{IntegerProperty, StringProperty, BooleanProperty, ObjectProperty}

/** Recipient of cash aid.
  *
  * @param id         auto-generated primary key
  * @param name       full name
  * @param nationalId national identity number
  * @param villageId  FK to villages table
  * @param isEligible whether the recipient is eligible for disbursement
  */
case class Recipient(
    id:         Int,
    name:       String,
    nationalId: String,
    villageId:  Int,
    isEligible: Boolean
):
  // ScalaFX properties for TableView cell-value binding
  val idProperty         = IntegerProperty(id)
  val nameProperty       = StringProperty(name)
  val nationalIdProperty = StringProperty(nationalId)
  val villageIdProperty  = IntegerProperty(villageId)
  val isEligibleProperty = BooleanProperty(isEligible)
end Recipient
