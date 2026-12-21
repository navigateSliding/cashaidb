// ai-assisted: log-#11
// why: To eliminate duplicate CRUD code across repositories by creating abstract BaseRepository class

package model

import scalikejdbc.*

/** Shared repository logic for entities with a numeric primary key named `id`.
  *
  * Concrete repositories provide `tableName` and `mapRow`; common
  * operations (countAll / findById / delete) are inherited and must NOT
  * be re-defined in subclasses unless behaviour truly differs.
  *
  * The `mapRow` is declared abstract here so that each concrete
  * repository defines it exactly once — no duplication across the trait
  * and the implementing object.
  */
abstract class BaseRepository[T]:

  /** Table name used by generic SQL. Constructed using standard `s"..."` 
    * interpolation because ScalikeJDBC's `#$` raw interpolation macro 
    * can misbehave in Scala 3.
    */
  protected def tableName: String

  /** Map a result-set row to entity `T`. Implemented once per subclass. */
  protected def mapRow(rs: WrappedResultSet): T

  /** Count all rows in the table. */
  def countAll()(implicit session: DBSession = AutoSession): Int =
    SQL(s"SELECT COUNT(*) AS c FROM $tableName")
      .map(_.int("c"))
      .single
      .apply()
      .getOrElse(0)

  /** Find a single row by primary key `id`. */
  def findById(id: Int)(implicit session: DBSession = AutoSession): Option[T] =
    SQL(s"SELECT * FROM $tableName WHERE id = ?")
      .bind(id)
      .map(mapRow)
      .single
      .apply()

  /** Delete a row by primary key `id`. */
  def delete(id: Int)(implicit session: DBSession = AutoSession): Unit =
    SQL(s"DELETE FROM $tableName WHERE id = ?")
      .bind(id)
      .update
      .apply()

end BaseRepository