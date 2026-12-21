// ai-assisted: log-#4
// why: Deine Village case class with ScalaFX UI property bindings

package model

import scalafx.beans.property.{IntegerProperty, StringProperty}

/** A village / location where recipients reside.
  *
  * @param id     auto-generated primary key
  * @param name   village name
  * @param region administrative region
  */
case class Village(
    id:     Int,
    name:   String,
    region: String
):
  val idProperty     = IntegerProperty(id)
  val nameProperty   = StringProperty(name)
  val regionProperty = StringProperty(region)

  /** Display string used by ComboBox / toString. */
  override def toString: String = name
end Village
