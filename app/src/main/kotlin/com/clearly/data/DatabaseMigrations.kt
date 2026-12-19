package com.clearly.data

internal val recurringAmountMigrationStatements = listOf(
    "ALTER TABLE recurring ADD COLUMN amountMode TEXT NOT NULL DEFAULT 'FIXED'",
    "ALTER TABLE recurring ADD COLUMN confirmedAmount INTEGER",
)

// Nullable so payments recorded before the payment method existed remain valid.
internal val paymentMethodMigrationStatements = listOf(
    "ALTER TABLE payments ADD COLUMN method TEXT",
    "ALTER TABLE payments ADD COLUMN cardId INTEGER",
)
