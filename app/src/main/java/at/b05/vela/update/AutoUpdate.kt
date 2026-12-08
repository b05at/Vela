package at.b05.vela.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Automatische Updates: einmal täglich auf GitHub nach einer neuen Version suchen, herunterladen und
 * über den PackageInstaller einspielen. Ab Android 12 geht das ohne Rückfrage, sobald Vela sich einmal
 * selbst aktualisiert hat. Will Android doch eine Bestätigung, merkt sich Vela das und zeigt
 * am Startbildschirm „Update installieren“.
 */
object AutoUpdate {

    private const val PREFS = "vela_update"
    private const val WORK = "vela-auto-update"

    /** Bestätigung, die Android für die Installation verlangt (null = nichts offen). */
    var pendingConfirm by mutableStateOf<Intent?>(null)
        internal set
    var pendingVersion by mutableStateOf<String?>(null)
        internal set
    var lastMessage by mutableStateOf<String?>(null)
        internal set

    fun isEnabled(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("auto", true)

    fun setEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("auto", on).apply()
        schedule(ctx)
    }

    private val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun schedule(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        if (!isEnabled(ctx)) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val req = PeriodicWorkRequestBuilder<UpdateWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInitialDelay(15, TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** Sofort prüfen und installieren (Knopf in den Einstellungen). */
    fun runNow(ctx: Context) {
        val req = OneTimeWorkRequestBuilder<UpdateWorker>().setConstraints(constraints).build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("$WORK-now", ExistingWorkPolicy.REPLACE, req)
    }

    /** Spielt die APK per PackageInstaller-Sitzung ein (ohne Rückfrage, wo Android es erlaubt). */
    fun installSession(ctx: Context, apk: File, version: String) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("vela.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(ctx, InstallResultReceiver::class.java).putExtra("version", version)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            val pending = PendingIntent.getBroadcast(ctx, id, intent, flags)
            session.commit(pending.intentSender)
        }
    }
}

class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        return try {
            val updater = Updater(ctx)
            val info = updater.check() ?: return Result.success()
            val file = updater.download(info) { }
            AutoUpdate.installSession(ctx, file, info.version)
            Result.success()
        } catch (e: Exception) {
            AutoUpdate.lastMessage = "Automatisches Update fehlgeschlagen: ${e.message}"
            Result.retry()
        }
    }
}

/** Ergebnis der Installation. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                AutoUpdate.pendingConfirm = confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                AutoUpdate.pendingVersion = intent.getStringExtra("version")
            }
            PackageInstaller.STATUS_SUCCESS -> {
                AutoUpdate.pendingConfirm = null
                AutoUpdate.lastMessage = null
            }
            else -> {
                AutoUpdate.lastMessage = "Update fehlgeschlagen: " +
                    (intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "unbekannter Fehler")
            }
        }
    }
}
