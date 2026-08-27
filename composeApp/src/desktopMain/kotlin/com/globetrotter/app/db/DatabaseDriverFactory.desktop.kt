package com.globetrotter.app.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File

actual class DatabaseDriverFactory {
    actual fun createDriver(): SqlDriver {
        val appDir = File(System.getProperty("user.home"), ".globetrotter").apply { mkdirs() }
        val dbFile = File(appDir, "globetrotter.db")

        // The schema-aware factory creates the schema on a brand-new database and runs any
        // pending migrations (e.g. the CachedRateHistory table) against an existing one.
        // Without migrations, an old install throws "no such table: CachedRateHistory".
        return JdbcSqliteDriver(
            url = "jdbc:sqlite:${dbFile.absolutePath}",
            schema = GlobetrotterDatabase.Schema,
            migrateEmptySchema = true,
        )
    }
}
