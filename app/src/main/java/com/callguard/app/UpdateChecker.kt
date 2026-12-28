package com.callguard.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Checks the latest public GitHub release of CallGuard and opens the APK
 * download link in the phone browser.
 */
object UpdateChecker {
    private const val REPO = "muddsarnaeemsiddiqi/CallGuard"
    private const val API_URL = "https://api.github.com/repos/$REPO/releases/latest"

    sealed class Result {
        data class Newer(val version: String, val downloadUrl: String) : Result()
        data class UpToDate(val version: String) : Result()
        object Failed : Result()
    }

    fun currentVersion(ctx: Context): String {
        return try {
            val pm = ctx.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(ctx.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(ctx.packageName, 0)
            }
            info.versionName ?: "0"
        } catch (_: Exception) {
            "0"
        }
    }

    fun check(ctx: Context, onResult: (Result) -> Unit) {
        val app = ctx.applicationContext
        val main = Handler(Looper.getMainLooper())
        Thread {
            val result = try {
                fetch(app)
            } catch (_: Exception) {
                Result.Failed
            }
            main.post { onResult(result) }
        }.start()
    }

    private fun fetch(ctx: Context): Result {
        val conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "CallGuard-Android")
        }
        try {
            if (conn.responseCode != 200) return Result.Failed
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name").trim()
            val pageUrl = json.optString("html_url")
            var apkUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url")
                        break
                    }
                }
            }
            val latest = tag.removePrefix("v").removePrefix("V")
            val current = currentVersion(ctx)
            return if (isNewer(latest, current)) {
                Result.Newer(latest, apkUrl ?: pageUrl)
            } else {
                Result.UpToDate(current)
            }
        } finally {
            conn.disconnect()
        }
    }

    fun isNewer(latest: String, current: String): Boolean {
        fun parts(s: String): List<Int> =
            s.split(".").mapNotNull { it.trim().takeWhile(Char::isDigit).toIntOrNull() }
        val a = parts(latest)
        val b = parts(current)
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    fun openInBrowser(ctx: Context, url: String) {
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            // No browser installed.
        }
    }
}
