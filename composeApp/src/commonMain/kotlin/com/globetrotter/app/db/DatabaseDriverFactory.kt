package com.globetrotter.app.db

import app.cash.sqldelight.db.SqlDriver

/**
 * Every platform needs a different underlying SQLite driver (Android's bundled SQLite,
 * a JVM/native sqlite-jdbc file on Desktop, etc). This is the textbook KMP `expect/actual`
 * pattern: one declaration in commonMain, one implementation per target.
 */
expect class DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}

fun createDatabase(driverFactory: DatabaseDriverFactory): GlobetrotterDatabase = GlobetrotterDatabase(driverFactory.createDriver())
