package com.example.maya.home

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.maya.memory.MayaDao
import com.example.maya.memory.SmartPlugEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.concurrent.TimeUnit

data class PairedBluetoothItem(
    val name: String,
    val address: String,
    val bondStateLabel: String
)

data class WifiStateInfo(
    val isConnectedToWifi: Boolean,
    val summary: String
)

data class PlugCommandResult(
    val verified: Boolean,
    val statusText: String
)

/**
 * Honest Maya Home smart-device controller using real Android BluetoothManager,
 * ConnectivityManager Wi-Fi status, and real OkHttp local LAN smart-plug HTTP control.
 * Never simulates fake connected devices.
 */
class MayaHomeController(
    private val context: Context,
    private val dao: MayaDao
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    val smartPlugs: Flow<List<SmartPlugEntity>> = dao.observeSmartPlugs()

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun getBluetoothStatusAndPairedDevices(): Pair<String, List<PairedBluetoothItem>> {
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter ?: return "Bluetooth hardware unavailable on this device." to emptyList()
        if (!hasBluetoothPermission()) {
            return "Grant BLUETOOTH_CONNECT permission to inspect paired Bluetooth devices." to emptyList()
        }
        if (!adapter.isEnabled) {
            return "Bluetooth is currently OFF. Enable it in Android Bluetooth Settings." to emptyList()
        }
        return try {
            val bonded = adapter.bondedDevices.orEmpty().map { dev ->
                PairedBluetoothItem(
                    name = dev.name ?: "Unnamed Device",
                    address = dev.address ?: "Unknown",
                    bondStateLabel = "Paired"
                )
            }.sortedBy { it.name }
            val status = if (bonded.isEmpty()) {
                "Bluetooth ON • 0 paired devices found"
            } else {
                "Bluetooth ON • ${bonded.size} paired device(s)"
            }
            status to bonded
        } catch (e: SecurityException) {
            "Bluetooth permission denied: ${e.localizedMessage}" to emptyList()
        }
    }

    fun getWifiStatus(): WifiStateInfo {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return WifiStateInfo(false, "Connectivity service unavailable")
        val activeNet = cm.activeNetwork ?: return WifiStateInfo(false, "No active network")
        val caps = cm.getNetworkCapabilities(activeNet)
            ?: return WifiStateInfo(false, "Network capabilities unavailable")
        val onWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        return if (onWifi) {
            WifiStateInfo(true, "Connected to Wi-Fi (Local LAN smart plugs reachable)")
        } else {
            WifiStateInfo(false, "Not on Wi-Fi — connect to your home Wi-Fi for local smart plugs")
        }
    }

    suspend fun addSmartPlug(name: String, hostUrl: String, onPath: String, offPath: String): Result<Long> {
        return runCatching {
            val normalized = validatePlugBaseUrl(hostUrl)
            dao.upsertSmartPlug(
                SmartPlugEntity(
                    name = name.trim().ifBlank { "Smart Plug" },
                    hostUrl = normalized,
                    onPath = onPath.trim().ifBlank { "/cm?cmnd=Power%20On" },
                    offPath = offPath.trim().ifBlank { "/cm?cmnd=Power%20Off" },
                    lastKnownStatus = "ADDED (NOT YET VERIFIED)"
                )
            )
        }
    }

    suspend fun deleteSmartPlug(id: Long) = dao.deleteSmartPlug(id)

    suspend fun sendPlugCommand(plug: SmartPlugEntity, turnOn: Boolean): PlugCommandResult =
        withContext(Dispatchers.IO) {
            val endpointPath = if (turnOn) plug.onPath else plug.offPath
            val fullUrl = plug.hostUrl.trimEnd('/') + "/" + endpointPath.trimStart('/')
            val now = System.currentTimeMillis()
            try {
                val request = Request.Builder().url(fullUrl).get().build()
                httpClient.newCall(request).execute().use { resp ->
                    val bodySnippet = resp.body?.string().orEmpty().take(90)
                    if (resp.isSuccessful) {
                        val state = if (turnOn) "VERIFIED ON (HTTP ${resp.code})" else "VERIFIED OFF (HTTP ${resp.code})"
                        dao.updateSmartPlugStatus(plug.id, state, now)
                        PlugCommandResult(true, "$state ${if (bodySnippet.isNotBlank()) "• $bodySnippet" else ""}")
                    } else {
                        val err = "Device returned HTTP ${resp.code}"
                        dao.updateSmartPlugStatus(plug.id, err, now)
                        PlugCommandResult(false, err)
                    }
                }
            } catch (e: Exception) {
                val err = "Unreachable: ${e.localizedMessage ?: "Connection failed"}"
                dao.updateSmartPlugStatus(plug.id, err, now)
                PlugCommandResult(false, err)
            }
        }

    private fun validatePlugBaseUrl(raw: String): String {
        val trimmed = raw.trim()
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val uri = URI(withScheme)
        val scheme = uri.scheme?.lowercase()
        require(scheme == "http" || scheme == "https") { "Only http:// or https:// local endpoints are supported." }
        require(!uri.host.isNullOrBlank()) { "Please enter a valid smart plug IP or local hostname (e.g., 192.168.1.45)." }
        return withScheme.trimEnd('/')
    }
}
