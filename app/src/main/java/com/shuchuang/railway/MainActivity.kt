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
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var web: WebView
    private var downloadId: Long = -1L
    private var receiverRegistered = false
    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id != downloadId) return
            val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val apkUri = manager.getUriForDownloadedFile(id)
            if (apkUri != null) {
                val install = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                    pendingInstallUri = apkUri
                } else startActivity(install)
            } else runOnUiThread { web.evaluateJavascript("window.onUpdateError('下载失败，请稍后重试')", null) }
        }
    }
    private var pendingInstallUri: Uri? = null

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
        if (Build.VERSION.SDK_INT >= 33) {\n            registerReceiver(downloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED)\n        } else {\n            @Suppress("DEPRECATION")\n            registerReceiver(downloadReceiver, filter)\n        }
        receiverRegistered = true
        if (savedInstanceState == null) web.loadUrl("file:///android_asset/index.html") else web.restoreState(savedInstanceState)
    }

    inner class UpdateBridge {
        @JavascriptInterface fun currentVersion(): String = packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.2"
        @JavascriptInterface fun checkForUpdate() {
            thread {
                try {
                    val connection = (URL("https://api.github.com/repos/gxclove0724/shuchuang-android/releases/latest").openConnection() as HttpURLConnection)
                    connection.connectTimeout = 12000
                    connection.readTimeout = 12000
                    connection.setRequestProperty("Accept", "application/vnd.github+json")
                    val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    connection.disconnect()
                    val latest = json.optString("tag_name").removePrefix("v")
                    val notes = json.optString("body", "暂无更新说明")
                    val assets = json.optJSONArray("assets")
                    var apkUrl = ""
                    if (assets != null) for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        if (asset.optString("name") == "ShuChuang.apk") apkUrl = asset.optString("browser_download_url")
                    }
                    val current = currentVersion()
                    runOnUiThread {
                        val payload = JSONObject().put("current", current).put("latest", latest).put("notes", notes).put("apkUrl", apkUrl)
                        web.evaluateJavascript("window.onUpdateCheck(${JSONObject.quote(current)},${JSONObject.quote(latest)},${JSONObject.quote(notes)},${JSONObject.quote(apkUrl)})", null)
                    }
                } catch (e: Exception) {
                    runOnUiThread { web.evaluateJavascript("window.onUpdateError('检查更新失败，请检查网络连接')", null) }
                }
            }
        }
        @JavascriptInterface fun downloadUpdate(url: String) {
            runOnUiThread {
                try {
                    val uri = Uri.parse(url)
                    if (uri.scheme != "https" || (uri.host != "github.com" && uri.host != "objects.githubusercontent.com" && uri.host != "release-assets.githubusercontent.com")) {
                        web.evaluateJavascript("window.onUpdateError('更新地址不安全')", null); return@runOnUiThread
                    }
                    val request = DownloadManager.Request(uri).setTitle("枢创更新包").setDescription("正在下载新版 APK")
                        .setMimeType("application/vnd.android.package-archive")
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalFilesDir(this@MainActivity, android.os.Environment.DIRECTORY_DOWNLOADS, "ShuChuang-update.apk")
                    downloadId = (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                    web.evaluateJavascript("window.onUpdateDownloadStarted()", null)
                } catch (e: Exception) { web.evaluateJavascript("window.onUpdateError('无法开始下载')", null) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val uri = pendingInstallUri
        if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && packageManager.canRequestPackageInstalls()) {
            pendingInstallUri = null
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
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
