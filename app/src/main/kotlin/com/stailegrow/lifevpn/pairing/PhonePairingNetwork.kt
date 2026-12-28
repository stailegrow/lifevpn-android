package com.stailegrow.lifevpn.pairing

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume

/** Android physical LAN binding for a single explicitly authorized send.
 * Never falls back to default network, VPN, cellular, DNS, HTTP or discovery. */
internal object PhonePairingNetwork {
    const val LOCAL_NETWORK_PERMISSION = Manifest.permission.ACCESS_LOCAL_NETWORK

    fun hasPermission(context: Context): Boolean = Build.VERSION.SDK_INT < 37 ||
        ContextCompat.checkSelfPermission(context, LOCAL_NETWORK_PERMISSION) == PackageManager.PERMISSION_GRANTED

    private fun matches(cm: ConnectivityManager, network: Network, target: String): Boolean {
        val caps = cm.getNetworkCapabilities(network) ?: return false
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            !(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) return false
        if (Build.VERSION.SDK_INT >= 28 && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)) return false
        return cm.getLinkProperties(network)?.linkAddresses?.any { address ->
            val ip = address.address as? Inet4Address ?: return@any false
            LanTargetPolicy.sameSubnetHost(target, ip.hostAddress ?: return@any false, address.prefixLength)
        } == true
    }

    /** All socket work is on IO, with an absolute coroutine timeout. Cancelling
     * the screen or timeout closes even a blocked socket immediately. */
    suspend fun send(context: Context, attempt: PhonePairingAttempt, subscription: PairingSubscription): PairingSendResult {
        if (attempt.remainingMillis() <= 0L) { attempt.cancel(); return PairingSendResult.EXPIRED }
        if (!hasPermission(context)) { attempt.cancel(); return PairingSendResult.UNAVAILABLE }
        return try {
            withTimeout(minOf(9_000L, attempt.remainingMillis().coerceAtLeast(1L))) {
                suspendCancellableCoroutine { continuation ->
                    continuation.invokeOnCancellation { attempt.cancel() }
                    Dispatchers.IO.dispatch(EmptyCoroutineContext, Runnable {
                        if (!continuation.isActive) return@Runnable
                        val result = try {
                            val cm = context.getSystemService(ConnectivityManager::class.java) ?: throw IOException("No LAN")
                            var chosen: Network? = null
                            attempt.execute(subscription, openSocket = {
                                if (!hasPermission(context)) throw IOException("LAN permission denied")
                                // allNetworks is intentionally used rather than activeNetwork,
                                // because LifeVPN's TUN can be the default while Wi-Fi remains
                                // the user's real local network. Ambiguity fails closed.
                                @Suppress("DEPRECATION")
                                val candidates = cm.allNetworks.filter { matches(cm, it, attempt.host) }
                                val network = candidates.singleOrNull() ?: throw IOException("No unique local LAN")
                                chosen = network
                                network.socketFactory.createSocket()
                            }, connect = { socket ->
                                val network = chosen ?: throw IOException("No LAN")
                                if (!hasPermission(context) || !matches(cm, network, attempt.host)) throw IOException("LAN changed")
                                val literal = LanTargetPolicy.privateIPv4(attempt.host) ?: throw IOException("Not local literal")
                                socket.connect(InetSocketAddress(InetAddress.getByAddress(literal), attempt.port), 4_000)
                            })
                        } catch (_: Exception) {
                            // Sensitive strings never leave the worker, even on failure.
                            attempt.cancel()
                            PairingSendResult.UNAVAILABLE
                        }
                        if (continuation.isActive) continuation.resume(result)
                    })
                }
            }
        } catch (_: TimeoutCancellationException) {
            attempt.cancel()
            if (attempt.remainingMillis() <= 0L) PairingSendResult.EXPIRED else PairingSendResult.UNAVAILABLE
        }
    }
}
