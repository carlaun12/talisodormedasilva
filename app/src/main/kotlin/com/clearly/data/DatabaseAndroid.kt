package com.clearly.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal val recurringAmountMigration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        recurringAmountMigrationStatements.forEach(db::execSQL)
    }
}

internal val paymentMethodMigration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        paymentMethodMigrationStatements.forEach(db::execSQL)
    }
}

internal val loanInstallmentsMigration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        loanInstallmentsMigrationStatements.forEach(db::execSQL)
    }
}

internal val issuerBankMigration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        issuerBankMigrationStatements.forEach(db::execSQL)
    }
}

internal val cardInvoicesMigration = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        cardInvoicesMigrationStatements.forEach(db::execSQL)
    }
}

internal val ledgerEntriesMigration = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        ledgerEntriesMigrationStatements.forEach(db::execSQL)
    }
}
