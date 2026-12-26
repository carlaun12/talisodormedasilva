package com.clearly.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.clearly.MainActivity
import com.clearly.R
import com.clearly.domain.FinanceRepository
import com.clearly.domain.GetUpcomingPayments
import com.clearly.domain.SourceKey
import com.clearly.domain.SourceType
import com.clearly.domain.UpcomingPayment
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject

private const val CHANNEL_ID = "payment-reminders"
private const val SOURCE_TYPE = "source-type"
private const val SOURCE_ID = "source-id"
private const val DUE_DAY = "due-day"
private const val LEAD_DAYS = "lead-days"

private fun sourceKeyTag(key: SourceKey): String = "source:${key.type.name}:${key.id}"

class ReminderScheduler @Inject constructor(@ApplicationContext private val context: Context) {
    fun cancel(key: SourceKey) {
        WorkManager.getInstance(context).cancelAllWorkByTag(sourceKeyTag(key))
    }

    fun refresh() {
        val work = WorkManager.getInstance(context)
        work.enqueueUniquePeriodicWork(
            "check-payment-reminders", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ScheduleReminderWorker>(1, TimeUnit.DAYS).build(),
        )
        work.enqueueUniqueWork(
            "refresh-payment-reminders", ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<ScheduleReminderWorker>().build(),
        )
    }
}

@HiltWorker
class ScheduleReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val repository: FinanceRepository,
    private val upcoming: GetUpcomingPayments,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        if (!applicationContext.canNotify()) return Result.success()
        val now = ZonedDateTime.now()
        val today = now.toLocalDate()
        val portfolio = repository.load()
        val unmuted = portfolio.sources.filterNot { it.muted }.map { it.key }.toSet()
        upcoming(portfolio, today.plusDays(1), today.plusDays(45))
            .filter { it.source in unmuted }
            .forEach { payment ->
                schedule(payment, 3, now)
                schedule(payment, 1, now)
            }
        return Result.success()
    }

    private fun schedule(payment: UpcomingPayment, daysBefore: Int, now: ZonedDateTime) {
        val reminderDate = payment.date.minusDays(daysBefore.toLong())
        if (reminderDate < now.toLocalDate()) return
        val scheduled = reminderDate.atTime(LocalTime.of(9, 0)).atZone(now.zone)
        val delay = Duration.between(now, scheduled).toMillis().coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<PaymentReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(sourceKeyTag(payment.source))
            .setInputData(workDataOf(
                SOURCE_TYPE to payment.source.type.name, SOURCE_ID to payment.source.id,
                DUE_DAY to payment.date.toEpochDay(), LEAD_DAYS to daysBefore,
            )).build()
        val name = "payment:${payment.source.type}:${payment.source.id}:${payment.date}:$daysBefore"
        WorkManager.getInstance(applicationContext).enqueueUniqueWork(name, ExistingWorkPolicy.KEEP, request)
    }
}

@HiltWorker
class PaymentReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val repository: FinanceRepository,
    private val upcoming: GetUpcomingPayments,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val type = inputData.getString(SOURCE_TYPE)?.let(SourceType::valueOf) ?: return Result.failure()
        val id = inputData.getLong(SOURCE_ID, 0)
        val daysBefore = inputData.getInt(LEAD_DAYS, 0)
        val due = LocalDate.ofEpochDay(inputData.getLong(DUE_DAY, 0))
        val today = LocalDate.now()
        if (today != due.minusDays(daysBefore.toLong()) || !applicationContext.canNotify()) {
            return Result.success()
        }

        val key = SourceKey(type, id)
        val portfolio = repository.load()
        val source = portfolio.sources.find { it.key == key } ?: return Result.success()
        if (source.muted || upcoming(portfolio, due, due).none { it.source == key }) return Result.success()

        val context = applicationContext
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Lembretes de pagamento", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val intent = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.symbol_notifications)
            .setContentTitle(source.name)
            .setContentText(if (daysBefore == 1) "Pagamento vence amanhã" else "Pagamento vence em $daysBefore dias")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        val tag = "${type.name}:$id:$due"
        if (context.canNotify() && recordDelivery(context, today, "$tag:$daysBefore")) {
            manager.notify(tag, daysBefore, notification)
        }
        return Result.success()
    }

    companion object {
        @Synchronized
        private fun recordDelivery(context: Context, date: LocalDate, key: String): Boolean {
            val delivery = context.getSharedPreferences("reminder-delivery", Context.MODE_PRIVATE)
            val sent = if (delivery.getString("date", null) == date.toString()) {
                delivery.getStringSet("sent", emptySet()).orEmpty()
            } else emptySet()
            if (key in sent) return false
            return delivery.edit().putString("date", date.toString()).putStringSet("sent", sent + key).commit()
        }
    }
}

private fun Context.canNotify(): Boolean =
    (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
        this, Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED) && NotificationManagerCompat.from(this).areNotificationsEnabled()
