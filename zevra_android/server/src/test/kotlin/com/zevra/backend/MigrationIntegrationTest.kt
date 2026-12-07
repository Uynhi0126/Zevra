package com.zevra.backend

import com.zaxxer.hikari.HikariDataSource
import com.zevra.backend.config.DatabaseConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.boot.SpringApplication
import org.springframework.boot.WebApplicationType
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.UncategorizedSQLException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import javax.sql.DataSource

class MigrationIntegrationTest {

    private fun startContext(
        dbPath: Path,
        extraArgs: Map<String, String> = emptyMap()
    ): org.springframework.context.ConfigurableApplicationContext {
        val props = mapOf(
            "zevra.database.path" to dbPath.toString(),
            "spring.main.banner-mode" to "off",
            "zevra.jwt.secret" to "AAECAwQFBgcICQoLDA0ODxAREhMUFBUWFxgZGhscHR4=",
            "zevra.jwt.issuer" to "zevra-test",
            "zevra.jwt.audience" to "zevra-api-test"
        ) + extraArgs
        val cliArgs = props.entries.map { (k, v) -> "--$k=$v" }.toTypedArray()
        return SpringApplication(Application::class.java).apply {
            webApplicationType = WebApplicationType.NONE
        }.run(*cliArgs)
    }

    @Test
    fun `fresh database creates directory with spaces, runs V1 schema, enforces SQLite pragmas and rolls back transactions`(
        @TempDir tempDir: Path
    ) {
        val dbPath = tempDir.resolve("dir with spaces/nested/zevra.db")

        startContext(dbPath).use { ctx ->
            assertTrue(Files.exists(dbPath))

            // Verify no JPA bean; Spring Security is configured explicitly for Phase 02C
            assertTrue(ctx.beanDefinitionNames.none { it.contains("entityManagerFactory", ignoreCase = true) })
            assertTrue(ctx.containsBean("springSecurityFilterChain"))

            val dataSource = ctx.getBean(DataSource::class.java)
            val jdbc = ctx.getBean(JdbcTemplate::class.java)
            val txManager = ctx.getBean(PlatformTransactionManager::class.java)

            // Verify exact 17 business tables, 14 explicit indexes, 32 triggers, 8 categories
            val tables = jdbc.queryForList(
                "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name <> 'flyway_schema_history'",
                String::class.java
            ).toSet()
            assertEquals(DatabaseConfig.EXPECTED_TABLES, tables)

            val indexes = jdbc.queryForList(
                "SELECT name FROM sqlite_master WHERE type='index' AND name NOT LIKE 'sqlite_autoindex_%' AND tbl_name <> 'flyway_schema_history'",
                String::class.java
            ).toSet()
            assertEquals(DatabaseConfig.EXPECTED_INDEXES, indexes)

            val triggers = jdbc.queryForList(
                "SELECT name FROM sqlite_master WHERE type='trigger'",
                String::class.java
            ).toSet()
            assertEquals(DatabaseConfig.EXPECTED_TRIGGERS, triggers)

            val categories = jdbc.queryForList("SELECT domain, name FROM categories").map {
                it["domain"].toString() to it["name"].toString()
            }.toSet()
            assertEquals(DatabaseConfig.EXPECTED_CATEGORIES, categories)

            assertEquals("ok", jdbc.queryForObject("PRAGMA integrity_check", String::class.java))
            assertTrue(jdbc.queryForList("PRAGMA foreign_key_check").isEmpty())

            // Verify PRAGMAs on DataSource connection & after pool eviction
            assertEquals(1, jdbc.queryForObject("PRAGMA foreign_keys", Int::class.java))
            assertEquals(5000, jdbc.queryForObject("PRAGMA busy_timeout", Int::class.java))
            assertEquals("wal", jdbc.queryForObject("PRAGMA journal_mode", String::class.java)?.lowercase())

            if (dataSource is HikariDataSource) {
                dataSource.hikariPoolMXBean?.softEvictConnections()
            }
            dataSource.connection.use { conn ->
                conn.createStatement().use { st ->
                    st.executeQuery("PRAGMA foreign_keys").use { rs ->
                        assertTrue(rs.next())
                        assertEquals(1, rs.getInt(1))
                    }
                    st.executeQuery("PRAGMA busy_timeout").use { rs ->
                        assertTrue(rs.next())
                        assertEquals(5000, rs.getInt(1))
                    }
                }
            }

            // Foreign key violation rejected
            val foreignKeyViolation = assertThrows(UncategorizedSQLException::class.java) {
                jdbc.update("INSERT INTO favorites(customer_id, business_id) VALUES (9999, 9999)")
            }
            assertEquals(19, foreignKeyViolation.sqlException?.errorCode)
            assertTrue(foreignKeyViolation.sqlException?.message?.contains("SQLITE_CONSTRAINT_FOREIGNKEY") == true)

            // Transaction rollback works cleanly
            val txTemplate = TransactionTemplate(txManager)
            assertThrows(IllegalStateException::class.java) {
                txTemplate.execute {
                    jdbc.update(
                        "INSERT INTO users(email, password_hash, role, full_name) VALUES ('rollback@zevra.vn', 'h', 'CUSTOMER', 'Rollback')"
                    )
                    error("Force rollback")
                }
            }
            assertEquals(
                0,
                jdbc.queryForObject("SELECT count(*) FROM users WHERE email='rollback@zevra.vn'", Int::class.java)
            )
        }
    }

    @Test
    fun `OSM demo seed is disabled by default`(@TempDir tempDir: Path) {
        startContext(tempDir.resolve("seed-disabled.db")).use { ctx ->
            val jdbc = ctx.getBean(JdbcTemplate::class.java)
            assertEquals(
                0,
                jdbc.queryForObject("SELECT COUNT(*) FROM businesses WHERE data_source='OSM'", Int::class.java)
            )
            assertEquals(
                0,
                jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email='provider.osm@zevra.vn'", Int::class.java)
            )
        }
    }

    @Test
    fun `OSM demo seed imports real places and remains idempotent when explicitly enabled`(@TempDir tempDir: Path) {
        val dbPath = tempDir.resolve("osm-demo.db")
        val expectedIds = setOf(
            "node/7597735069", "node/10227814809", "node/12656679155", "node/5485796271",
            "node/6661696424", "node/6709438259", "node/6649571858", "node/10797131961",
            "node/1407135685", "node/1198177163", "node/1770193906", "node/423736651",
            "node/441120287", "node/721788307", "node/729406487", "node/4076169309"
        )
        val missingWardIds = setOf(
            "node/6649571858", "node/10797131961", "node/1407135685",
            "node/1198177163", "node/1770193906", "node/441120287"
        )

        startContext(dbPath).use { ctx ->
            val jdbc = ctx.getBean(JdbcTemplate::class.java)
            jdbc.update(
                """INSERT INTO users(email, password_hash, role, status, full_name)
                   VALUES ('provider.osm@zevra.vn', 'hash', 'PROVIDER', 'ACTIVE', 'OSM Demo Provider')"""
            )
            val providerId = jdbc.queryForObject(
                "SELECT id FROM users WHERE email='provider.osm@zevra.vn'",
                Long::class.java
            )!!
            jdbc.update(
                """INSERT INTO businesses(provider_id, category_id, name, status, is_demo, data_source, external_place_id)
                   VALUES (?, 1, 'Existing OSM draft', 'DRAFT', 1, 'OSM', 'node/7597735069')""",
                providerId
            )
        }

        repeat(2) {
            startContext(dbPath, mapOf("zevra.seed.osm-demo.enabled" to "true")).use { ctx ->
                val jdbc = ctx.getBean(JdbcTemplate::class.java)
                val rows = jdbc.queryForList(
                    """SELECT b.external_place_id, b.name, b.address_detail, b.latitude, b.longitude,
                              b.status, b.is_active, b.is_demo, b.data_source, b.phone_number,
                              b.ward_name, b.avatar_url, b.description, b.provider_id, c.domain
                       FROM businesses b JOIN categories c ON c.id=b.category_id
                       WHERE b.data_source='OSM'"""
                )
                assertEquals(16, rows.size)
                assertEquals(expectedIds, rows.map { it["external_place_id"].toString() }.toSet())
                assertEquals(16, rows.map { it["name"] }.toSet().size)
                assertTrue(rows.all {
                    it["name"] != null && it["address_detail"] != null &&
                        it["latitude"] != null && it["longitude"] != null &&
                        it["status"] == "APPROVED" && it["is_active"] == 1 &&
                        it["is_demo"] == 1 && it["data_source"] == "OSM" &&
                        it["phone_number"] == "Chưa có thông tin liên hệ (demo)" &&
                        it["avatar_url"] == "/assets/zevra-demo-placeholder.png" &&
                        it["description"].toString().contains("chưa phải đối tác ZEVRA") &&
                        it["description"].toString().contains("OpenStreetMap contributors")
                })
                assertEquals(8, rows.count { it["domain"] == "BEAUTY" })
                assertEquals(8, rows.count { it["domain"] == "FOOD_DRINK" })
                assertEquals(
                    missingWardIds,
                    rows.filter { it["external_place_id"] in missingWardIds }
                        .filter { it["ward_name"] == "Chưa xác định phường/xã" }
                        .map { it["external_place_id"].toString() }
                        .toSet()
                )
                assertEquals(
                    1,
                    jdbc.queryForObject(
                        "SELECT COUNT(*) FROM users WHERE email='provider.osm@zevra.vn' AND role='PROVIDER' AND status='LOCKED'",
                        Int::class.java
                    )
                )
                assertEquals(
                    1,
                    rows.filter { it["external_place_id"] == "node/7597735069" }
                        .single()["provider_id"]
                )
                assertEquals(
                    0,
                    jdbc.queryForObject(
                        "SELECT COUNT(*) FROM businesses WHERE external_place_id LIKE 'node/72819000%' OR external_place_id LIKE '%45000000%'",
                        Int::class.java
                    )
                )
            }
        }
    }

    @Test
    fun `OSM seed removes fake places without bookings and preserves places with bookings`(@TempDir tempDir: Path) {
        val dbPath = tempDir.resolve("osm-cleanup.db")
        startContext(dbPath).use { ctx ->
            val jdbc = ctx.getBean(JdbcTemplate::class.java)
            jdbc.update(
                "INSERT INTO users(email, password_hash, role, status, full_name) VALUES ('provider.osm@zevra.vn', 'hash', 'PROVIDER', 'ACTIVE', 'OSM Demo Provider')"
            )
            jdbc.update(
                "INSERT INTO users(email, password_hash, role, full_name) VALUES ('osm-cleanup-staff@zevra.vn', 'hash', 'STAFF', 'Cleanup Staff')"
            )
            jdbc.update(
                "INSERT INTO users(email, password_hash, role, full_name) VALUES ('osm-cleanup-customer@zevra.vn', 'hash', 'CUSTOMER', 'Cleanup Customer')"
            )
            val providerId = jdbc.queryForObject(
                "SELECT id FROM users WHERE email='provider.osm@zevra.vn'",
                Long::class.java
            )!!
            val staffUserId = jdbc.queryForObject(
                "SELECT id FROM users WHERE email='osm-cleanup-staff@zevra.vn'",
                Long::class.java
            )!!
            val customerId = jdbc.queryForObject(
                "SELECT id FROM users WHERE email='osm-cleanup-customer@zevra.vn'",
                Long::class.java
            )!!

            jdbc.update(
                """INSERT INTO businesses(provider_id, category_id, name, status, is_demo, data_source, external_place_id)
                   VALUES (?, 1, 'Old fake without bookings', 'DRAFT', 1, 'OSM', 'node/728190001')""",
                providerId
            )
            val removableBusinessId = jdbc.queryForObject(
                "SELECT id FROM businesses WHERE external_place_id='node/728190001'",
                Long::class.java
            )!!
            jdbc.update(
                "INSERT INTO services(business_id, name, price_vnd, duration_minutes) VALUES (?, 'Old demo service', 1000, 30)",
                removableBusinessId
            )

            jdbc.update(
                """INSERT INTO businesses(provider_id, category_id, name, description, phone_number,
                   province_name, ward_name, address_detail, latitude, longitude, avatar_url,
                   status, is_demo, data_source, external_place_id)
                   VALUES (?, 1, 'Old fake with booking', 'Legacy demo', '0000000000',
                           'Hồ Chí Minh', 'Phường 1', 'Legacy address', 10.0, 106.0, 'https://example.test/image',
                           'APPROVED', 1, 'OSM', 'node/728190002')""",
                providerId
            )
            val protectedBusinessId = jdbc.queryForObject(
                "SELECT id FROM businesses WHERE external_place_id='node/728190002'",
                Long::class.java
            )!!
            jdbc.update(
                "INSERT INTO staff_profiles(user_id, business_id) VALUES (?, ?)",
                staffUserId,
                protectedBusinessId
            )
            val staffId = jdbc.queryForObject(
                "SELECT id FROM staff_profiles WHERE business_id=?",
                Long::class.java,
                protectedBusinessId
            )!!
            jdbc.update(
                """INSERT INTO bookings(customer_id, business_id, booking_type, start_at, end_at,
                   duration_minutes, total_price_vnd, staff_id)
                   VALUES (?, ?, 'BEAUTY', '2030-01-01T10:00:00Z', '2030-01-01T10:30:00Z', 30, 1000, ?)""",
                customerId,
                protectedBusinessId,
                staffId
            )
        }

        startContext(dbPath, mapOf("zevra.seed.osm-demo.enabled" to "true")).use { ctx ->
            val jdbc = ctx.getBean(JdbcTemplate::class.java)
            assertEquals(
                0,
                jdbc.queryForObject(
                    "SELECT COUNT(*) FROM businesses WHERE external_place_id='node/728190001'",
                    Int::class.java
                )
            )
            assertEquals(
                0,
                jdbc.queryForObject(
                    "SELECT COUNT(*) FROM services WHERE name='Old demo service'",
                    Int::class.java
                )
            )
            assertEquals(
                1,
                jdbc.queryForObject(
                    "SELECT COUNT(*) FROM businesses WHERE external_place_id='node/728190002'",
                    Int::class.java
                )
            )
            assertEquals(
                1,
                jdbc.queryForObject(
                    """SELECT COUNT(*) FROM bookings b JOIN businesses biz ON biz.id=b.business_id
                       WHERE biz.external_place_id='node/728190002'""",
                    Int::class.java
                )
            )
        }
    }

    @Test
    fun `server restart preserves existing data, history and prevents duplicate seeds`(@TempDir tempDir: Path) {
        val dbPath = tempDir.resolve("data/restart.db")

        startContext(dbPath).use { ctx ->
            val jdbc = ctx.getBean(JdbcTemplate::class.java)
            jdbc.update(
                "INSERT INTO users(email, password_hash, role, full_name) VALUES ('persist@zevra.vn', 'hash_placeholder', 'CUSTOMER', 'Persist User')"
            )
            val historyCount = jdbc.queryForObject(
                "SELECT count(*) FROM flyway_schema_history WHERE version='1' AND success=1",
                Int::class.java
            )
            assertEquals(1, historyCount)
        }

        // Restart second Spring Boot context against the same DB
        startContext(dbPath).use { ctx ->
            val jdbc = ctx.getBean(JdbcTemplate::class.java)
            assertEquals(
                1,
                jdbc.queryForObject("SELECT count(*) FROM users WHERE email='persist@zevra.vn'", Int::class.java)
            )
            assertEquals(8, jdbc.queryForObject("SELECT count(*) FROM categories", Int::class.java))
            assertEquals(
                1,
                jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE success=1", Int::class.java)
            )
        }
    }

    @Test
    fun `legacy v1_1 database without flyway history is refused by default and adopted safely only when enabled`(
        @TempDir tempDir: Path
    ) {
        val legacyDb = tempDir.resolve("legacy.db")
        val sql = ClassPathResource("db/migration/V1__init_schema.sql").inputStream.bufferedReader().readText()
        DriverManager.getConnection("jdbc:sqlite:$legacyDb").use { conn ->
            conn.createStatement().use { stmt ->
                stmt.execute("PRAGMA foreign_keys = ON")
                executeSqlScriptStatements(stmt, sql)
                stmt.execute(
                    "INSERT INTO users(email, password_hash, role, full_name) VALUES ('legacy@zevra.vn', 'hash', 'CUSTOMER', 'Legacy User')"
                )
            }
        }

        // Refused safely by default without altering data
        val refusedEx = assertThrows(Exception::class.java) {
            startContext(legacyDb).close()
        }
        assertNotNull(refusedEx)

        // Safely adopted when explicitly opted in
        startContext(legacyDb, mapOf("zevra.database.adopt-verified-legacy" to "true")).use { ctx ->
            val jdbc = ctx.getBean(JdbcTemplate::class.java)
            assertEquals(
                1,
                jdbc.queryForObject("SELECT count(*) FROM users WHERE email='legacy@zevra.vn'", Int::class.java)
            )
            assertEquals(
                1,
                jdbc.queryForObject(
                    "SELECT count(*) FROM flyway_schema_history WHERE version='1' AND success=1",
                    Int::class.java
                )
            )
        }
    }

    @Test
    fun `incompatible drifted database is refused even when legacy adoption flag is enabled`(@TempDir tempDir: Path) {
        val driftedDb = tempDir.resolve("drifted.db")
        DriverManager.getConnection("jdbc:sqlite:$driftedDb").use { conn ->
            conn.createStatement().use { it.execute("CREATE TABLE stray_table (id INTEGER PRIMARY KEY)") }
        }

        assertThrows(Exception::class.java) {
            startContext(driftedDb, mapOf("zevra.database.adopt-verified-legacy" to "true")).close()
        }

        // Verify data untouched
        DriverManager.getConnection("jdbc:sqlite:$driftedDb").use { conn ->
            conn.createStatement().use { stmt ->
                stmt.executeQuery("SELECT count(*) FROM sqlite_master WHERE name='flyway_schema_history'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(0, rs.getInt(1))
                }
            }
        }
    }

    @Test
    fun `failed V2 migration rolls back cleanly without recording success`(@TempDir tempDir: Path) {
        val dbPath = tempDir.resolve("data/fail_mig.db")
        val extraMigDir = Files.createDirectories(tempDir.resolve("extra_mig"))
        Files.writeString(
            extraMigDir.resolve("V2__broken.sql"),
            """
            CREATE TABLE broken_temp (id INTEGER PRIMARY KEY);
            INSERT INTO non_existent_table(id) VALUES (1);
            """.trimIndent()
        )

        // First initialize V1 cleanly
        startContext(dbPath).close()

        // Attempt V2 and expect failure + clean rollback
        assertThrows(Exception::class.java) {
            startContext(
                dbPath,
                mapOf("spring.flyway.locations" to "classpath:db/migration,filesystem:${extraMigDir.toAbsolutePath()}")
            ).close()
        }

        DriverManager.getConnection("jdbc:sqlite:$dbPath").use { conn ->
            conn.createStatement().use { stmt ->
                stmt.executeQuery("SELECT count(*) FROM sqlite_master WHERE name='broken_temp'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(0, rs.getInt(1))
                }
                stmt.executeQuery("SELECT count(*) FROM flyway_schema_history WHERE version='2' AND success=1").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(0, rs.getInt(1))
                }
            }
        }
    }

    private fun executeSqlScriptStatements(stmt: java.sql.Statement, sql: String) {
        val pending = StringBuilder()
        var inTrigger = false
        for (raw in sql.lineSequence()) {
            val line = raw.substringBefore("--").trim()
            if (line.isEmpty()) continue
            if (pending.isEmpty()) {
                inTrigger = line.startsWith("CREATE TRIGGER", ignoreCase = true)
            }
            pending.appendLine(line)
            val endsStatement = if (inTrigger) {
                line.endsWith("END;", ignoreCase = true)
            } else {
                line.endsWith(";")
            }
            if (endsStatement) {
                stmt.execute(pending.toString().trim())
                pending.clear()
            }
        }
    }
}
