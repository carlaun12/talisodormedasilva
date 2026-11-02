package com.talisodormedasilva.platform

import android.app.Application
import android.net.Uri
import com.talisodormedasilva.data.local.FinancialDatabase
import com.talisodormedasilva.data.local.RoomFinancialItemRepository
import com.talisodormedasilva.domain.FinancialItemRepository
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CalendarApplication : Application() {
    private val database by lazy { FinancialDatabase.open(this) }

    val repository: FinancialItemRepository by lazy {
        RoomFinancialItemRepository(database.financialItems())
    }

    suspend fun exportDatabase(destination: Uri): Unit = withContext(Dispatchers.IO) {
        val snapshot = File(cacheDir, "financial-calendar-${UUID.randomUUID()}.db")
        try {
            val escapedPath = snapshot.absolutePath.replace("'", "''")
            database.openHelper.writableDatabase.execSQL("VACUUM INTO '$escapedPath'")

            val output = contentResolver.openOutputStream(destination, "w")
                ?: throw IOException("Could not open the selected destination")
            output.buffered().use { stream ->
                snapshot.inputStream().buffered().use { input -> input.copyTo(stream) }
            }
        } finally {
            snapshot.delete()
        }
        Unit
    }
}
