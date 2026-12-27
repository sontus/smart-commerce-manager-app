package com.example.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reactive and synchronous network connectivity contract for UI banners and OkHttp pre-flight checks.
 */
interface NetworkMonitor {
    val isOnline: StateFlow<Boolean>
    fun isCurrentlyConnected(): Boolean
}

/**
 * Thrown by [NetworkConnectivityInterceptor] before any bytes are transmitted when offline.
 * Distinct from [java.net.SocketTimeoutException] so critical mutations know the server was never reached.
 */
class NoConnectivityException(
    message: String = "No active internet connection.",
) : IOException(message)

/**
 * Pre-flight OkHttp interceptor that fails fast with [NoConnectivityException] when the device is offline.
 */
class NetworkConnectivityInterceptor(
    private val networkMonitor: NetworkMonitor,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (!networkMonitor.isCurrentlyConnected()) {
            throw NoConnectivityException()
        }
        return chain.proceed(chain.request())
    }
}

/**
 * Production Android [ConnectivityManager]-backed monitor supporting API 24+.
 */
@Singleton
class AndroidNetworkMonitor @Inject constructor(
    @ApplicationContext context: Context,
) : NetworkMonitor {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _isOnline = MutableStateFlow(readCurrentConnectivity())
    override val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    init {
        registerCallbackSafely()
    }

    override fun isCurrentlyConnected(): Boolean {
        val current = readCurrentConnectivity()
        if (_isOnline.value != current) {
            _isOnline.value = current
        }
        return current
    }

    private fun readCurrentConnectivity(): Boolean {
        val cm = connectivityManager ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
    }

    private fun registerCallbackSafely() {
        val cm = connectivityManager ?: return
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        _isOnline.value = true
                    }

                    override fun onLost(network: Network) {
                        _isOnline.value = readCurrentConnectivity()
                    }

                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities,
                    ) {
                        _isOnline.value = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    }
                },
            )
        }
    }
}
