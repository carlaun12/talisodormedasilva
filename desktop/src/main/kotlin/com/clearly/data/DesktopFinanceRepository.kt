package com.clearly.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.clearly.domain.FinanceRepository
import com.clearly.domain.Portfolio
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

private const val ExternalChangePollMillis = 1_000L

/**
 * Room only reports writes made through its own connections. The desktop app also reads a
 * database that `scripts/clearly_sync.py` updates from another process, so a dedicated observer
 * connection watches `PRAGMA data_version` and reloads the portfolio when it changes.
 */
class DesktopFinanceRepository(
    private val delegate: RoomFinanceRepository,
    private val path: Path,
) : FinanceRepository by delegate {
    private val externalCheck = Channel<Unit>(Channel.CONFLATED)

    /** Checks for external writes immediately, for example when the window regains focus. */
    fun requestExternalCheck() {
        externalCheck.trySend(Unit)
    }

    override fun observe(): Flow<Portfolio> =
        merge(delegate.observe(), externalChanges())
            .distinctUntilChanged()

    private fun externalChanges(): Flow<Portfolio> = flow {
        val driver = BundledSQLiteDriver()
        var connection: SQLiteConnection? = null
        var knownVersion: Int? = null
        try {
            while (currentCoroutineContext().isActive) {
                if (!Files.isRegularFile(path)) {
                    delay(ExternalChangePollMillis)
                    continue
                }
                val version = try {
                    val current = connection ?: driver.open(path.toString()).also {
                        it.execSQL("PRAGMA busy_timeout = 1000")
                        it.execSQL("PRAGMA query_only = ON")
                        connection = it
                    }
                    readDataVersion(current)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    connection?.close()
                    connection = null
                    knownVersion = null
                    delay(ExternalChangePollMillis)
                    continue
                }
                if (knownVersion == null || version != knownVersion) {
                    knownVersion = version
                    emit(delegate.load())
                }
                withTimeoutOrNull(ExternalChangePollMillis) { externalCheck.receive() }
            }
        } finally {
            connection?.close()
        }
    }.flowOn(Dispatchers.IO)

    private fun readDataVersion(connection: SQLiteConnection): Int =
        connection.prepare("PRAGMA data_version").use { statement ->
            check(statement.step()) { "PRAGMA data_version não retornou resultado" }
            statement.getInt(0)
        }
}
