package com.jaafarsaleh.powersback.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import com.jaafarsaleh.powersback.data.Prefs
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.util.UUID
import kotlin.concurrent.thread

/**
 * Home sharing over UDP broadcast on the local Wi-Fi.
 *
 * Packet format (text): `POWERSBACK|1|<lanSenderId>|<eventId>|<outageStartMs>`
 */
class HomeShare(context: Context, private val onPowerBack: (outageStart: Long) -> Unit) {
    private val ctx = context.applicationContext
    @Volatile private var running = false
    @Volatile private var socket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private val seenEvents = ArrayDeque<String>()

    fun start() {
        if (running) return
        running = true
        multicastLock = ctx.getSystemService(WifiManager::class.java)
            ?.createMulticastLock("powersback:homeshare")
            ?.apply { setReferenceCounted(false); acquire() }
        thread(name = "HomeShareListener", isDaemon = true) { listenLoop() }
    }

    fun stop() {
        running = false
        socket?.close()
        socket = null
        multicastLock?.let { if (it.isHeld) it.release() }
        multicastLock = null
    }

    private fun listenLoop() {
        val me = Prefs.lanSenderId
        while (running) {
            try {
                DatagramSocket(null).use { s ->
                    s.reuseAddress = true
                    s.broadcast = true
                    s.bind(InetSocketAddress(PORT))
                    socket = s
                    val buf = ByteArray(512)
                    while (running) {
                        val p = DatagramPacket(buf, buf.size)
                        s.receive(p)
                        val parts = String(p.data, 0, p.length, Charsets.UTF_8).split('|')
                        if (parts.size < 5 || parts[0] != MAGIC || parts[1] != VERSION) continue
                        if (parts[2] == me) continue
                        val event = parts[3]
                        val isNew = synchronized(seenEvents) {
                            if (event in seenEvents) {
                                false
                            } else {
                                seenEvents.addLast(event)
                                if (seenEvents.size > 32) seenEvents.removeFirst()
                                true
                            }
                        }
                        if (!isNew) continue
                        onPowerBack(parts[4].toLongOrNull() ?: 0L)
                    }
                }
            } catch (_: Exception) {
                // Socket closed by stop(), or Wi-Fi not ready: back off and retry.
                if (running) runCatching { Thread.sleep(5_000) }
            }
        }
    }

    companion object {
        const val PORT = 47423
        private const val MAGIC = "POWERSBACK"
        private const val VERSION = "1"

        /** How long the sender keeps repeating, so phones that rejoin Wi-Fi late still hear it. */
        private const val SEND_WINDOW_MS = 5 * 60_000L

        /**
         * Sends the "power's back" packet repeatedly for [SEND_WINDOW_MS].
         *
         * Two things make a single burst unreliable:
         *  - The router usually lost power too, so for the first minute or two after the
         *    grid returns there is no Wi-Fi at all. We keep repeating until it is back.
         *  - When the Wi-Fi has no internet yet (ISP still down) Android makes mobile data
         *    the default network, and an unbound socket's broadcasts go out over mobile
         *    data instead of the LAN. So we bind a socket to each Wi-Fi network explicitly.
         *
         * Every packet carries the same event id, so receivers act on it only once.
         */
        fun send(context: Context, outageStart: Long) {
            val ctx = context.applicationContext
            val payload = listOf(
                MAGIC, VERSION, Prefs.lanSenderId, UUID.randomUUID().toString(), outageStart.toString()
            ).joinToString("|").toByteArray(Charsets.UTF_8)
            thread(name = "HomeShareSender", isDaemon = true) {
                val begin = System.currentTimeMillis()
                while (true) {
                    sendOnce(ctx, payload)
                    val elapsed = System.currentTimeMillis() - begin
                    if (elapsed >= SEND_WINDOW_MS) break
                    // Dense at first (packets get dropped), then every 10 s while waiting for Wi-Fi.
                    runCatching { Thread.sleep(if (elapsed < 30_000) 3_000 else 10_000) }
                }
            }
        }

        private fun sendOnce(ctx: Context, payload: ByteArray) {
            // 1. Through each Wi-Fi network, whatever the default network is.
            for ((network, iface) in wifiNetworks(ctx)) {
                runCatching {
                    DatagramSocket().use { s ->
                        network.bindSocket(s)
                        s.broadcast = true
                        val targets = mutableSetOf<InetAddress>(InetAddress.getByName("255.255.255.255"))
                        iface?.let { broadcastsOf(listOf(it), targets) }
                        for (addr in targets) {
                            runCatching { s.send(DatagramPacket(payload, payload.size, addr, PORT)) }
                        }
                    }
                }
            }
            // 2. Unbound, to every interface's broadcast address. Covers the phone that is
            //    itself the hotspot, which has no Wi-Fi "network" of its own.
            runCatching {
                DatagramSocket().use { s ->
                    s.broadcast = true
                    for (addr in broadcastAddresses()) {
                        runCatching { s.send(DatagramPacket(payload, payload.size, addr, PORT)) }
                    }
                }
            }
        }

        @Suppress("DEPRECATION") // allNetworks: a one-off snapshot is all we need here.
        private fun wifiNetworks(ctx: Context): List<Pair<Network, NetworkInterface?>> {
            val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return emptyList()
            return runCatching {
                cm.allNetworks.filter { n ->
                    cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                }.map { n ->
                    n to cm.getLinkProperties(n)?.interfaceName?.let { runCatching { NetworkInterface.getByName(it) }.getOrNull() }
                }
            }.getOrDefault(emptyList())
        }

        private fun broadcastAddresses(): Set<InetAddress> {
            val out = mutableSetOf<InetAddress>(InetAddress.getByName("255.255.255.255"))
            runCatching { broadcastsOf(NetworkInterface.getNetworkInterfaces()?.toList().orEmpty(), out) }
            return out
        }

        private fun broadcastsOf(ifaces: List<NetworkInterface>, out: MutableSet<InetAddress>) {
            ifaces.filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
                .flatMap { it.interfaceAddresses }
                .mapNotNullTo(out) { it.broadcast }
        }
    }
}
