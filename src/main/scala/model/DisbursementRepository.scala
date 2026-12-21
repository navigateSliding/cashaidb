// ai-assisted: log-#7
// why: For recipient database operations using ScalikeJDBC

package model

import java.time.{LocalDate, LocalDateTime}
import scalikejdbc.*

class DuplicateMonthlyAidException(message: String) extends Exception(message)

// ai-assisted: log-#11
// why: Extend BaseRepository to eliminate duplicate CRUD method
/** Repository handling all database operations for disbursements.
  *
  * Inherits `countAll` and `findById` from [[BaseRepository]].
  * Overrides `delete` to additionally require status = 'PENDING'.
  * All SQL uses ScalikeJDBC's `sql"..."` interpolator.
  */
object DisbursementRepository extends BaseRepository[Disbursement]:

  protected val tableName: String = "disbursements"

  protected def mapRow(rs: WrappedResultSet): Disbursement =
//
    Disbursement(
      id                   = rs.int("id"),
      recipientId          = rs.int("recipient_id"),
      amount               = rs.bigDecimal("amount"),
      disbursedDate        = rs.localDate("disbursed_date"),
      status               = rs.string("status"),
      distributedTimestamp = rs.localDateTimeOpt("distributed_timestamp")
    )

  /** Return all disbursements joined with recipient names. */
  def findAllWithRecipientName(): List[(Disbursement, String)] =
    implicit val session: DBSession = AutoSession
    sql"""
      SELECT d.*, r.name AS recipient_name
      FROM disbursements d
      JOIN recipients r ON d.recipient_id = r.id
      ORDER BY d.id DESC
    """.map { rs =>
      (mapRow(rs), rs.string("recipient_name"))
    }.list.apply()

  /** Atomic creation of a disbursement wrapped in a single DB.localTx block.
    *
    * Steps:
    * (a) SELECT COUNT(*) FROM disbursements WHERE recipient_id = ? AND status = 'DISTRIBUTED' AND disbursed_date within the same month
    * (b) if count > 0 throw DuplicateMonthlyAidException
    * (c) INSERT INTO disbursements (recipient_id, amount, disbursed_date, status) VALUES (?, ?, ?, 'PENDING')
    */
  def createAtomic(recipientId: Int, amount: BigDecimal, disbursedDate: LocalDate): Either[DuplicateMonthlyAidException, Disbursement] =
    DB.localTx { implicit session =>
      val startOfMonth = disbursedDate.withDayOfMonth(1)
      val endOfMonth   = disbursedDate.withDayOfMonth(disbursedDate.lengthOfMonth())

      val count = sql"""
        SELECT COUNT(*) AS c
        FROM disbursements
        WHERE recipient_id = $recipientId
          AND status = 'DISTRIBUTED'
          AND disbursed_date >= $startOfMonth
          AND disbursed_date <= $endOfMonth
      """.map(_.int("c")).single.apply().getOrElse(0)

      if count > 0 then
        Left(DuplicateMonthlyAidException(
          s"Recipient (ID $recipientId) has ALREADY received distributed cash aid for this month."
        ))
      else
        val newId = sql"""
          INSERT INTO disbursements (recipient_id, amount, disbursed_date, status)
          VALUES ($recipientId, $amount, $disbursedDate, 'PENDING')
        """.updateAndReturnGeneratedKey.apply().toInt

        Right(Disbursement(
          id = newId,
          recipientId = recipientId,
          amount = amount,
          disbursedDate = disbursedDate,
          status = "PENDING",
          distributedTimestamp = None
        ))
    }

  // ai-assisted: log-#8
  // why: Implement update, cancel, and search methods for disbursements
  /** Update a PENDING disbursement. */
  def update(id: Int, recipientId: Int, amount: BigDecimal, disbursedDate: LocalDate): Unit =
    implicit val session: DBSession = AutoSession
    sql"""
      UPDATE disbursements
         SET recipient_id   = $recipientId,
             amount         = $amount,
             disbursed_date = $disbursedDate
       WHERE id = $id AND status = 'PENDING'
    """.update.apply()

  // ai-assisted: log-#11
  // why: Override delete method to enforce pending status guard
  /** Delete a PENDING disbursement only — overrides BaseRepository.delete
    * to enforce the status guard.
    */
  override def delete(id: Int)(implicit session: DBSession = AutoSession): Unit =
    sql"DELETE FROM disbursements WHERE id = $id AND status = 'PENDING'".update.apply()

  /** Mark a DISTRIBUTED disbursement as CANCELLED to preserve history. */
  def cancel(id: Int): Unit =
    implicit val session: DBSession = AutoSession
    sql"UPDATE disbursements SET status = 'CANCELLED' WHERE id = $id".update.apply()

  /** Search disbursements by recipient name or status. */
  def search(query: String): List[(Disbursement, String)] =
    implicit val session: DBSession = AutoSession
    val pattern = s"%${query.toLowerCase}%"
    sql"""
      SELECT d.*, r.name AS recipient_name
      FROM disbursements d
      JOIN recipients r ON d.recipient_id = r.id
      WHERE LOWER(r.name)              LIKE $pattern
         OR LOWER(d.status)            LIKE $pattern
      ORDER BY d.id DESC
    """.map { rs =>
      (mapRow(rs), rs.string("recipient_name"))
    }.list.apply()
  // 

  /** Update status of a disbursement to 'DISTRIBUTED' and set distributed_timestamp to NOW. */
  def markAsDistributed(id: Int): LocalDateTime =
    implicit val session: DBSession = AutoSession
    val now = LocalDateTime.now()
    sql"""
      UPDATE disbursements
         SET status = 'DISTRIBUTED',
             distributed_timestamp = $now
       WHERE id = $id
    """.update.apply()
    now

  // ai-assisted: log-#9
  // Add aggregate SQL queries for dashboard (totalDisbursedAmount and countPending)
  /** Sum of amount for all disbursements with status = 'DISTRIBUTED'. */
  def totalDisbursedAmount(): BigDecimal =
    implicit val session: DBSession = AutoSession
    sql"SELECT SUM(amount) AS s FROM disbursements WHERE status = 'DISTRIBUTED'"
      .map(rs => Option(rs.bigDecimal("s")))
      .single
      .apply()
      .flatten
      .map(BigDecimal(_))
      .getOrElse(BigDecimal(0))

  /** Count disbursements with status = 'PENDING'. */
  def countPending(): Int =
    implicit val session: DBSession = AutoSession
    sql"SELECT COUNT(*) AS c FROM disbursements WHERE status = 'PENDING'"
      .map(_.int("c"))
      .single
      .apply()
      .getOrElse(0)
  // 

end DisbursementRepository