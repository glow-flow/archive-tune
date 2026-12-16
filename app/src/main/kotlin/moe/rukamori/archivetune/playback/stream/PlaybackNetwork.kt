/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback.stream

import android.content.Context
import android.net.ConnectivityManager
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.morideobfuscator.youtubei.YoutubeiNetworkConfiguration
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.Credentials
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.net.Inet6Address
import java.net.Proxy

internal fun playbackNetworkConfiguration(context: Context): YoutubeiNetworkConfiguration {
    val manager = requireNotNull(context.getSystemService(ConnectivityManager::class.java))
    val network = manager.activeNetwork
    val networkIdentity = "${network?.networkHandle}:${network?.let(manager::getLinkProperties)}"
    val proxy = YouTube.streamProxy
    return YoutubeiNetworkConfiguration(
        proxy = proxy,
        proxyUsername = YouTube.proxyUsername,
        proxyPassword = YouTube.proxyPassword,
        dns = if (proxy == null) playbackAddressFamilyFallback.dns(networkIdentity, YouTube.dns) else YouTube.dns,
        networkIdentity = networkIdentity,
    )
}

internal class PlaybackHttpClient(
    context: Context,
    private val baseClient: OkHttpClient,
    private val connectionPool: () -> ConnectionPool = { ConnectionPool() },
) : Call.Factory {
    private val appContext = context.applicationContext

    private data class ClientKey(
        val configuration: YoutubeiNetworkConfiguration,
        val requestedIpv6: Boolean?,
    )

    private var activeConfiguration: YoutubeiNetworkConfiguration? = null
    private var sharedPool: ConnectionPool? = null
    private val clients = LinkedHashMap<ClientKey, OkHttpClient>(MAX_CACHED_CLIENTS + 1, 0.75f, true)

    @Synchronized
    override fun newCall(request: Request): Call {
        val current = playbackNetworkConfiguration(appContext)
        val requestedIpv6 = request.url.queryParameter("ip")
            ?.takeIf { it.isNotBlank() && request.url.host.isGoogleVideoHost() && current.proxy == null }
            ?.contains(':')
        if (current != activeConfiguration) {
            sharedPool?.evictAll()
            sharedPool = connectionPool()
            clients.clear()
            activeConfiguration = current
        }
        val key = ClientKey(current, requestedIpv6)
        val client =
            clients[key]
                ?: buildClient(current, requestedIpv6, requireNotNull(sharedPool)).also { built ->
                    if (clients.size >= MAX_CACHED_CLIENTS) {
                        val eldest = clients.entries.iterator()
                        if (eldest.hasNext()) {
                            eldest.next()
                            eldest.remove()
                        }
                    }
                    clients[key] = built
                }
        return client.newCall(request)
    }

    private fun buildClient(
        current: YoutubeiNetworkConfiguration,
        requestedIpv6: Boolean?,
        pool: ConnectionPool,
    ): OkHttpClient {
        val username = current.proxyUsername
        val password = current.proxyPassword
        val dns = if (requestedIpv6 == null) current.dns else Dns { hostname ->
            val addresses = current.dns.lookup(hostname)
            if (hostname.isGoogleVideoHost()) {
                addresses.filter { (it is Inet6Address) == requestedIpv6 }
                    .ifEmpty { addresses }
            } else {
                addresses
            }
        }
        return baseClient.newBuilder()
            .connectionPool(pool)
            .proxy(current.proxy ?: Proxy.NO_PROXY)
            .dns(dns)
            .eventListener(
                playbackAddressFamilyFallback.connectionListener(current.networkIdentity) {
                    Timber.w("IPv6 connection to YouTube media failed; using IPv4 on this network")
                },
            )
            .proxyAuthenticator { _, response ->
                if (current.proxy == null || username.isNullOrBlank() || password.isNullOrBlank() ||
                    response.request.header("Proxy-Authorization") != null
                ) {
                    null
                } else {
                    response.request.newBuilder()
                        .header("Proxy-Authorization", Credentials.basic(username, password))
                        .build()
                }
            }
            .build()
    }

    private companion object {
        const val MAX_CACHED_CLIENTS = 3
    }
}
