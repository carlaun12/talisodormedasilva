package com.clearly.data

import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.PrimaryKey
import com.clearly.domain.CardInvoice
import com.clearly.domain.CreditCard
import com.clearly.domain.Frequency
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.domain.LedgerKind
import com.clearly.domain.LedgerMethod
import com.clearly.domain.Loan
import com.clearly.domain.Payment
import com.clearly.domain.PaymentMethod
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import java.time.LocalDate
import java.time.YearMonth

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long, val name: String, val type: String,
    val principal: Long, val remaining: Long, val apr: Double, val monthlyPayment: Long,
    val dueDay: Int, val termMonthsLeft: Int, val autopay: Boolean,
    val dueDate: LocalDate, val muted: Boolean, val trackedSince: LocalDate?,
    val totalInstallments: Int? = null,
    val bank: String? = null,
) {
    constructor(loan: Loan) : this(
        loan.id, loan.name, loan.type, loan.principal, loan.remaining, loan.apr,
        loan.monthlyPayment, loan.dueDay, loan.termMonthsLeft, loan.autopay, loan.dueDate, loan.muted, loan.trackedSince,
        loan.totalInstallments, loan.bank,
    )
    fun toModel() = Loan(id, name, type, principal, remaining, apr, monthlyPayment, dueDay,
        termMonthsLeft, autopay, dueDate, muted, trackedSince, totalInstallments, bank)
}

internal fun encodeCardInvoices(invoices: List<CardInvoice>): String =
    invoices.sortedBy { it.month }.joinToString(",") { "${it.month}:${it.amount}" }

internal fun decodeCardInvoices(value: String?): List<CardInvoice> {
    if (value.isNullOrEmpty()) return emptyList()
    return value.split(",").map { entry ->
        val separator = entry.indexOf(':')
        require(separator > 0) { "Fatura inválida: $entry" }
        CardInvoice(
            month = YearMonth.parse(entry.substring(0, separator)),
            amount = entry.substring(separator + 1).toLong(),
        )
    }.sortedBy { it.month }
}

@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long, val name: String, val network: String,
    val last4: String, val balance: Long, val creditLimit: Long, val minPayment: Long,
    val dueDate: LocalDate, val apr: Double, val dueDay: Int, val muted: Boolean, val trackedSince: LocalDate?,
    val bank: String? = null,
    val closingDay: Int? = null,
    val invoices: String? = null,
) {
    constructor(card: CreditCard) : this(
        card.id, card.name, card.network, card.last4, card.balance, card.limit,
        card.minPayment, card.dueDate, card.apr, card.dueDay, card.muted, card.trackedSince, card.bank,
        card.closingDay,
        if (card.closingDay == null && card.invoices.isEmpty()) null else encodeCardInvoices(card.invoices),
    )
    fun toModel() = CreditCard(id, name, network, last4, balance, creditLimit, minPayment,
        dueDate, apr, dueDay, muted, trackedSince, bank, closingDay, decodeCardInvoices(invoices))
}

@Entity(tableName = "recurring")
data class RecurringEntity(
    @PrimaryKey(autoGenerate = true) val id: Long, val name: String, val category: String,
    val amount: Long, val frequency: Frequency, val nextDueDate: LocalDate,
    val active: Boolean, val anchorDay: Int, val muted: Boolean,
    @ColumnInfo(defaultValue = "'FIXED'") val amountMode: RecurringAmountMode,
    val confirmedAmount: Long?,
) {
    constructor(expense: RecurringExpense) : this(
        expense.id, expense.name, expense.category, expense.amount, expense.frequency,
        expense.nextDueDate, expense.active, expense.anchorDay, expense.muted,
        expense.amountMode, expense.confirmedAmount,
    )
    fun toModel() = RecurringExpense(id, name, category, amount, frequency, nextDueDate, active, anchorDay, muted,
        amountMode, confirmedAmount)
}

@Entity(tableName = "payments")
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val sourceType: SourceType,
    val sourceId: Long, val amount: Long, val date: LocalDate, val dueDate: LocalDate,
    val principalPaid: Long, val method: PaymentMethod? = null, val cardId: Long? = null,
) {
    fun toModel() = Payment(id, sourceType, sourceId, amount, date, dueDate, principalPaid, method, cardId)
}

@Entity(tableName = "ledger_entries")
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val description: String,
    val amount: Long,
    val date: LocalDate,
    val kind: LedgerKind,
    val category: String,
    val method: LedgerMethod,
    val cardId: Long? = null,
    val installments: Int = 1,
    val note: String = "",
    val firstInvoiceMonth: YearMonth? = null,
    val account: String = "",
    val destination: String? = null,
    val settled: Boolean = true,
) {
    constructor(entry: LedgerEntry, firstInvoiceMonth: YearMonth? = null) : this(
        entry.id, entry.description, entry.amount, entry.date, entry.kind, entry.category,
        entry.method, entry.cardId, entry.installments, entry.note, firstInvoiceMonth,
        entry.account, entry.destination, entry.settled,
    )
    fun toModel() = LedgerEntry(
        id, description, amount, date, kind, category, method, cardId, installments, note,
        account, destination, settled,
    )
}

@Entity(tableName = "ledger_accounts")
data class LedgerAccountEntity(
    @PrimaryKey val name: String,
    val openingBalance: Long,
) {
    constructor(account: LedgerAccount) : this(account.name, account.openingBalance)
    fun toModel() = LedgerAccount(name, openingBalance)
}

@Entity(tableName = "setup")
data class SetupEntity(@PrimaryKey val id: Int = 1)

@Dao
interface FinanceDao {
    @Query("SELECT * FROM loans ORDER BY dueDate, id") suspend fun loans(): List<LoanEntity>
    @Query("SELECT * FROM cards ORDER BY dueDate, id") suspend fun cards(): List<CardEntity>
    @Query("SELECT * FROM recurring ORDER BY nextDueDate, id") suspend fun recurring(): List<RecurringEntity>
    @Query("SELECT * FROM payments ORDER BY date DESC, id DESC") suspend fun payments(): List<PaymentEntity>
    @Query("SELECT * FROM ledger_entries ORDER BY date DESC, id DESC") suspend fun ledgerEntries(): List<LedgerEntryEntity>
    @Query("SELECT * FROM ledger_accounts ORDER BY name") suspend fun accounts(): List<LedgerAccountEntity>
    @Query("SELECT * FROM setup") suspend fun setup(): List<SetupEntity>

    @Query("SELECT * FROM loans WHERE id = :id") suspend fun loan(id: Long): LoanEntity?
    @Query("UPDATE loans SET name = :name WHERE id = :id")
    suspend fun updateLoanName(id: Long, name: String): Int
    @Query("UPDATE loans SET bank = :bank WHERE id = :id")
    suspend fun updateLoanBank(id: Long, bank: String): Int
    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteLoan(id: Long): Int
    @Query("DELETE FROM payments WHERE sourceType = 'LOAN' AND sourceId = :id")
    suspend fun deleteLoanPayments(id: Long): Int
    @Query("SELECT * FROM cards WHERE id = :id") suspend fun card(id: Long): CardEntity?
    @Query("UPDATE cards SET bank = :bank WHERE id = :id")
    suspend fun updateCardBank(id: Long, bank: String): Int
    @Query("SELECT * FROM recurring WHERE id = :id") suspend fun expense(id: Long): RecurringEntity?
    @Query("SELECT MAX(dueDate) FROM payments WHERE sourceType = 'RECURRING' AND sourceId = :id")
    suspend fun lastPaidRecurringDueDate(id: Long): LocalDate?
    @Query("SELECT * FROM payments WHERE id = :id")
    suspend fun payment(id: Long): PaymentEntity?
    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun deletePayment(id: Long)
    @Query("SELECT * FROM ledger_entries WHERE id = :id")
    suspend fun ledgerEntry(id: Long): LedgerEntryEntity?
    @Query("DELETE FROM ledger_entries WHERE id = :id")
    suspend fun deleteLedgerEntry(id: Long): Int

    @Insert suspend fun insert(loan: LoanEntity)
    @Insert suspend fun insert(card: CardEntity)
    @Insert suspend fun insert(expense: RecurringEntity)
    @Insert suspend fun insert(payment: PaymentEntity)
    @Insert suspend fun insertLedgerEntry(entry: LedgerEntryEntity): Long
    @Insert suspend fun insertAccount(account: LedgerAccountEntity)
    @Insert suspend fun insert(setup: SetupEntity)
    @Insert suspend fun insertLoans(loans: List<LoanEntity>)
    @Insert suspend fun insertCards(cards: List<CardEntity>)
    @Insert suspend fun insertRecurring(recurring: List<RecurringEntity>)
    @Insert suspend fun insertPayments(payments: List<PaymentEntity>)
    @Insert suspend fun insertLedgerEntries(entries: List<LedgerEntryEntity>)
    @Insert suspend fun insertAccounts(accounts: List<LedgerAccountEntity>)
    @Insert suspend fun insertSetup(setup: List<SetupEntity>)
    @Query("DELETE FROM loans") suspend fun deleteLoans()
    @Query("DELETE FROM cards") suspend fun deleteCards()
    @Query("DELETE FROM recurring") suspend fun deleteRecurring()
    @Query("DELETE FROM payments") suspend fun deletePayments()
    @Query("DELETE FROM ledger_entries") suspend fun deleteLedgerEntries()
    @Query("DELETE FROM ledger_accounts") suspend fun deleteAccounts()
    @Query("DELETE FROM setup") suspend fun deleteSetup()
    @Update suspend fun update(loan: LoanEntity)
    @Update suspend fun update(card: CardEntity)
    @Update suspend fun update(expense: RecurringEntity)
    @Update suspend fun updateLedgerEntry(entry: LedgerEntryEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM setup WHERE id = 1)")
    suspend fun isSeeded(): Boolean
}

class DateConverter {
    @TypeConverter fun encode(date: LocalDate?): Long? = date?.toEpochDay()
    @TypeConverter fun decode(day: Long?): LocalDate? = day?.let(LocalDate::ofEpochDay)
    @TypeConverter fun encodeMonth(month: YearMonth?): String? = month?.toString()
    @TypeConverter fun decodeMonth(value: String?): YearMonth? = value?.let(YearMonth::parse)
}

@Database(
    entities = [
        LoanEntity::class, CardEntity::class, RecurringEntity::class, PaymentEntity::class,
        LedgerEntryEntity::class, LedgerAccountEntity::class, SetupEntity::class,
    ],
    version = ClearlySchemaVersion,
    exportSchema = true,
)
@TypeConverters(DateConverter::class)
abstract class ClearlyDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao
}

internal const val ClearlySchemaVersion = 7
