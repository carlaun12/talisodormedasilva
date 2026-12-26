package com.clearly.data

import com.clearly.domain.Loan
import com.clearly.domain.Portfolio
import java.time.LocalDate
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DesktopExternalChangeTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun observesChangesCommittedByAnotherConnection() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("clearly.db")
        val database = clearlyDatabase(path)
        val external = clearlyDatabase(path)
        try {
            val repository = DesktopFinanceRepository(RoomFinanceRepository(database), path)
            val emissions = Channel<Portfolio>(Channel.UNLIMITED)
            val collector = launch { repository.observe().collect { emissions.send(it) } }
            try {
                withTimeout(5_000) { emissions.receive() }
                delay(1_500)
                RoomFinanceRepository(external).add(Loan(
                    name = "Externo",
                    type = "Teste",
                    principal = 10_000,
                    remaining = 10_000,
                    apr = 0.0,
                    monthlyPayment = 1_000,
                    dueDay = 10,
                    termMonthsLeft = 10,
                    autopay = false,
                    dueDate = LocalDate.now().plusDays(5),
                    bank = "Banco Externo",
                ))
                val updated = withTimeout(5_000) { emissions.receive() }
                assertTrue(updated.loans.any { it.name == "Externo" })
            } finally {
                collector.cancel()
            }
        } finally {
            external.close()
            database.close()
        }
    }
}
