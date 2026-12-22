package com.flashshare.app

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(val version: String, val apkUrl: String, val fileName: String)

object ReleaseUpdater {
    private const val API_URL =
        "https://api.github.com/repos/tareq112103-sketch/FLASH-SHARE/releases/latest"

    fun checkLatest(context: Context): ReleaseInfo? {
        return try {
            val connection = (URL(API_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            }
            try {
                if (connection.responseCode == HttpURLConnection.HTTP_NOT_FOUND) return ReleaseInfo("", "", "")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
                val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                val latestTag = release.optString("tag_name").removePrefix("v")
                val current = context.packageManager.getPackageInfo(context.packageName, 0)
                    .versionName.orEmpty().removePrefix("v")
                val assetList = release.optJSONArray("assets") ?: return null
                var apkUrl: String? = null
                var apkName = "FLASH-SHARE-update.apk"
                for (i in 0 until assetList.length()) {
                    val asset = assetList.getJSONObject(i)
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url")
                        apkName = name
                        break
                    }
                }
                if (apkUrl.isNullOrBlank() || compareVersions(latestTag, current) <= 0) null
                else ReleaseInfo(latestTag, apkUrl, apkName)
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    fun download(context: Context, release: ReleaseInfo) {
        val request = DownloadManager.Request(Uri.parse(release.apkUrl))
            .setTitle("FLASH SHARE ${release.version}")
            .setDescription("Downloading update from GitHub Releases")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(
                context, Environment.DIRECTORY_DOWNLOADS, release.fileName
            )
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.enqueue(request)
    }

    private fun compareVersions(a: String, b: String): Int {
        val left = a.split(".", "-", "+").map { it.toIntOrNull() ?: 0 }
        val right = b.split(".", "-", "+").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(left.size, right.size)) {
            val x = left.getOrElse(i) { 0 }
            val y = right.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }
}
