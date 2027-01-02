package com.clearly.data

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.nio.file.Files
import java.nio.file.Path

fun clearlyDatabaseBuilder(path: Path): RoomDatabase.Builder<ClearlyDatabase> {
    val file = path.toAbsolutePath().normalize()
    file.parent?.let { Files.createDirectories(it) }
    return Room.databaseBuilder<ClearlyDatabase>(file.toString())
        .setDriver(BundledSQLiteDriver())
        .addMigrations(
            recurringAmountMigrationJvm,
            paymentMethodMigrationJvm,
            loanInstallmentsMigrationJvm,
            issuerBankMigrationJvm,
            cardInvoicesMigrationJvm,
            ledgerEntriesMigrationJvm,
        )
}

fun clearlyDatabase(path: Path): ClearlyDatabase = clearlyDatabaseBuilder(path).build()

private fun sqlMigration(startVersion: Int, endVersion: Int, statements: List<String>) =
    object : Migration(startVersion, endVersion) {
        override fun migrate(connection: SQLiteConnection) {
            statements.forEach { connection.execSQL(it) }
        }
    }

internal val recurringAmountMigrationJvm = sqlMigration(1, 2, recurringAmountMigrationStatements)
internal val paymentMethodMigrationJvm = sqlMigration(2, 3, paymentMethodMigrationStatements)
internal val loanInstallmentsMigrationJvm = sqlMigration(3, 4, loanInstallmentsMigrationStatements)
internal val issuerBankMigrationJvm = sqlMigration(4, 5, issuerBankMigrationStatements)
internal val cardInvoicesMigrationJvm = sqlMigration(5, 6, cardInvoicesMigrationStatements)
internal val ledgerEntriesMigrationJvm = sqlMigration(6, 7, ledgerEntriesMigrationStatements)
