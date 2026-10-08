package com.josephlawyer.app.library.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * مراقبة فعلية لحالة الإنترنت عبر ConnectivityManager.
 */
class NetworkMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    val isOnline: Boolean
        get() {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

    val connectivity: Flow<Boolean> = callbackFlow {
        trySend(isOnline)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(isOnline)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                val online = networkCapabilities.hasCapability(
                    NetworkCapabilities.NET_CAPABILITY_INTERNET,
                )
                trySend(online)
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(request, callback) }
            .onFailure { trySend(isOnline) }
        awaitClose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()

    companion object {
        @Volatile
        private var instance: NetworkMonitor? = null

        fun get(context: Context): NetworkMonitor {
            val app = context.applicationContext
            return instance ?: synchronized(this) {
                instance ?: NetworkMonitor(app).also { instance = it }
            }
        }

        fun describeError(throwable: Throwable?, httpCode: Int? = null): String {
            val msg = throwable?.message.orEmpty()
            val code = httpCode
                ?: Regex("HTTP (\\d+)").find(msg)?.groupValues?.getOrNull(1)?.toIntOrNull()
            return when {
                code == 404 || msg.contains("HTTP 404", true) ->
                    "التلاوة أو الملف غير متاح على الخادم (404)"
                code != null && code in 500..599 ->
                    "فشل في الخادم، حاول لاحقاً"
                throwable is java.net.UnknownHostException ||
                    msg.contains("Unable to resolve host", true) ||
                    msg.contains("Failed to connect", true) ||
                    msg.contains("لا يوجد اتصال", true) ->
                    "لا يوجد اتصال بالإنترنت"
                throwable is java.net.SocketTimeoutException ||
                    msg.contains("timeout", true) ->
                    "انتهت مهلة الاتصال بالخادم"
                msg.contains("No space", true) || msg.contains("ENOSPC", true) ->
                    "مساحة التخزين ممتلئة"
                msg.isNotBlank() -> msg
                else -> "حدث خطأ غير متوقع"
            }
        }
    }
}
