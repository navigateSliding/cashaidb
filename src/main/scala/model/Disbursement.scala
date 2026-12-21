// ai-assisted: log-#4
// why: To create Disbursement case class
// ai-assisted: log-#7
// why: Adding status and timestamp fields to Disbursement entity model

package model

import java.time.{LocalDate, LocalDateTime}
import scalafx.beans.property.{IntegerProperty, ObjectProperty, StringProperty}

/** A single cash-aid disbursement.
  *
  * @param id                   auto-generated primary key
  * @param recipientId          FK to recipients table
  * @param amount               money disbursed
  * @param disbursedDate        date of disbursement
  * @param status               PENDING or DISTRIBUTED
  * @param distributedTimestamp timestamp when status updated to DISTRIBUTED
  */
case class Disbursement(
    id:                   Int,
    recipientId:          Int,
    amount:               BigDecimal,
    disbursedDate:        LocalDate,
    status:               String = "PENDING",
    distributedTimestamp: Option[LocalDateTime] = None
):
  val idProperty                   = IntegerProperty(id)
  val recipientIdProperty          = IntegerProperty(recipientId)
  val amountProperty               = ObjectProperty[BigDecimal](amount)
  val disbursedDateProperty        = ObjectProperty[LocalDate](disbursedDate)
  val statusProperty               = StringProperty(status)
  val distributedTimestampProperty = ObjectProperty[Option[LocalDateTime]](distributedTimestamp)
end Disbursement
