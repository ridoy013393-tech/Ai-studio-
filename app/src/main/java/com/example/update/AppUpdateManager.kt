package com.example.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.example.BuildConfig
import com.example.data.local.PreferencesManager
import com.example.data.repository.NexoraRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "AppUpdateManager"
private const val INSTALL_STATUS_ACTION = "com.example.update.ACTION_INSTALL_STATUS"

class AppUpdateManager(
    private val context: Context,
    private val preferencesManager: PreferencesManager,
    private val repository: NexoraRepository,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private var activeDownloadJob: Job? = null
    private var activeCall: Call? = null
    private var activeReceiver: BroadcastReceiver? = null

    val currentVersionName: String get() = BuildConfig.VERSION_NAME
    val currentVersionCode: Long get() = BuildConfig.VERSION_CODE.toLong()
    val currentPackageName: String get() = BuildConfig.APPLICATION_ID

    fun checkForUpdates(manual: Boolean = false) {
        val current = _updateState.value
        if (current is UpdateState.Downloading ||
            current is UpdateState.Verifying ||
            current is UpdateState.InstallingPendingConfirmation
        ) {
            if (manual) _showUpdateDialog.value = true
            return
        }
        scope.launch {
            _updateState.value = UpdateState.Checking
            if (manual) _showUpdateDialog.value = true

            try {
                val configuredUrl = preferencesManager.updateMetadataUrlFlow.first().trim()
                val releaseResult: Pair<AppReleaseMetadata?, String> = when {
                    UpdateVerifier.isValidHttpsUrl(configuredUrl) -> {
                        val meta = fetchRemoteMetadata(configuredUrl).getOrThrow()
                        meta to "HTTPS Metadata Endpoint"
                    }
                    else -> {
                        val firestoreRelease = repository.fetchLatestAppRelease().getOrThrow()
                        firestoreRelease to "Firestore Release Channel"
                    }
                }

                preferencesManager.setLastUpdateCheckMs(System.currentTimeMillis())

                val release = releaseResult.first
                val sourceLabel = releaseResult.second
                if (release == null) {
                    if (manual) {
                        _updateState.value = UpdateState.UpToDate(
                            currentVersionName = currentVersionName,
                            currentVersionCode = currentVersionCode,
                            checkedAtMs = System.currentTimeMillis(),
                            sourceLabel = if (UpdateVerifier.isValidHttpsUrl(configuredUrl)) sourceLabel else "No release published yet"
                        )
                    } else {
                        _updateState.value = UpdateState.Idle
                    }
                    return@launch
                }

                if (release.expectedPackageName.isNotBlank() && release.expectedPackageName != currentPackageName) {
                    _updateState.value = UpdateState.Failed(
                        message = "Release metadata package (${release.expectedPackageName}) does not match $currentPackageName.",
                        canRetry = true,
                        release = release
                    )
                    return@launch
                }

                when (val decision = UpdateVerifier.evaluateUpdate(currentVersionCode, release)) {
                    UpdateDecision.NO_UPDATE -> {
                        _updateState.value = UpdateState.UpToDate(
                            currentVersionName = currentVersionName,
                            currentVersionCode = currentVersionCode,
                            checkedAtMs = System.currentTimeMillis(),
                            sourceLabel = sourceLabel
                        )
                    }
                    UpdateDecision.OPTIONAL_UPDATE, UpdateDecision.MANDATORY_UPDATE -> {
                        val isMandatory = decision == UpdateDecision.MANDATORY_UPDATE
                        _updateState.value = UpdateState.Available(
                            currentVersionName = currentVersionName,
                            currentVersionCode = currentVersionCode,
                            release = release,
                            isMandatory = isMandatory,
                            isPlayStoreManaged = UpdateVerifier.isInstalledFromPlayStore(appContext)
                        )
                        _showUpdateDialog.value = true
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Update check failed", e)
                if (manual) {
                    _updateState.value = UpdateState.Failed(
                        message = e.localizedMessage ?: "Failed to check for updates.",
                        canRetry = true
                    )
                } else {
                    _updateState.value = UpdateState.Idle
                }
            }
        }
    }

    private suspend fun fetchRemoteMetadata(url: String): Result<AppReleaseMetadata> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(UpdateVerifier.isValidHttpsUrl(url)) {
                    "Update metadata endpoint must be a valid HTTPS URL."
                }
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Update server returned HTTP ${response.code}")
                    }
                    val body = response.body?.string().orEmpty()
                    UpdateVerifier.parseReleaseMetadataJson(body).getOrThrow()
                }
            }
        }

    fun startDownloadAndInstall(release: AppReleaseMetadata, isMandatory: Boolean) {
        if (UpdateVerifier.isInstalledFromPlayStore(appContext)) {
            openPlayStoreUpdate(release.playStoreUrl)
            return
        }

        if (!UpdateVerifier.isValidHttpsUrl(release.downloadUrl)) {
            _updateState.value = UpdateState.Failed(
                message = "Release download URL is not a valid HTTPS APK URL (${release.downloadUrl.ifBlank { "empty" }}).",
                canRetry = false,
                release = release,
                isMandatory = isMandatory
            )
            return
        }
        if (!UpdateVerifier.isValidSha256Hex(release.sha256)) {
            _updateState.value = UpdateState.Failed(
                message = "Release SHA-256 checksum is missing or invalid. Refusing unverified APK installation.",
                canRetry = false,
                release = release,
                isMandatory = isMandatory
            )
            return
        }

        activeDownloadJob?.cancel()
        activeDownloadJob = scope.launch {
            val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
            val tempFile = File(updatesDir, "nexora_update_${release.versionCode}.apk.part")
            val targetFile = File(updatesDir, "nexora_update_${release.versionCode}.apk")
            tempFile.delete()

            try {
                _updateState.value = UpdateState.Downloading(release, 0L, release.fileSizeBytes, 0f)
                withContext(Dispatchers.IO) {
                    val request = Request.Builder().url(release.downloadUrl.trim()).get().build()
                    val call = httpClient.newCall(request)
                    activeCall = call
                    call.execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IllegalStateException("APK download failed with HTTP ${response.code}")
                        }
                        val body = response.body ?: throw IllegalStateException("Empty APK response body.")
                        val total = body.contentLength().takeIf { it > 0L } ?: release.fileSizeBytes
                        var downloaded = 0L
                        val buffer = ByteArray(16 * 1024)
                        body.byteStream().use { input ->
                            FileOutputStream(tempFile).use { output ->
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read <= 0) break
                                    output.write(buffer, 0, read)
                                    downloaded += read
                                    val progress = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                    _updateState.value = UpdateState.Downloading(release, downloaded, total, progress)
                                }
                            }
                        }
                    }
                    if (targetFile.exists()) targetFile.delete()
                    check(tempFile.renameTo(targetFile)) { "Failed to finalize downloaded APK file." }
                }

                _updateState.value = UpdateState.Verifying(release, "Verifying SHA-256 integrity...")
                val actualSha256 = withContext(Dispatchers.IO) { UpdateVerifier.computeFileSha256(targetFile) }
                if (!UpdateVerifier.verifyChecksum(actualSha256, release.sha256)) {
                    targetFile.delete()
                    _updateState.value = UpdateState.Failed(
                        message = "SHA-256 checksum mismatch! Expected ${release.sha256.take(12)}..., got ${actualSha256.take(12)}... Update aborted for security.",
                        canRetry = true,
                        release = release,
                        isMandatory = isMandatory
                    )
                    return@launch
                }

                if (release.expectedSigningSha256.isNotBlank()) {
                    _updateState.value = UpdateState.Verifying(release, "Checking package & signing compatibility...")
                }

                val compat = withContext(Dispatchers.IO) {
                    UpdateVerifier.verifyApkPackageCompatibility(
                        context = appContext,
                        apkFile = targetFile,
                        currentPackageName = currentPackageName,
                        currentVersionCode = currentVersionCode
                    )
                }

                when (compat) {
                    is ApkCompatibilityResult.Incompatible -> {
                        targetFile.delete()
                        _updateState.value = UpdateState.Failed(
                            message = compat.reason,
                            canRetry = false,
                            release = release,
                            isMandatory = isMandatory
                        )
                        return@launch
                    }
                    is ApkCompatibilityResult.Compatible -> {
                        if (release.expectedSigningSha256.isNotBlank() &&
                            compat.signingSha256 != null &&
                            !release.expectedSigningSha256.equals(compat.signingSha256, ignoreCase = true)
                        ) {
                            targetFile.delete()
                            _updateState.value = UpdateState.Failed(
                                message = "APK signing certificate does not match expected release key.",
                                canRetry = false,
                                release = release,
                                isMandatory = isMandatory
                            )
                            return@launch
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !appContext.packageManager.canRequestPackageInstalls()) {
                    _updateState.value = UpdateState.PermissionRequired(
                        release = release,
                        apkFilePath = targetFile.absolutePath,
                        verifiedSha256 = actualSha256
                    )
                    return@launch
                }

                launchPackageInstallerSession(targetFile, release, isMandatory)
            } catch (e: CancellationException) {
                tempFile.delete()
                _updateState.value = UpdateState.Available(
                    currentVersionName = currentVersionName,
                    currentVersionCode = currentVersionCode,
                    release = release,
                    isMandatory = isMandatory
                )
                throw e
            } catch (e: Exception) {
                tempFile.delete()
                Log.e(TAG, "APK update failed", e)
                _updateState.value = UpdateState.Failed(
                    message = e.localizedMessage ?: "Download or verification failed.",
                    canRetry = true,
                    release = release,
                    isMandatory = isMandatory
                )
            } finally {
                activeCall = null
            }
        }
    }

    fun cancelDownload(release: AppReleaseMetadata, isMandatory: Boolean) {
        activeCall?.cancel()
        activeDownloadJob?.cancel()
        _updateState.value = UpdateState.Available(
            currentVersionName = currentVersionName,
            currentVersionCode = currentVersionCode,
            release = release,
            isMandatory = isMandatory
        )
    }

    fun openInstallUnknownAppsSettings(activityContext: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${appContext.packageName}")
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activityContext.startActivity(intent)
    }

    fun retryInstallAfterPermission(apkFilePath: String, release: AppReleaseMetadata, isMandatory: Boolean) {
        val file = File(apkFilePath)
        if (!file.exists()) {
            startDownloadAndInstall(release, isMandatory)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !appContext.packageManager.canRequestPackageInstalls()) {
            _updateState.value = UpdateState.PermissionRequired(release, apkFilePath, release.sha256)
            return
        }
        scope.launch {
            launchPackageInstallerSession(file, release, isMandatory)
        }
    }

    private suspend fun launchPackageInstallerSession(
        apkFile: File,
        release: AppReleaseMetadata,
        isMandatory: Boolean
    ) {
        try {
            registerInstallStatusReceiver(release, isMandatory)
            _updateState.value = UpdateState.InstallingPendingConfirmation(
                release = release,
                statusMessage = "Opening Android Package Installer confirmation..."
            )

            withContext(Dispatchers.IO) {
                val installer = appContext.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(appContext.packageName)
                }
                val sessionId = installer.createSession(params)
                val session = installer.openSession(sessionId)
                session.use { s ->
                    s.openWrite("nexora_update.apk", 0, apkFile.length()).use { out ->
                        FileInputStream(apkFile).use { input ->
                            input.copyTo(out)
                        }
                        s.fsync(out)
                    }
                    val statusIntent = Intent(INSTALL_STATUS_ACTION).setPackage(appContext.packageName)
                    val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                    val sender = PendingIntent.getBroadcast(appContext, sessionId, statusIntent, pendingFlags).intentSender
                    s.commit(sender)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "PackageInstaller session failed", e)
            _updateState.value = UpdateState.Failed(
                message = "Android installer error: ${e.localizedMessage}",
                canRetry = true,
                release = release,
                isMandatory = isMandatory
            )
        }
    }

    private fun registerInstallStatusReceiver(release: AppReleaseMetadata, isMandatory: Boolean) {
        activeReceiver?.let { runCatching { appContext.unregisterReceiver(it) } }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent == null) return
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                when (status) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        val confirmIntent = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                        if (confirmIntent != null) {
                            confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            appContext.startActivity(confirmIntent)
                            _updateState.value = UpdateState.InstallingPendingConfirmation(
                                release = release,
                                statusMessage = "Confirm update in Android system installer dialog..."
                            )
                        }
                    }
                    PackageInstaller.STATUS_SUCCESS -> {
                        _updateState.value = UpdateState.InstallSucceeded(release)
                        runCatching { appContext.unregisterReceiver(this) }
                    }
                    else -> {
                        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Installation did not complete (code $status)."
                        _updateState.value = UpdateState.Failed(
                            message = msg,
                            canRetry = true,
                            release = release,
                            isMandatory = isMandatory
                        )
                        runCatching { appContext.unregisterReceiver(this) }
                    }
                }
            }
        }
        activeReceiver = receiver
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            IntentFilter(INSTALL_STATUS_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    fun openPlayStoreUpdate(playStoreUrl: String) {
        val target = playStoreUrl.takeIf { it.startsWith("https://") }
            ?: "market://details?id=${appContext.packageName}"
        runCatching {
            appContext.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            _updateState.value = UpdateState.Failed(
                message = "Could not open Google Play Store on this device.",
                canRetry = false
            )
        }
    }

    fun dismissOptionalDialog() {
        val state = _updateState.value
        val mandatory = (state as? UpdateState.Available)?.isMandatory == true ||
            (state as? UpdateState.Failed)?.isMandatory == true
        if (!mandatory) {
            _showUpdateDialog.value = false
        }
    }

    fun openDialog() {
        _showUpdateDialog.value = true
    }

    fun cleanup() {
        activeReceiver?.let { runCatching { appContext.unregisterReceiver(it) } }
        activeReceiver = null
    }
}
