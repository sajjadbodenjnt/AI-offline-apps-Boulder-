package com.droidforge.ai.core.engine

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.droidforge.ai.core.common.AppLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream

enum class ApkInstallState {
    IDLE,
    NEEDS_PERMISSION,
    INSTALLING,
    PENDING_USER_CONFIRMATION,
    SUCCEEDED,
    CANCELLED,
    FAILED
}

data class ApkInstallStatus(
    val state: ApkInstallState = ApkInstallState.IDLE,
    val message: String? = null
)

class ApkInstaller(private val context: Context) {

    private val _status = MutableStateFlow(ApkInstallStatus())
    val status: StateFlow<ApkInstallStatus> = _status.asStateFlow()

    private val actionInstallResult = "${context.packageName}.ACTION_APK_INSTALL_RESULT"
    private var receiverRegistered = false

    private val installReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val statusCode = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
            val statusMsg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

            when (statusCode) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val confirmIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(Intent.EXTRA_INTENT)
                    }
                    if (confirmIntent != null) {
                        confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        ctx.startActivity(confirmIntent)
                        _status.value = ApkInstallStatus(ApkInstallState.PENDING_USER_CONFIRMATION, "Confirm installation in Android package installer")
                    }
                }
                PackageInstaller.STATUS_SUCCESS -> {
                    AppLogger.info(TAG, "Android PackageInstaller confirmed installation success")
                    _status.value = ApkInstallStatus(ApkInstallState.SUCCEEDED, "Application installed successfully")
                }
                PackageInstaller.STATUS_FAILURE_ABORTED -> {
                    _status.value = ApkInstallStatus(ApkInstallState.CANCELLED, "Installation cancelled by user")
                }
                else -> {
                    val err = statusMsg ?: "Installation failed (code=$statusCode)"
                    AppLogger.error(TAG, "APK installation failed: $err")
                    _status.value = ApkInstallStatus(ApkInstallState.FAILED, err)
                }
            }
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.packageManager.canRequestPackageInstalls() else true
    }

    fun createUnknownSourcesSettingsIntent(): Intent {
        return Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun installApk(apkFile: File) {
        if (!apkFile.exists() || !apkFile.canRead()) {
            _status.value = ApkInstallStatus(ApkInstallState.FAILED, "APK file is missing or unreadable")
            return
        }

        if (!canRequestPackageInstalls()) {
            _status.value = ApkInstallStatus(ApkInstallState.NEEDS_PERMISSION, "Grant 'Install unknown apps' permission for DroidForgeAI to install built APKs")
            return
        }

        ensureReceiverRegistered()
        _status.value = ApkInstallStatus(ApkInstallState.INSTALLING, "Staging ${apkFile.name} into Android PackageInstaller...")

        try {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = installer.createSession(params)

            installer.openSession(sessionId).use { session ->
                FileInputStream(apkFile).use { input ->
                    session.openWrite("base.apk", 0, apkFile.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }

                val callbackIntent = Intent(actionInstallResult).setPackage(context.packageName)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
                session.commit(pendingIntent.intentSender)
            }
        } catch (e: Exception) {
            AppLogger.warn(TAG, "PackageInstaller session failed, falling back to FileProvider ACTION_VIEW: ${e.message}")
            launchFileProviderInstaller(apkFile)
        }
    }

    private fun launchFileProviderInstaller(apkFile: File) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            _status.value = ApkInstallStatus(ApkInstallState.PENDING_USER_CONFIRMATION, "Opened Android Package Installer via FileProvider")
        } catch (e: Exception) {
            _status.value = ApkInstallStatus(ApkInstallState.FAILED, e.message ?: "Unable to launch package installer")
        }
    }

    private fun ensureReceiverRegistered() {
        if (receiverRegistered) return
        ContextCompat.registerReceiver(context, installReceiver, IntentFilter(actionInstallResult), ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
    }

    fun release() {
        if (receiverRegistered) {
            try { context.unregisterReceiver(installReceiver) } catch (_: Exception) {}
            receiverRegistered = false
        }
    }

    companion object {
        private const val TAG = "ApkInstaller"
    }
}
