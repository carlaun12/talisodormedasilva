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

// Nullable so loans created before installment tracking remain valid.
internal val loanInstallmentsMigrationStatements = listOf(
    "ALTER TABLE loans ADD COLUMN totalInstallments INTEGER",
)

// Nullable so loans and cards created before issuer bank tracking remain valid.
internal val issuerBankMigrationStatements = listOf(
    "ALTER TABLE loans ADD COLUMN bank TEXT",
    "ALTER TABLE cards ADD COLUMN bank TEXT",
)

// Nullable so cards created before monthly invoices keep their legacy rules.
internal val cardInvoicesMigrationStatements = listOf(
    "ALTER TABLE cards ADD COLUMN closingDay INTEGER",
    "ALTER TABLE cards ADD COLUMN invoices TEXT",
)

internal val ledgerEntriesMigrationStatements = listOf(
    "CREATE TABLE IF NOT EXISTS `ledger_entries` (" +
        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
        "`description` TEXT NOT NULL, `amount` INTEGER NOT NULL, `date` INTEGER NOT NULL, " +
        "`kind` TEXT NOT NULL, `category` TEXT NOT NULL, `method` TEXT NOT NULL, " +
        "`cardId` INTEGER, `installments` INTEGER NOT NULL, `note` TEXT NOT NULL, " +
        "`firstInvoiceMonth` TEXT, `account` TEXT NOT NULL, `destination` TEXT, " +
        "`settled` INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS `ledger_accounts` (" +
        "`name` TEXT NOT NULL, `openingBalance` INTEGER NOT NULL, " +
        "PRIMARY KEY(`name`))",
)
