package com.hridoyit.filemanager.tools

import android.app.AppOpsManager
import android.app.PendingIntent
import android.app.usage.StorageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Process
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.Control
import com.hridoyit.filemanager.data.FileKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class AppItem(
    val packageName: String,
    val label: String,
    val version: String,
    /** With its data when the user allows us to ask Android, otherwise only the APK. */
    val size: Long,
    val isSystem: Boolean,
    val info: ApplicationInfo,
) {
    val files: List<File> get() = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).filterNotNull().map(::File)
}

object Apps {

    @Suppress("DEPRECATION")
    fun canSeeSizes(context: Context): Boolean {
        val manager = context.getSystemService(AppOpsManager::class.java)
        val answer = manager.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return answer == AppOpsManager.MODE_ALLOWED
    }

    suspend fun list(context: Context): List<AppItem> = withContext(Dispatchers.IO) {
        val packages = context.packageManager
        val stats = if (canSeeSizes(context)) context.getSystemService(StorageStatsManager::class.java) else null
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        packages.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .map { info ->
                val apk = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).filterNotNull().sumOf { File(it).length() }
                val full = runCatching {
                    stats?.queryStatsForPackage(info.storageUuid, info.packageName, Process.myUserHandle())
                        // For apps that came with the phone Android leaves out the APK itself.
                        ?.let { maxOf(it.appBytes, apk) + it.dataBytes }
                }.getOrNull()
                AppItem(
                    packageName = info.packageName,
                    label = info.loadLabel(packages).toString(),
                    version = runCatching { packages.getPackageInfo(info.packageName, 0).versionName }.getOrNull().orEmpty(),
                    size = full ?: apk,
                    isSystem = info.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                    info = info,
                )
            }
            .sortedByDescending { it.size }
    }

    /** One APK, or an .apks file when Android keeps the app in several parts. */
    fun backup(app: AppItem, control: Control, step: (Float) -> Unit): File {
        val name = "${app.label} ${app.version}".replace(Regex("[/\\\\:*?\"<>|\\p{Cntrl}]"), "_").trim()
        val files = app.files
        val total = files.sumOf { it.length() }.coerceAtLeast(1)
        var done = 0L
        fun send(file: File, output: java.io.OutputStream) = file.inputStream().use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                control.check()
                val count = input.read(buffer)
                if (count < 0) break
                output.write(buffer, 0, count)
                done += count
                step(done.toFloat() / total)
            }
        }
        val single = files.singleOrNull()
        return Made.write(Made.folder(FileKind.APK), if (single != null) "$name.apk" else "$name.apks") { target ->
            if (single != null) {
                target.outputStream().use { send(single, it) }
            } else {
                ZipOutputStream(target.outputStream().buffered()).use { zip ->
                    zip.setLevel(1)
                    files.forEach {
                        zip.putNextEntry(ZipEntry(it.name))
                        send(it, zip)
                        zip.closeEntry()
                    }
                }
            }
        }
    }

    /** Installs an app that comes in several parts. Android still asks the user. */
    fun installParts(context: Context, file: File, control: Control, step: (Float) -> Unit) {
        val installer = context.packageManager.packageInstaller
        val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
        val session = installer.openSession(id)
        try {
            ZipFile(file).use { zip ->
                val parts = zip.entries().toList().filter { it.name.endsWith(".apk", true) }
                if (parts.isEmpty()) throw ToolException(R.string.bad_archive)
                parts.forEachIndexed { index, part ->
                    control.check()
                    zip.getInputStream(part).use { input ->
                        session.openWrite("part$index", 0, part.size).use { output ->
                            input.copyTo(output)
                            session.fsync(output)
                        }
                    }
                    step((index + 1f) / parts.size)
                }
            }
            val action = "${context.packageName}.INSTALL_RESULT"
            ContextCompat.registerReceiver(
                context,
                object : BroadcastReceiver() {
                    override fun onReceive(receiver: Context, intent: Intent) {
                        if (intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != id) return
                        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                                    ?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> context.unregisterReceiver(this)
                            else -> {
                                Toast.makeText(context, R.string.failed, Toast.LENGTH_SHORT).show()
                                context.unregisterReceiver(this)
                            }
                        }
                    }
                },
                IntentFilter(action),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val answer = PendingIntent.getBroadcast(context, id, Intent(action).setPackage(context.packageName), flags)
            session.commit(answer.intentSender)
        } catch (error: Exception) {
            session.abandon()
            throw error
        } finally {
            session.close()
        }
    }
}
