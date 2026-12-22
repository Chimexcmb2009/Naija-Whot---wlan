package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ConnectionQuality(val label: String) {
    EXCELLENT("Excellent"),
    GOOD("Good"),
    POOR("Poor"),
    OFFLINE("Offline")
}

data class NetworkStatus(
    val isOnline: Boolean = false,
    val isWifi: Boolean = false,
    val quality: ConnectionQuality = ConnectionQuality.OFFLINE
)

/**
 * Monitors real internet availability and quality so the app disables
 * unnecessary online requests/suggestions when offline.
 */
class ConnectivityMonitor(context: Context) {

    private val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val _status = MutableStateFlow(readCurrentStatus())
    val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _status.value = readCurrentStatus()
        }

        override fun onLost(network: Network) {
            _status.value = readCurrentStatus()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _status.value = readCurrentStatus()
        }
    }

    init {
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm?.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
        }
    }

    private fun readCurrentStatus(): NetworkStatus {
        val manager = cm ?: return NetworkStatus()
        val active = manager.activeNetwork ?: return NetworkStatus()
        val caps = manager.getNetworkCapabilities(active) ?: return NetworkStatus()
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        if (!hasInternet) return NetworkStatus(isOnline = false, isWifi = false, quality = ConnectionQuality.OFFLINE)

        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val downKbps = caps.linkDownstreamBandwidthKbps
        val quality = when {
            isWifi || downKbps >= 15000 -> ConnectionQuality.EXCELLENT
            downKbps >= 3000 -> ConnectionQuality.GOOD
            else -> ConnectionQuality.POOR
        }
        return NetworkStatus(isOnline = true, isWifi = isWifi, quality = quality)
    }

    fun release() {
        try {
            cm?.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        }
    }
}
