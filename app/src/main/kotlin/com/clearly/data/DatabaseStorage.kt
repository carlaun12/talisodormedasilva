package com.clearly.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.system.Os
import androidx.core.content.ContextCompat
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal const val ClearlyStorageFolder = "carlaun46/talisodormedasilva"
private const val MirrorName = "clearly.db"
private const val MirrorDigestPreference = "mirror_digest"

internal fun hasClearlyStorageAccess(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
    }

data class DatabaseStorageState(val mirroring: Boolean, val mirrorOutdated: Boolean = false)

@Singleton
class DatabaseStorage @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: ClearlyDatabase,
) {
    private val preferences = context.getSharedPreferences("clearly-storage", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val status = MutableStateFlow(DatabaseStorageState(preferences.getBoolean("mirroring", false)))
    val state = status.asStateFlow()

    suspend fun setMirroring(enabled: Boolean) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (enabled == status.value.mirroring) return@withLock
            if (enabled) updateMirror(preserveExisting = true)
            check(preferences.edit().putBoolean("mirroring", enabled).commit())
            status.value = DatabaseStorageState(enabled)
        }
    }

    suspend fun refreshMirror(preserveExisting: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!status.value.mirroring) return@withLock true
            try {
                updateMirror(preserveExisting)
                status.value = DatabaseStorageState(mirroring = true)
                true
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                status.value = DatabaseStorageState(mirroring = true, mirrorOutdated = true)
                false
            }
        }
    }

    suspend fun export() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val file = databaseFile(sharedDirectory(), backupName())
            writeBackup(file)
        }
    }

    private suspend fun updateMirror(preserveExisting: Boolean) {
        val directory = sharedDirectory()
        val mirror = databaseFile(directory, MirrorName)
        val existingDigest = mirror.takeIf { it.exists() }?.let(::fileDigest)
        val knownDigest = preferences.getString(MirrorDigestPreference, null)
        if (existingDigest != null && (existingDigest != knownDigest || preserveExisting)) {
            check(preserveExisting)
            copyAtomically(mirror, databaseFile(directory, backupName()))
        }
        writeBackup(mirror)
        check(preferences.edit().putString(MirrorDigestPreference, fileDigest(mirror)).commit())
    }

    private fun fileDigest(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var size = input.read(buffer)
            while (size != -1) {
                digest.update(buffer, 0, size)
                size = input.read(buffer)
            }
        }
        return android.util.Base64.encodeToString(digest.digest(), android.util.Base64.NO_WRAP)
    }

    suspend fun restore(uri: Uri) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val restored = withStagingDatabase { name, file ->
                checkNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                    file.outputStream().use { input.copyTo(it) }
                }
                SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { imported ->
                    check(imported.version in 1..ClearlySchemaVersion)
                    imported.rawQuery("PRAGMA quick_check", null).use { result ->
                        check(result.moveToFirst() && result.getString(0) == "ok" && !result.moveToNext())
                    }
                }
                val imported = clearlyDatabaseBuilder(context, name).build()
                try {
                    readRecords(imported)
                } finally {
                    imported.close()
                }
            }
            writeRecords(database, restored, replace = true)
        }
    }

    @Suppress("DEPRECATION")
    private fun sharedDirectory(): File {
        check(hasClearlyStorageAccess(context))
        val directory = File(Environment.getExternalStorageDirectory().canonicalFile, ClearlyStorageFolder)
        check(directory.canonicalFile == directory)
        check(directory.isDirectory || directory.mkdirs())
        return directory
    }

    private fun databaseFile(directory: File, name: String): File = File(directory, name).also {
        check(it.canonicalFile == it && (!it.exists() || it.isFile))
    }

    private fun backupName(): String {
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("uuuu-MM-dd_HH-mm-ss"))
        return "clearly-backup-$timestamp-${UUID.randomUUID().toString().take(8)}.db"
    }

    private suspend fun writeBackup(target: File) {
        val records = readRecords(database)
        withStagingDatabase { name, file ->
            val snapshot = clearlyDatabaseBuilder(context, name)
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .build()
            try {
                writeRecords(snapshot, records)
            } finally {
                snapshot.close()
            }
            copyAtomically(file, target)
        }
    }

    private fun copyAtomically(source: File, target: File) {
        val temporary = File.createTempFile(".clearly-", ".tmp", checkNotNull(target.parentFile))
        try {
            source.inputStream().use { input ->
                FileOutputStream(temporary).use { output ->
                    input.copyTo(output)
                    output.fd.sync()
                }
            }
            Os.rename(temporary.path, target.path)
        } finally {
            temporary.delete()
        }
    }

    private suspend fun <T> withStagingDatabase(action: suspend (String, File) -> T): T {
        val name = "clearly-transfer-${UUID.randomUUID()}.db"
        val file = context.getDatabasePath(name)
        check(file.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        try {
            return action(name, file)
        } finally {
            context.deleteDatabase(name)
        }
    }
}

private data class DatabaseRecords(
    val loans: List<LoanEntity>,
    val cards: List<CardEntity>,
    val recurring: List<RecurringEntity>,
    val payments: List<PaymentEntity>,
    val entries: List<LedgerEntryEntity>,
    val accounts: List<LedgerAccountEntity>,
    val setup: List<SetupEntity>,
)

private suspend fun readRecords(database: ClearlyDatabase): DatabaseRecords = database.withTransaction {
    val dao = database.financeDao()
    DatabaseRecords(
        dao.loans(), dao.cards(), dao.recurring(), dao.payments(),
        dao.ledgerEntries(), dao.accounts(), dao.setup(),
    )
}

private suspend fun writeRecords(database: ClearlyDatabase, records: DatabaseRecords, replace: Boolean = false) {
    database.withTransaction {
        val dao = database.financeDao()
        if (replace) {
            dao.deletePayments()
            dao.deleteRecurring()
            dao.deleteCards()
            dao.deleteLoans()
            dao.deleteLedgerEntries()
            dao.deleteAccounts()
            dao.deleteSetup()
        }
        dao.insertLoans(records.loans)
        dao.insertCards(records.cards)
        dao.insertRecurring(records.recurring)
        dao.insertPayments(records.payments)
        dao.insertLedgerEntries(records.entries)
        dao.insertAccounts(records.accounts)
        dao.insertSetup(records.setup)
    }
}
