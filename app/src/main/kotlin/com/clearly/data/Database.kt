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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.clearly.domain.CreditCard
import com.clearly.domain.Frequency
import com.clearly.domain.Loan
import com.clearly.domain.Payment
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import java.time.LocalDate

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long, val name: String, val type: String,
    val principal: Long, val remaining: Long, val apr: Double, val monthlyPayment: Long,
    val dueDay: Int, val termMonthsLeft: Int, val autopay: Boolean,
    val dueDate: LocalDate, val muted: Boolean, val trackedSince: LocalDate?,
) {
    constructor(loan: Loan) : this(
        loan.id, loan.name, loan.type, loan.principal, loan.remaining, loan.apr,
        loan.monthlyPayment, loan.dueDay, loan.termMonthsLeft, loan.autopay, loan.dueDate, loan.muted, loan.trackedSince,
    )
    fun toModel() = Loan(id, name, type, principal, remaining, apr, monthlyPayment, dueDay,
        termMonthsLeft, autopay, dueDate, muted, trackedSince)
}

@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long, val name: String, val network: String,
    val last4: String, val balance: Long, val creditLimit: Long, val minPayment: Long,
    val dueDate: LocalDate, val apr: Double, val dueDay: Int, val muted: Boolean, val trackedSince: LocalDate?,
) {
    constructor(card: CreditCard) : this(
        card.id, card.name, card.network, card.last4, card.balance, card.limit,
        card.minPayment, card.dueDate, card.apr, card.dueDay, card.muted, card.trackedSince,
    )
    fun toModel() = CreditCard(id, name, network, last4, balance, creditLimit, minPayment,
        dueDate, apr, dueDay, muted, trackedSince)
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
    val principalPaid: Long,
) {
    fun toModel() = Payment(id, sourceType, sourceId, amount, date, dueDate, principalPaid)
}

@Entity(tableName = "setup")
data class SetupEntity(@PrimaryKey val id: Int = 1)

@Dao
interface FinanceDao {
    @Query("SELECT * FROM loans ORDER BY dueDate, id") suspend fun loans(): List<LoanEntity>
    @Query("SELECT * FROM cards ORDER BY dueDate, id") suspend fun cards(): List<CardEntity>
    @Query("SELECT * FROM recurring ORDER BY nextDueDate, id") suspend fun recurring(): List<RecurringEntity>
    @Query("SELECT * FROM payments ORDER BY date DESC, id DESC") suspend fun payments(): List<PaymentEntity>
    @Query("SELECT * FROM setup") suspend fun setup(): List<SetupEntity>

    @Query("SELECT * FROM loans WHERE id = :id") suspend fun loan(id: Long): LoanEntity?
    @Query("SELECT * FROM cards WHERE id = :id") suspend fun card(id: Long): CardEntity?
    @Query("SELECT * FROM recurring WHERE id = :id") suspend fun expense(id: Long): RecurringEntity?
    @Query("SELECT MAX(dueDate) FROM payments WHERE sourceType = 'RECURRING' AND sourceId = :id")
    suspend fun lastPaidRecurringDueDate(id: Long): LocalDate?
    @Query("SELECT * FROM payments WHERE id = :id")
    suspend fun payment(id: Long): PaymentEntity?
    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun deletePayment(id: Long)

    @Insert suspend fun insert(loan: LoanEntity)
    @Insert suspend fun insert(card: CardEntity)
    @Insert suspend fun insert(expense: RecurringEntity)
    @Insert suspend fun insert(payment: PaymentEntity)
    @Insert suspend fun insert(setup: SetupEntity)
    @Insert suspend fun insertLoans(loans: List<LoanEntity>)
    @Insert suspend fun insertCards(cards: List<CardEntity>)
    @Insert suspend fun insertRecurring(recurring: List<RecurringEntity>)
    @Insert suspend fun insertPayments(payments: List<PaymentEntity>)
    @Insert suspend fun insertSetup(setup: List<SetupEntity>)
    @Query("DELETE FROM loans") suspend fun deleteLoans()
    @Query("DELETE FROM cards") suspend fun deleteCards()
    @Query("DELETE FROM recurring") suspend fun deleteRecurring()
    @Query("DELETE FROM payments") suspend fun deletePayments()
    @Query("DELETE FROM setup") suspend fun deleteSetup()
    @Update suspend fun update(loan: LoanEntity)
    @Update suspend fun update(card: CardEntity)
    @Update suspend fun update(expense: RecurringEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM setup WHERE id = 1)")
    suspend fun isSeeded(): Boolean
}

class DateConverter {
    @TypeConverter fun encode(date: LocalDate?): Long? = date?.toEpochDay()
    @TypeConverter fun decode(day: Long?): LocalDate? = day?.let(LocalDate::ofEpochDay)
}

@Database(
    entities = [LoanEntity::class, CardEntity::class, RecurringEntity::class, PaymentEntity::class, SetupEntity::class],
    version = ClearlySchemaVersion,
    exportSchema = true,
)
@TypeConverters(DateConverter::class)
abstract class ClearlyDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao
}

internal const val ClearlySchemaVersion = 2

internal val recurringAmountMigration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE recurring ADD COLUMN amountMode TEXT NOT NULL DEFAULT 'FIXED'")
        db.execSQL("ALTER TABLE recurring ADD COLUMN confirmedAmount INTEGER")
    }
}
