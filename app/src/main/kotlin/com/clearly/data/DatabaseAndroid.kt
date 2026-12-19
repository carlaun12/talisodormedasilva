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
