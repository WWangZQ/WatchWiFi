package com.willy.watchwifi

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiEnterpriseConfig
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.net.HttpURLConnection
import java.net.URL
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "WatchWifi"
        private const val REQ_LOCATION = 1001
        private const val CONNECTIVITY_CHECK_URL = "http://connectivitycheck.gstatic.com/generate_204"
    }

    private lateinit var etSsid: EditText
    private lateinit var etIdentity: EditText
    private lateinit var etPassword: EditText
    private lateinit var etAnonIdentity: EditText
    private lateinit var spEap: Spinner
    private lateinit var spPhase2: Spinner
    private lateinit var etDomainSuffix: EditText
    private lateinit var btnDirect: Button
    private lateinit var btnApply: Button
    private lateinit var tvStatus: TextView

    private lateinit var wifiManager: WifiManager
    private lateinit var connectivityManager: ConnectivityManager

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val eapMethods = arrayOf("PEAP", "TTLS")
    private val phase2Methods = arrayOf("MSCHAPV2", "PAP", "GTC")

    private val postConnectionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == WifiManager.ACTION_WIFI_NETWORK_SUGGESTION_POST_CONNECTION) {
                appendStatus("[广播] 已成功连接到建议的网络")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etSsid = findViewById(R.id.etSsid)
        etIdentity = findViewById(R.id.etIdentity)
        etPassword = findViewById(R.id.etPassword)
        etAnonIdentity = findViewById(R.id.etAnonIdentity)
        spEap = findViewById(R.id.spEap)
        spPhase2 = findViewById(R.id.spPhase2)
        etDomainSuffix = findViewById(R.id.etDomainSuffix)
        btnDirect = findViewById(R.id.btnDirect)
        btnApply = findViewById(R.id.btnApply)
        tvStatus = findViewById(R.id.tvStatus)

        wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        spEap.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, eapMethods)
        spPhase2.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, phase2Methods)

        btnDirect.setOnClickListener { onDirectConnect() }
        btnApply.setOnClickListener { onSuggestionApply() }

        val filter = IntentFilter(WifiManager.ACTION_WIFI_NETWORK_SUGGESTION_POST_CONNECTION)
        registerReceiver(postConnectionReceiver, filter)

        appendStatus("就绪 — CA 已内置，填密码后点「直接连接」")
    }

    override fun onDestroy() {
        super.onDestroy()
        try { unregisterReceiver(postConnectionReceiver) } catch (_: Exception) {}
        releaseNetworkCallback()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_LOCATION) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                appendStatus("定位权限已授予，请再次点击")
            } else {
                appendStatus("[错误] 需要定位权限才能配置 WiFi，请在设置中授权")
            }
        }
    }

    private fun loadCaFromAssets(): List<Certificate> {
        val cf = CertificateFactory.getInstance("X.509")
        assets.open("campus_ca.crt").use { stream ->
            return cf.generateCertificates(stream).toList()
        }
    }

    private fun buildEnterpriseConfig(): WifiEnterpriseConfig? {
        val identity = etIdentity.text.toString().trim()
        if (identity.isEmpty()) {
            appendStatus("[提示] 请填写身份/用户名")
            return null
        }
        val password = etPassword.text.toString()
        if (password.isEmpty()) {
            appendStatus("[提示] 请填写密码")
            return null
        }
        val domainSuffix = etDomainSuffix.text.toString().trim()
        if (domainSuffix.isEmpty()) {
            appendStatus("[提示] Android 11 要求必须填写域名匹配 domainSuffixMatch")
            return null
        }

        val certs = try {
            loadCaFromAssets()
        } catch (e: Exception) {
            appendStatus("[错误] 从 assets 加载 CA 证书失败: ${e.message}")
            return null
        }
        if (certs.isEmpty()) {
            appendStatus("[错误] 内置 CA 证书文件为空")
            return null
        }
        appendStatus("已加载 ${certs.size} 张内置 CA 证书")

        val eapMethod = when (spEap.selectedItemPosition) {
            0 -> WifiEnterpriseConfig.Eap.PEAP
            1 -> WifiEnterpriseConfig.Eap.TTLS
            else -> WifiEnterpriseConfig.Eap.PEAP
        }
        val phase2Method = when (spPhase2.selectedItemPosition) {
            0 -> WifiEnterpriseConfig.Phase2.MSCHAPV2
            1 -> WifiEnterpriseConfig.Phase2.PAP
            2 -> WifiEnterpriseConfig.Phase2.GTC
            else -> WifiEnterpriseConfig.Phase2.MSCHAPV2
        }

        return WifiEnterpriseConfig().apply {
            this.eapMethod = eapMethod
            this.phase2Method = phase2Method
            this.identity = identity
            this.password = password

            val anonId = etAnonIdentity.text.toString().trim()
            if (anonId.isNotEmpty()) {
                this.anonymousIdentity = anonId
            }

            if (certs.size == 1) {
                setCaCertificate(certs[0] as X509Certificate)
            } else {
                setCaCertificates(certs.map { it as X509Certificate }.toTypedArray())
            }
            setDomainSuffixMatch(domainSuffix)

            appendStatus("domainSuffixMatch = $domainSuffix")
        }
    }

    private fun checkLocationPermission(): Boolean {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            appendStatus("正在请求定位权限…")
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), REQ_LOCATION
            )
            return false
        }
        return true
    }

    // ── Direct connect via WifiNetworkSpecifier ──

    @Suppress("deprecation")
    private fun onDirectConnect() {
        if (!checkLocationPermission()) return

        try {
            doDirectConnect()
        } catch (e: Exception) {
            val msg = "[异常] ${e.javaClass.simpleName}: ${e.message}"
            Log.e(TAG, msg, e)
            appendStatus(msg)
        }
    }

    private fun doDirectConnect() {
        val ssid = etSsid.text.toString().trim()
        if (ssid.isEmpty()) {
            appendStatus("[提示] 请填写 SSID")
            return
        }

        val enterpriseConfig = buildEnterpriseConfig() ?: return

        // Release any previous callback
        releaseNetworkCallback()

        val specifier = WifiNetworkSpecifier.Builder()
            .setSsid(ssid)
            .setWpa2EnterpriseConfig(enterpriseConfig)
            .build()

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .setNetworkSpecifier(specifier)
            .build()

        appendStatus("正在请求直接连接「$ssid」…")

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                super.onAvailable(network)
                connectivityManager.bindProcessToNetwork(network)
                appendStatus("[直连] 已连接，network = $network")
                showCurrentConnection()
                runConnectivityCheck(network)
            }

            override fun onLost(network: Network) {
                super.onLost(network)
                appendStatus("[直连] 连接已断开 (onLost)")
            }

            override fun onUnavailable() {
                super.onUnavailable()
                appendStatus("[直连] 请求不可用 (onUnavailable)，系统未找到匹配网络")
            }
        }

        networkCallback = callback
        connectivityManager.requestNetwork(request, callback)
    }

    private fun releaseNetworkCallback() {
        networkCallback?.let {
            try {
                connectivityManager.unregisterNetworkCallback(it)
            } catch (_: Exception) {}
        }
        networkCallback = null
    }

    private fun runConnectivityCheck(network: Network) {
        Thread {
            try {
                val url = URL(CONNECTIVITY_CHECK_URL)
                val conn = network.openConnection(url) as HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.instanceFollowRedirects = false
                conn.useCaches = false
                val code = conn.responseCode
                conn.disconnect()
                appendStatus("[连通性] ${CONNECTIVITY_CHECK_URL} → HTTP $code")
            } catch (e: Exception) {
                appendStatus("[连通性] 检测失败: ${e.message}")
            }
        }.start()
    }

    // ── Suggestion path (backup) ──

    @Suppress("deprecation")
    private fun onSuggestionApply() {
        if (!checkLocationPermission()) return

        try {
            doSuggestion()
        } catch (e: Exception) {
            val msg = "[异常] ${e.javaClass.simpleName}: ${e.message}"
            Log.e(TAG, msg, e)
            appendStatus(msg)
        }
    }

    @Suppress("deprecation")
    private fun doSuggestion() {
        val ssid = etSsid.text.toString().trim()
        if (ssid.isEmpty()) {
            appendStatus("[提示] 请填写 SSID")
            return
        }

        val enterpriseConfig = buildEnterpriseConfig() ?: return

        val builder = WifiNetworkSuggestion.Builder()
            .setSsid(ssid)
            .setWpa2EnterpriseConfig(enterpriseConfig)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setIsAppInteractionRequired(false)
        }

        val suggestion = builder.build()

        val removeResult = wifiManager.removeNetworkSuggestions(emptyList())
        appendStatus("清除旧建议: ${resultCodeToString(removeResult)}")

        val addResult = wifiManager.addNetworkSuggestions(listOf(suggestion))
        appendStatus("添加建议: ${resultCodeToString(addResult)}")

        if (addResult == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) {
            appendStatus("已提交网络建议，系统将自动尝试连接「$ssid」")
        }

        showCurrentConnection()
    }

    // ── Helpers ──

    @Suppress("deprecation")
    private fun showCurrentConnection() {
        try {
            val info = wifiManager.connectionInfo
            val currentSsid = info?.ssid ?: "未知"
            val display = currentSsid.removeSurrounding("\"")
            appendStatus("当前已连接: $display")
        } catch (e: Exception) {
            appendStatus("[信息] 无法读取当前连接: ${e.message}")
        }
    }

    private fun resultCodeToString(code: Int): String = when (code) {
        WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS -> "成功"
        WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_INTERNAL -> "内部错误"
        WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_APP_DISALLOWED -> "应用未被允许"
        WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE -> "重复添加"
        WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_EXCEEDS_MAX_PER_APP -> "超出上限"
        WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_REMOVE_INVALID -> "移除无效"
        else -> "未知返回码 ($code)"
    }

    private fun appendStatus(msg: String) {
        val ts = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        val line = "[$ts] $msg"
        Log.d(TAG, line)
        runOnUiThread {
            tvStatus.text = if (tvStatus.text == "就绪") line else "${tvStatus.text}\n$line"
        }
    }
}
