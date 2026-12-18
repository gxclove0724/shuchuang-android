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
import java.net.CookieHandler
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.URLEncoder
import org.json.JSONObject
import org.json.JSONArray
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

        @JavascriptInterface
        fun queryTickets(fromCode: String, toCode: String, date: String) {
            thread {
                try {
                    val result = fetch12306Tickets(fromCode, toCode, date)
                    val payload = JSONObject.quote(result)
                    runOnUiThread { web.evaluateJavascript("window.onRailQueryResult($payload)", null) }
                } catch (e: Exception) {
                    val message = JSONObject.quote("12306 查询暂不可用：" + (e.message ?: "请稍后重试"))
                    runOnUiThread { web.evaluateJavascript("window.onRailQueryError($message)", null) }
                }
            }
        }
    }

    private fun fetch12306Tickets(fromCode: String, toCode: String, date: String): String {
        require(fromCode.matches(Regex("[A-Z]{3}")) && toCode.matches(Regex("[A-Z]{3}"))) { "车站代码无效" }
        require(date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) { "请选择有效日期" }
        val previousCookieHandler = CookieHandler.getDefault()
        val cookieManager = CookieManager(null, CookiePolicy.ACCEPT_ALL)
        CookieHandler.setDefault(cookieManager)
        try {
            val initUrl = "https://kyfw.12306.cn/otn/leftTicket/init?linktypeid=dc"
            fun get(url: String, referer: String): String {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 20000
                connection.instanceFollowRedirects = true
                connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36")
                connection.setRequestProperty("Accept", "application/json,text/javascript,*/*;q=0.8")
                connection.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                connection.setRequestProperty("Referer", referer)
                try {
                    val status = connection.responseCode
                    val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                    val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                    if (status !in 200..299) throw IllegalStateException("12306 返回 HTTP $status")
                    return body
                } finally {
                    connection.disconnect()
                }
            }
            get(initUrl, "https://www.12306.cn/index/")
            val params = "leftTicketDTO.train_date=" + URLEncoder.encode(date, "UTF-8") +
                "&leftTicketDTO.from_station=" + URLEncoder.encode(fromCode, "UTF-8") +
                "&leftTicketDTO.to_station=" + URLEncoder.encode(toCode, "UTF-8") +
                "&purpose_codes=ADULT"
            val body = get("https://kyfw.12306.cn/otn/leftTicket/queryG?$params", initUrl)
            val root = JSONObject(body)
            if (!root.optBoolean("status")) {
                val messages = root.optJSONArray("messages")
                val detail = if (messages != null && messages.length() > 0) messages.optString(0) else "12306 未返回可用查询结果"
                throw IllegalStateException(detail)
            }
            val data = root.optJSONObject("data") ?: throw IllegalStateException("12306 返回数据格式异常")
            val sourceRows = data.optJSONArray("result") ?: JSONArray()
            val stationMap = data.optJSONObject("map") ?: JSONObject()
            val output = JSONArray()
            fun field(parts: List<String>, index: Int): String = parts.getOrNull(index)?.takeIf { it.isNotBlank() } ?: "—"
            for (i in 0 until sourceRows.length()) {
                val parts = sourceRows.optString(i).split("|")
                if (parts.size < 33) continue
                val item = JSONObject()
                item.put("train", field(parts, 3))
                item.put("from", stationMap.optString(field(parts, 6), field(parts, 6)))
                item.put("to", stationMap.optString(field(parts, 7), field(parts, 7)))
                item.put("depart", field(parts, 8))
                item.put("arrive", field(parts, 9))
                item.put("duration", field(parts, 10))
                item.put("secondClass", field(parts, 30))
                item.put("firstClass", field(parts, 31))
                item.put("business", field(parts, 32))
                item.put("softSleeper", field(parts, 23))
                item.put("hardSleeper", field(parts, 28))
                item.put("hardSeat", field(parts, 29))
                item.put("noSeat", field(parts, 26))
                output.put(item)
            }
            return output.toString()
        } finally {
            CookieHandler.setDefault(previousCookieHandler)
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