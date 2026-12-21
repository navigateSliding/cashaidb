package model

import scalikejdbc.*

/** Initialises the embedded Derby database, creates tables, and seeds
  * default data. All ScalikeJDBC setup is encapsulated here so that
  * controllers never import `java.sql.*` or `scalikejdbc.*`.
  */
object Database:

  /** Call once at application start-up. */
  def initialize(): Unit =
    //  Connection pool 
    Class.forName("org.apache.derby.jdbc.EmbeddedDriver")
    ConnectionPool.singleton(
      "jdbc:derby:cashaidb;create=true",
      user = "",
      password = ""
    )

    // Implicit session used for DDL
    implicit val session: DBSession = AutoSession

    // DDL 
    // ai-assisted: log-#5
    // why: To safely initialize villages database schema through createTableIfNotExists
    createTableIfNotExists("villages") {
      sql"""
        CREATE TABLE villages (
          id     INT          NOT NULL GENERATED ALWAYS AS IDENTITY (START WITH 1, INCREMENT BY 1),
          name   VARCHAR(100) NOT NULL,
          region VARCHAR(100) NOT NULL,
          CONSTRAINT pk_villages PRIMARY KEY (id)
        )
      """.execute.apply()
    }

    createTableIfNotExists("recipients") {
      sql"""
        CREATE TABLE recipients (
          id          INT          NOT NULL GENERATED ALWAYS AS IDENTITY (START WITH 1, INCREMENT BY 1),
          name        VARCHAR(150) NOT NULL,
          national_id VARCHAR(50)  NOT NULL,
          village_id  INT          NOT NULL,
          is_eligible BOOLEAN      NOT NULL DEFAULT TRUE,
          CONSTRAINT pk_recipients PRIMARY KEY (id),
          CONSTRAINT fk_recipient_village FOREIGN KEY (village_id) REFERENCES villages(id)
        )
      """.execute.apply()
    }

    // ai-assisted: log-#7
    // why: Define disbursements table schema with status and timestamp columns
    createTableIfNotExists("disbursements") {
      sql"""
        CREATE TABLE disbursements (
          id                    INT            NOT NULL GENERATED ALWAYS AS IDENTITY (START WITH 1, INCREMENT BY 1),
          recipient_id          INT            NOT NULL,
          amount                DECIMAL(12, 2) NOT NULL,
          disbursed_date        DATE           NOT NULL,
          status                VARCHAR(20)    NOT NULL DEFAULT 'PENDING',
          distributed_timestamp TIMESTAMP,
          CONSTRAINT pk_disbursements PRIMARY KEY (id),
          CONSTRAINT fk_disbursement_recipient FOREIGN KEY (recipient_id) REFERENCES recipients(id)
        )
      """.execute.apply()
    }
    //
  end initialize

  // ai-assisted: log-#5
  // why: Implement a method createTableIfNotExists that ignore Derby table exists errors
  /** Safely executes a DDL creation statement, ignoring 'table already exists' errors from Derby (SQLState X0Y32). */
  private val TableAlreadyExists = "X0Y32"

  private def createTableIfNotExists(tableName: String)(ddl: => Unit): Unit =
    try ddl
    catch
      case e: java.sql.SQLException if e.getSQLState == TableAlreadyExists || e.getMessage.contains("already exists") =>
        ()
  end createTableIfNotExists

  /** Graceful Derby shutdown — call on application exit. */
  def shutdown(): Unit =
    try
      java.sql.DriverManager.getConnection("jdbc:derby:;shutdown=true")
    catch
      // Derby ALWAYS throws SQLException on clean shutdown (SQLState "XJ015")
      case _: java.sql.SQLException => ()
  end shutdown

end Database
