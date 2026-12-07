package com.zevra.backend.config

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.sqlite.SQLiteConfig
import java.nio.file.Files
import java.nio.file.Paths
import java.sql.Connection
import java.sql.DriverManager
import javax.sql.DataSource

@Configuration
class DatabaseConfig {

    private val logger = LoggerFactory.getLogger(DatabaseConfig::class.java)

    @Bean
    fun dataSource(
        @Value("\${zevra.database.path:./data/zevra.db}") configuredPath: String,
        @Value("\${zevra.database.busy-timeout-ms:5000}") busyTimeoutMs: Int
    ): DataSource {
        val trimmedPath = configuredPath.trim()
        require(trimmedPath.isNotEmpty()) { "zevra.database.path must not be blank" }

        val isInMemory = trimmedPath == ":memory:" || trimmedPath.startsWith("file::memory:", ignoreCase = true)
        val jdbcUrl = if (isInMemory) {
            "jdbc:sqlite:$trimmedPath"
        } else {
            val resolvedPath = Paths.get(trimmedPath).toAbsolutePath().normalize()
            val parentDir = resolvedPath.parent
                ?: throw IllegalStateException("Invalid database path (missing parent directory): $resolvedPath")
            try {
                Files.createDirectories(parentDir)
            } catch (ex: Exception) {
                throw IllegalStateException(
                    "Unable to create database directory '$parentDir'. Check filesystem permissions.",
                    ex
                )
            }
            if (!Files.isDirectory(parentDir) || !Files.isWritable(parentDir)) {
                throw IllegalStateException(
                    "Database directory '$parentDir' is not writable. Check filesystem permissions."
                )
            }
            if (Files.exists(resolvedPath) && !Files.isWritable(resolvedPath)) {
                throw IllegalStateException(
                    "Database file '$resolvedPath' is not writable. Check filesystem permissions."
                )
            }
            val url = "jdbc:sqlite:$resolvedPath"
            initializeWalMode(url, busyTimeoutMs)
            url
        }

        val hikariConfig = HikariConfig().apply {
            this.jdbcUrl = jdbcUrl
            this.driverClassName = "org.sqlite.JDBC"
            this.maximumPoolSize = 1
            this.dataSourceProperties = SQLiteConfig().apply {
                enforceForeignKeys(true)
                setBusyTimeout(busyTimeoutMs)
            }.toProperties()
            this.poolName = "ZevraSqlitePool"
        }
        return HikariDataSource(hikariConfig)
    }

    private fun initializeWalMode(jdbcUrl: String, busyTimeoutMs: Int) {
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.createStatement().use { stmt ->
                stmt.execute("PRAGMA busy_timeout = $busyTimeoutMs;")
                stmt.executeQuery("PRAGMA journal_mode = WAL;").use { rs ->
                    if (rs.next()) {
                        val mode = rs.getString(1)
                        logger.info("SQLite journal_mode configured to: {}", mode)
                    }
                }
            }
        }
    }

    @Bean
    fun flywayMigrationStrategy(
        @Value("\${zevra.database.adopt-verified-legacy:false}") adoptVerifiedLegacy: Boolean
    ): FlywayMigrationStrategy = FlywayMigrationStrategy { flyway ->
        val dataSource = flyway.configuration.dataSource
        val shouldBaselineFirst = dataSource.connection.use { conn ->
            val hasFlywayHistory = tableExists(conn, "flyway_schema_history")
            if (hasFlywayHistory) {
                return@use false
            }

            val existingTables = queryObjectNames(
                conn,
                "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'"
            )
            if (existingTables.isEmpty()) {
                return@use false
            }

            // Unmanaged non-empty database: perform strict parity & integrity verification first.
            val mismatchReasons = verifyLegacySchemaV11(conn, existingTables)
            if (mismatchReasons.isNotEmpty()) {
                throw IllegalStateException(
                    "Incompatible unmanaged SQLite database detected (missing flyway_schema_history). " +
                        "Automatic migration refused without modifying data. Reasons: ${mismatchReasons.joinToString("; ")}"
                )
            }

            if (!adoptVerifiedLegacy) {
                throw IllegalStateException(
                    "Verified legacy ZEVRA v1.1 database detected without flyway_schema_history. " +
                        "Back up the database and restart with ZEVRA_ADOPT_LEGACY_DB=true " +
                        "(or --zevra.database.adopt-verified-legacy=true) to safely baseline at version 1."
                )
            }

            true
        }

        if (shouldBaselineFirst) {
            logger.warn("Adopting verified legacy ZEVRA v1.1 database into Flyway at baseline version 1.")
            Flyway.configure()
                .configuration(flyway.configuration)
                .baselineVersion("1")
                .baselineDescription("Verified legacy ZEVRA v1.1 adoption")
                .load()
                .baseline()
        }
        flyway.migrate()
    }

    private fun tableExists(conn: Connection, tableName: String): Boolean {
        conn.prepareStatement(
            "SELECT 1 FROM sqlite_master WHERE type='table' AND name = ?"
        ).use { ps ->
            ps.setString(1, tableName)
            ps.executeQuery().use { rs -> return rs.next() }
        }
    }

    private fun queryObjectNames(conn: Connection, sql: String): Set<String> {
        val names = linkedSetOf<String>()
        conn.createStatement().use { stmt ->
            stmt.executeQuery(sql).use { rs ->
                while (rs.next()) {
                    names += rs.getString(1)
                }
            }
        }
        return names
    }

    private fun verifyLegacySchemaV11(conn: Connection, existingTables: Set<String>): List<String> {
        val errors = mutableListOf<String>()

        if (existingTables != EXPECTED_TABLES) {
            val missing = EXPECTED_TABLES - existingTables
            val extra = existingTables - EXPECTED_TABLES
            if (missing.isNotEmpty()) errors += "missing tables=$missing"
            if (extra.isNotEmpty()) errors += "unexpected tables=$extra"
        }

        val existingIndexes = queryObjectNames(
            conn,
            "SELECT name FROM sqlite_master WHERE type='index' AND name NOT LIKE 'sqlite_autoindex_%'"
        )
        if (existingIndexes != EXPECTED_INDEXES) {
            val missing = EXPECTED_INDEXES - existingIndexes
            val extra = existingIndexes - EXPECTED_INDEXES
            if (missing.isNotEmpty()) errors += "missing indexes=$missing"
            if (extra.isNotEmpty()) errors += "unexpected indexes=$extra"
        }

        val existingTriggers = queryObjectNames(
            conn,
            "SELECT name FROM sqlite_master WHERE type='trigger'"
        )
        if (existingTriggers != EXPECTED_TRIGGERS) {
            val missing = EXPECTED_TRIGGERS - existingTriggers
            val extra = existingTriggers - EXPECTED_TRIGGERS
            if (missing.isNotEmpty()) errors += "missing triggers=$missing"
            if (extra.isNotEmpty()) errors += "unexpected triggers=$extra"
        }

        conn.createStatement().use { stmt ->
            stmt.executeQuery("PRAGMA integrity_check").use { rs ->
                val result = if (rs.next()) rs.getString(1) else "unknown"
                if (!result.equals("ok", ignoreCase = true)) {
                    errors += "PRAGMA integrity_check=$result"
                }
            }
            stmt.executeQuery("PRAGMA foreign_key_check").use { rs ->
                if (rs.next()) {
                    errors += "PRAGMA foreign_key_check reported violations"
                }
            }
        }

        if (EXPECTED_TABLES.contains("categories") && existingTables.contains("categories")) {
            val categories = mutableSetOf<Pair<String, String>>()
            conn.createStatement().use { stmt ->
                stmt.executeQuery("SELECT domain, name FROM categories").use { rs ->
                    while (rs.next()) {
                        categories += rs.getString(1) to rs.getString(2)
                    }
                }
            }
            if (categories != EXPECTED_CATEGORIES) {
                errors += "categories mismatch (found ${categories.size}, expected 8)"
            }
        }

        return errors
    }

    companion object {
        val EXPECTED_TABLES: Set<String> = setOf(
            "users",
            "categories",
            "businesses",
            "business_images",
            "business_hours",
            "services",
            "staff_profiles",
            "staff_services",
            "staff_working_hours",
            "dining_areas",
            "dining_tables",
            "menu_preview_images",
            "bookings",
            "booking_services",
            "booking_history",
            "reviews",
            "favorites"
        )

        val EXPECTED_INDEXES: Set<String> = setOf(
            "ux_businesses_external",
            "ix_businesses_public",
            "ix_businesses_geo",
            "ix_businesses_provider",
            "ix_business_images",
            "ix_services_business",
            "ix_staff_business",
            "ix_bookings_customer",
            "ix_bookings_business",
            "ix_bookings_staff",
            "ix_bookings_table",
            "ix_booking_history",
            "ix_reviews_business",
            "ix_favorites_business"
        )

        val EXPECTED_TRIGGERS: Set<String> = setOf(
            "trg_bk_staff_overlap_ins",
            "trg_bk_staff_overlap_upd",
            "trg_bk_table_overlap_ins",
            "trg_bk_table_overlap_upd",
            "trg_bk_table_capacity",
            "trg_bk_domain",
            "trg_services_beauty_only",
            "trg_dining_areas_fd_only",
            "trg_booking_services_staff_qualified",
            "trg_booking_services_immutable",
            "trg_history_no_update",
            "trg_history_no_delete",
            "trg_bookings_no_delete",
            "trg_reviews_completed_only",
            "trg_reviews_rating_cache",
            "trg_bk_table_capacity_upd",
            "trg_bk_domain_upd",
            "trg_services_beauty_only_upd",
            "trg_dining_areas_fd_only_upd",
            "trg_menu_preview_images_insert",
            "trg_menu_preview_images_update",
            "trg_staff_working_hours_insert",
            "trg_staff_working_hours_update",
            "trg_booking_services_no_delete",
            "trg_reviews_no_update",
            "trg_reviews_no_delete",
            "trg_business_domain_guard",
            "trg_category_domain_guard",
            "trg_booking_fixed_fields",
            "trg_reassign_qualified",
            "trg_snapshot_sealed",
            "trg_initial_history_validate"
        )

        val EXPECTED_CATEGORIES: Set<Pair<String, String>> = setOf(
            "BEAUTY" to "Hair Salon",
            "BEAUTY" to "Nail",
            "BEAUTY" to "Spa / Skincare",
            "BEAUTY" to "Makeup",
            "FOOD_DRINK" to "Restaurant",
            "FOOD_DRINK" to "Cafe",
            "FOOD_DRINK" to "Beverage / Tea",
            "FOOD_DRINK" to "Dessert / Bakery"
        )
    }
}
