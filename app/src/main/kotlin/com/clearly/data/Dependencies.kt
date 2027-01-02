package com.clearly.data

import android.content.Context
import androidx.room.Room
import com.clearly.domain.FinanceRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun financeRepository(repository: RoomFinanceRepository): FinanceRepository

    companion object {
        @Provides
        @Singleton
        fun database(@ApplicationContext context: Context): ClearlyDatabase =
            clearlyDatabaseBuilder(context, "clearly.db").build()
    }
}

internal fun clearlyDatabaseBuilder(context: Context, name: String) =
    Room.databaseBuilder(context, ClearlyDatabase::class.java, name)
        .addMigrations(
            recurringAmountMigration,
            paymentMethodMigration,
            loanInstallmentsMigration,
            issuerBankMigration,
            cardInvoicesMigration,
            ledgerEntriesMigration,
        )
