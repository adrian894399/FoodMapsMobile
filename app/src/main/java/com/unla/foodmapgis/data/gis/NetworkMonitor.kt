package com.unla.foodmapgis.data.gis

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

/**
 * Penanganan koneksi internet terputus (PRD Bagian 9.1 & TC-13).
 * Memantau jaringan Android secara real-time, sekaligus mendukung mode simulasi offline
 * di menu Profil agar skenario TC-13 mudah didemonstrasikan saat presentasi.
 */
class NetworkMonitor(context: Context) {

    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val _systemOnline = MutableStateFlow(checkCurrentConnectivity())
    private val _simulateOffline = MutableStateFlow(false)

    val simulateOffline: StateFlow<Boolean> = _simulateOffline.asStateFlow()
    val isOnline = combine(_systemOnline, _simulateOffline) { sys, simOff -> sys && !simOff }

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _systemOnline.value = true
        }

        override fun onLost(network: Network) {
            _systemOnline.value = checkCurrentConnectivity()
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            _systemOnline.value =
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    }

    init {
        try {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, callback)
        } catch (_: Exception) {
            // Aman jika lingkungan test tidak mengizinkan callback
        }
    }

    fun isCurrentlyOnline(): Boolean = _systemOnline.value && !_simulateOffline.value

    fun setSimulateOffline(enabled: Boolean) {
        _simulateOffline.value = enabled
    }

    private fun checkCurrentConnectivity(): Boolean {
        return try {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }
}
