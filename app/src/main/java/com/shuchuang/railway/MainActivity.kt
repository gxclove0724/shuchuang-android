package com.shuchuang.railway

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var web: WebView
    private var downloadId = -1L
    private var receiverRegistered = false
    private var pendingInstallUri: Uri? = null

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id != downloadId) return
            val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val apkUri = manager.getUriForDownloadedFile(id)
            if (apkUri == null) {
                runOnUiThread { web.evaluateJavascript("window.onUpdateError('下载失败，请稍后重试')", null) }
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
                pendingInstallUri = apkUri
                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            } else {
                launchInstaller(apkUri)
            }
        }
    }

    @Suppress("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = true
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(UpdateBridge(), "ShuChuangUpdate")
        web.setBackgroundColor(android.graphics.Color.rgb(244, 247, 252))
        setContentView(web)

        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(downloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(downloadReceiver, filter)
        }
        receiverRegistered = true

        if (savedInstanceState == null) {
            web.loadUrl("file:///android_asset/index.html")
        } else {
            web.restoreState(savedInstanceState)
        }
    }

    inner class UpdateBridge {
        @JavascriptInterface
        fun currentVersion(): String {
            return packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.2"
        }

        @JavascriptInterface
        fun checkForUpdate() {
            thread {
                var connection: HttpURLConnection? = null
                try {
                    connection = URL("https://api.github.com/repos/gxclove0724/shuchuang-android/releases/latest")
                        .openConnection() as HttpURLConnection
                    connection.connectTimeout = 15000
                    connection.readTimeout = 15000
                    connection.setRequestProperty("Accept", "application/vnd.github+json")
                    connection.setRequestProperty("User-Agent", "ShuChuang-Android")
                    val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    val latest = json.optString("tag_name").removePrefix("v")
                    val notes = json.optString("body", "暂无更新说明")
                    val assets = json.optJSONArray("assets")
                    var apkUrl = ""
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.getJSONObject(i)
                            if (asset.optString("name") == "ShuChuang.apk") {
                                apkUrl = asset.optString("browser_download_url")
                                break
                            }
                        }
                    }
                    val current = currentVersion()
                    runOnUiThread {
                        web.evaluateJavascript(
                            "window.onUpdateCheck(${JSONObject.quote(current)},${JSONObject.quote(latest)},${JSONObject.quote(notes)},${JSONObject.quote(apkUrl)})",
                            null
                        )
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        web.evaluateJavascript("window.onUpdateError('检查更新失败，请检查网络连接')", null)
                    }
                } finally {
                    connection?.disconnect()
                }
            }
        }

        @JavascriptInterface
        fun downloadUpdate(url: String) {
            runOnUiThread {
                try {
                    val uri = Uri.parse(url)
                    val allowedHosts = setOf("github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com")
                    if (uri.scheme != "https" || uri.host !in allowedHosts ||
                        !uri.path.orEmpty().contains("/releases/download/")) {
                        web.evaluateJavascript("window.onUpdateError('更新地址不安全')", null)
                        return@runOnUiThread
                    }
                    val request = DownloadManager.Request(uri)
                        .setTitle("枢创更新包")
                        .setDescription("正在下载新版 APK")
                        .setMimeType("application/vnd.android.package-archive")
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalFilesDir(
                            this@MainActivity,
                            android.os.Environment.DIRECTORY_DOWNLOADS,
                            "ShuChuang-update.apk"
                        )
                    downloadId = (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                    web.evaluateJavascript("window.onUpdateDownloadStarted()", null)
                } catch (e: Exception) {
                    web.evaluateJavascript("window.onUpdateError('无法开始下载')", null)
                }
            }
        }
    }

    private fun launchInstaller(uri: Uri) {
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(installIntent)
    }

    override fun onResume() {
        super.onResume()
        val uri = pendingInstallUri
        if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.canRequestPackageInstalls()) {
            pendingInstallUri = null
            launchInstaller(uri)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        web.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        if (receiverRegistered) unregisterReceiver(downloadReceiver)
        web.removeJavascriptInterface("ShuChuangUpdate")
        web.destroy()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}