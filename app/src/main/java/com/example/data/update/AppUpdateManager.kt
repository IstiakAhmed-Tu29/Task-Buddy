package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.data.model.AppUpdateInfo
import com.example.data.model.FirestoreAppVersionConfig

/**
 * APP RELEASE & UPDATE CONFIGURATION GUIDE
 * ========================================
 * When publishing a new release of Daily Task Manager:
 *
 * 1. Update the local Android build version in `/app/build.gradle.kts`:
 *    - Increment `versionCode` (e.g., 1 -> 2)
 *    - Update `versionName` (e.g., "1.0" -> "1.1.0")
 *
 * 2. Publish the new version metadata in Firestore (`ai-studio-android-dailytas-...` database):
 *    - Collection: `appConfig`
 *    - Document ID: `android`
 *    - Fields:
 *      - `latestVersionCode` (number): 2
 *      - `latestVersionName` (string): "1.1.0"
 *      - `releaseNotes` (string): "Summary of new features and fixes"
 *      - `downloadUrl` (string): Direct APK or Google Play listing URL (optional)
 *      - `mandatory` (boolean): false
 *
 * Offline-first behavior:
 * If the device is offline or the `appConfig/android` document has not been created yet,
 * version checking exits silently so offline usage is never interrupted or blocked.
 */
object AppUpdateManager {

    fun evaluateUpdate(
        remoteConfig: FirestoreAppVersionConfig?,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): AppUpdateInfo? {
        if (remoteConfig == null) return null
        val remoteCode = remoteConfig.latestVersionCode.toInt().coerceAtLeast(0)
        val hasNewerCode = remoteCode > currentVersionCode
        val hasNewerSemVer = compareVersionNames(remoteConfig.latestVersionName, currentVersionName) > 0
        if (!hasNewerCode && !hasNewerSemVer) return null

        return AppUpdateInfo(
            currentVersionCode = currentVersionCode,
            currentVersionName = currentVersionName,
            latestVersionCode = remoteCode.coerceAtLeast(currentVersionCode),
            latestVersionName = remoteConfig.latestVersionName.ifBlank { currentVersionName },
            releaseNotes = remoteConfig.releaseNotes.ifBlank {
                "Bug fixes, stability improvements, and smoother task sync."
            },
            downloadUrl = remoteConfig.downloadUrl.trim(),
            isMandatory = remoteConfig.mandatory
        )
    }

    fun compareVersionNames(remote: String, current: String): Int {
        val remoteParts = remote.trim().removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
        val currentParts = current.trim().removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }
        return 0
    }

    fun openUpdateAction(context: Context, downloadUrl: String): Boolean {
        val targetUrl = downloadUrl.trim().ifBlank {
            "https://play.google.com/store/apps/details?id=${context.packageName}"
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
