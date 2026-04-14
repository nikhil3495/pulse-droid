
package com.zomato.pulsemqtt.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.lang.ref.WeakReference

/**
 * Observes network connectivity changes and notifies via callback.
 *
 * Monitors Android network state using ConnectivityManager and invokes the callback
 * when connectivity status changes.
 */
class ZNetworkObserver(
    context: WeakReference<Context>?,
    onNetworkAvailable: (state: Boolean) -> Unit
) {
    private val connectivityManager =
        context?.get()?.applicationContext?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val connectionUpdateHandler = Handler(Looper.getMainLooper())

    private var lastKnownConnected: Boolean? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            checkStatusAndNotifyIfNeeded(onNetworkAvailable)
        }

        override fun onUnavailable() {
            checkStatusAndNotifyIfNeeded(onNetworkAvailable)
        }

        override fun onLost(network: Network) {
            checkStatusAndNotifyIfNeeded(onNetworkAvailable)
        }
    }

    /**
     * Checks current network status and notifies callback if status changed.
     */
    private fun checkStatusAndNotifyIfNeeded(onNetworkAvailable: (state: Boolean) -> Unit) {
        connectionUpdateHandler.postDelayed({
            val currentStatus = checkInternetState()

            if (lastKnownConnected != currentStatus) {
                lastKnownConnected = currentStatus
                onNetworkAvailable.invoke(lastKnownConnected == true)
            }
        }, 1000)
    }

    /**
     * Checks if network is currently connected.
     *
     * @return `true` if network is available and connected, `false` otherwise
     */
    fun isNetworkConnected(): Boolean {
        val networkInfo = connectivityManager?.activeNetworkInfo ?: return false
        return networkInfo.isAvailable && networkInfo.isConnected
    }

    /**
     * Starts observing network connectivity changes.
     *
     * Registers network callbacks with ConnectivityManager based on Android version.
     */
    fun startObserving() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                connectivityManager?.registerDefaultNetworkCallback(networkCallback)
            } else {
                val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                } else {
                    NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }
                connectivityManager?.registerNetworkCallback(builder.build(), networkCallback)
            }
        } catch (t: Throwable) {
        }
    }

    /**
     * Checks internet connectivity state using network capabilities.
     *
     * @return `true` if internet is available and validated, `false` otherwise
     */
    private fun checkInternetState(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val activeNetwork = connectivityManager?.activeNetwork
            val caps = connectivityManager?.getNetworkCapabilities(activeNetwork)

            val isConnected =
                caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

            isConnected
        } else {
            val networkInfo = connectivityManager?.activeNetworkInfo
            networkInfo != null && networkInfo.isConnectedOrConnecting
        }
    }

    /**
     * Stops observing network connectivity changes.
     *
     * Unregisters network callbacks and clears pending messages.
     */
    fun stopObserving() {
        try {
            lastKnownConnected = null
            connectivityManager?.unregisterNetworkCallback(networkCallback)
            connectionUpdateHandler.removeCallbacksAndMessages(null)
        } catch (t: Throwable) { }
    }
}
