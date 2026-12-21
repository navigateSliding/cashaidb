// ai-assisted: log-#4
// why: For village database operations

package model

import scalikejdbc.*

// ai-assisted: log-#11
// why: Extend from BaseRepository to remove duplicate CRUD method
/** Read-only and CRUD operations for the `villages` table.
  *
  * `countAll`, `findById`, and `delete` are inherited from
  * [[BaseRepository]] — no duplicated mapRow methods.
  */
object VillageRepository extends BaseRepository[Village]:

  protected val tableName: String = "villages"

  protected def mapRow(rs: WrappedResultSet): Village =
//
    Village(
      id     = rs.int("id"),
      name   = rs.string("name"),
      region = rs.string("region")
    )

  /** Return all villages ordered by name. */
  def findAll(): List[Village] =
    implicit val session: DBSession = AutoSession
    sql"SELECT * FROM villages ORDER BY name"
      .map(mapRow)
      .list
      .apply()

  // ai-assisted: log-#10
  // why: Add uniqueness validation for village name through findByName query for case-insensitive
  /** Find a village by name (case-insensitive).
    * Used for uniqueness validation.
    */
  def findByName(name: String): Option[Village] =
    implicit val session: DBSession = AutoSession
    sql"SELECT * FROM villages WHERE LOWER(name) = LOWER($name)"
      .map(mapRow)
      .single
      .apply()

  // ai-assisted: log-#6
  // why: Add search query for name or region
  /** Search villages whose name or region matches the query (case-insensitive LIKE). */
  def search(query: String): List[Village] =
    implicit val session: DBSession = AutoSession
    val pattern = s"%${query.toLowerCase}%"
    sql"""
      SELECT * FROM villages
      WHERE LOWER(name)   LIKE $pattern
         OR LOWER(region) LIKE $pattern
      ORDER BY name
    """.map(mapRow).list.apply()

  /** Insert a new village and return the generated id. */
  def insert(v: Village): Int =
    implicit val session: DBSession = AutoSession
    sql"""
      INSERT INTO villages (name, region)
      VALUES (${v.name}, ${v.region})
    """.updateAndReturnGeneratedKey.apply().toInt

  /** Update an existing village by id. */
  def update(v: Village): Unit =
    implicit val session: DBSession = AutoSession
    sql"""
      UPDATE villages
         SET name   = ${v.name},
             region = ${v.region}
       WHERE id = ${v.id}
    """.update.apply()

end VillageRepository