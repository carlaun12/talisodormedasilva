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
