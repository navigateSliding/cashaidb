// ai-assisted: log-#4
// why: Implement RecipientRepository for recipient database operations using ScalikeJDBC.

package model

import scalikejdbc.*

// ai-assisted: log #11
// why: Extend BaseRepository to remove duplicate methods
/** CRUD operations for the `recipients` table.
  * All SQL uses ScalikeJDBC's `sql"..."` interpolator.
  *
  * `countAll`, `findById`, and `delete` are inherited from
  * [[BaseRepository]] — no duplicated mapRow methods.
  */
object RecipientRepository extends BaseRepository[Recipient]:

  protected val tableName: String = "recipients"

  protected def mapRow(rs: WrappedResultSet): Recipient =
//
    Recipient(
      id         = rs.int("id"),
      name       = rs.string("name"),
      nationalId = rs.string("national_id"),
      villageId  = rs.int("village_id"),
      isEligible = rs.boolean("is_eligible")
    )

  /** Return every recipient. */
  def findAll(): List[Recipient] =
    implicit val session: DBSession = AutoSession
    sql"SELECT * FROM recipients ORDER BY id"
      .map(mapRow)
      .list
      .apply()

  // ai-assisted: log-#7
  // why: Add query that retrieves eligible recipients for disbursement
  /** Return all eligible recipients (is_eligible = true). */
  def findEligible(): List[Recipient] =
    implicit val session: DBSession = AutoSession
    sql"SELECT * FROM recipients WHERE is_eligible = true ORDER BY name"
      .map(mapRow)
      .list
      .apply()

  // ai-assisted: log-#6
  // why: Add query to populate recipients in village detail view
  /** Find all recipients belonging to a specific village. */
  def findByVillageId(villageId: Int): List[Recipient] =
    implicit val session: DBSession = AutoSession
    sql"SELECT * FROM recipients WHERE village_id = $villageId ORDER BY id"
      .map(mapRow)
      .list
      .apply()

  // ai-assisted: log-#10
  // why: Add query for national ID uniqueness verification
  /** Find a recipient by national ID (exact match).
    * Used for uniqueness validation.
    */
  def findByNationalId(nationalId: String): Option[Recipient] =
    implicit val session: DBSession = AutoSession
    sql"SELECT * FROM recipients WHERE national_id = $nationalId"
      .map(mapRow)
      .single
      .apply()

  /** Search recipients whose name, national_id, or village name
    * matches the query (case-insensitive LIKE).
    */
  def search(query: String): List[Recipient] =
    implicit val session: DBSession = AutoSession
    val pattern = s"%${query.toLowerCase}%"
    sql"""
      SELECT r.* FROM recipients r
        LEFT JOIN villages v ON r.village_id = v.id
      WHERE LOWER(r.name)        LIKE $pattern
         OR LOWER(r.national_id) LIKE $pattern
         OR LOWER(v.name)        LIKE $pattern
      ORDER BY r.id
    """.map(mapRow).list.apply()

  /** Insert a new recipient and return the generated id. */
  def insert(r: Recipient): Int =
    implicit val session: DBSession = AutoSession
    sql"""
      INSERT INTO recipients (name, national_id, village_id, is_eligible)
      VALUES (${r.name}, ${r.nationalId}, ${r.villageId}, ${r.isEligible})
    """.updateAndReturnGeneratedKey.apply().toInt

  /** Update an existing recipient by id. */
  def update(r: Recipient): Unit =
    implicit val session: DBSession = AutoSession
    sql"""
      UPDATE recipients
         SET name        = ${r.name},
             national_id = ${r.nationalId},
             village_id  = ${r.villageId},
             is_eligible = ${r.isEligible}
       WHERE id = ${r.id}
    """.update.apply()

  // ai-assisted: log-#9
  // why: Add query for dashboard aggregate statistics.
  /** Count eligible recipients (is_eligible = true). */
  def countEligible(): Int =
    implicit val session: DBSession = AutoSession
    sql"SELECT COUNT(*) AS c FROM recipients WHERE is_eligible = true"
      .map(_.int("c"))
      .single
      .apply()
      .getOrElse(0)
  //

end RecipientRepository