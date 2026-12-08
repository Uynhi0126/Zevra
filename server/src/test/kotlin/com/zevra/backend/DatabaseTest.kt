package com.zevra.backend

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.sql.DriverManager
import java.sql.SQLException

class DatabaseTest {

    @Test
    fun `flyway V1 migration creates schema and enforces foreign keys`(@TempDir tempDir: Path) {
        val dbFile = tempDir.resolve("unit_test.db").toAbsolutePath()
        val url = "jdbc:sqlite:$dbFile"

        val result = Flyway.configure()
            .dataSource(url, null, null)
            .locations("classpath:db/migration")
            .load()
            .migrate()

        assertEquals(1, result.migrationsExecuted)

        DriverManager.getConnection(url).use { c ->
            c.createStatement().use { s ->
                s.execute("PRAGMA foreign_keys = ON")
                s.executeQuery("SELECT count(*) FROM categories").use {
                    it.next()
                    assertEquals(8, it.getInt(1))
                }
                s.executeQuery("PRAGMA integrity_check").use {
                    it.next()
                    assertEquals("ok", it.getString(1))
                }
                assertThrows(SQLException::class.java) {
                    s.execute("INSERT INTO favorites(customer_id, business_id) VALUES(999, 999)")
                }
            }
        }
    }
}
