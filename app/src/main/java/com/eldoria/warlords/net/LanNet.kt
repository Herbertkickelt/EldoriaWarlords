package com.eldoria.warlords.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/** Ein im LAN gefundenes Spiel. */
data class NetGameInfo(val address: InetAddress, val name: String, val port: Int)

/**
 * Minimaler LAN-P2P-Link (UDP):
 *  - HOST bindet GAME_PORT, sendet alle 2s Präsenz-Beacons an DISC_PORT.
 *  - CLIENT bindet DISC_PORT, sieht Beacons, schickt JOIN -> HOST,
 *    empfängt daraufhin STATE-Chunks (Base64, indexiert) und sendet
 *    eigene Befehle (CMD|...).
 * Alle Rückrufe laufen auf Hintergrund-Threads.
 */
class LanNet {

    companion object {
        const val GAME_PORT = 42130
        const val DISC_PORT = 42131
        const val MAGIC = "ELDORIA1"
        const val CHUNK = 30000
    }

    @Volatile private var running = false
    private var beaconThread: Thread? = null
    private var listenThread: Thread? = null
    private var clientThread: Thread? = null

    /** HOST: Befehl eines Clients. */
    var onCommand: ((addr: InetAddress, cmd: String) -> Unit)? = null
    /** HOST: ein Client ist beigetreten. */
    var onJoin: ((addr: InetAddress) -> Unit)? = null
    /** CLIENT: vollständiger Spielzustand empfangen (JSON). */
    var onState: ((json: String) -> Unit)? = null
    /** CLIENT: gefundene Spiele (aktualisiert). */
    var onDiscovered: ((games: List<NetGameInfo>) -> Unit)? = null

    private val discovered = ConcurrentHashMap<String, NetGameInfo>()

    // ------------------------------------------------------------
    //  HOST
    // ------------------------------------------------------------

    private var hostSocket: DatagramSocket? = null
    private var gameName: String = "Eldoria-Host"
    private val lastClient: ConcurrentHashMap<String, InetAddress> = ConcurrentHashMap()

    fun startHost(name: String, onCommand: (InetAddress, String) -> Unit, onJoin: (InetAddress) -> Unit) {
        if (running) return
        this.gameName = name
        this.onCommand = onCommand
        this.onJoin = onJoin
        stopClient()
        running = true
        runCatching {
            val socket = DatagramSocket(GAME_PORT)
            hostSocket = socket

            // Präsenz-Beacon
            beaconThread = Thread {
                val payload = (MAGIC + "|" + gameName + "|" + GAME_PORT).toByteArray()
                while (running) {
                    runCatching {
                        val bc = InetAddress.getByName("255.255.255.255")
                        socket.send(DatagramPacket(payload, payload.size, bc, DISC_PORT))
                    }
                    Thread.sleep(2000)
                }
            }.also { it.isDaemon = true; it.start() }

            // Befehle empfangen
            listenThread = Thread {
                val buf = ByteArray(65535)
                while (running) {
                    runCatching {
                        val packet = DatagramPacket(buf, buf.size)
                        socket.receive(packet)
                        val msg = String(packet.data, 0, packet.length)
                        val addr = packet.address
                        when {
                            msg.startsWith("JOIN|") -> {
                                lastClient[addr.hostAddress ?: "?"] = addr
                                onJoin?.invoke(addr)
                                // Bestätigung + Zustand holt sich der Host via sendState
                            }
                            msg.startsWith("CMD|") -> onCommand?.invoke(addr, msg.removePrefix("CMD|"))
                        }
                    }
                }
            }.also { it.isDaemon = true; it.start() }
        }
    }

    /** HOST: Zustand (chunked Base64) an alle bekannten Clients senden. */
    fun sendState(json: String) {
        val socket = hostSocket ?: return
        val clients = lastClient.values.toList()
        if (clients.isEmpty()) return
        runCatching {
            val b64 = Base64.getUrlEncoder().encodeToString(json.toByteArray(Charsets.UTF_8))
            val total = (b64.length + CHUNK - 1) / CHUNK
            for (i in 0 until total) {
                val part = b64.substring(i * CHUNK, minOf((i + 1) * CHUNK, b64.length))
                val payload = ("STATE|" + i + "|" + total + "|" + part).toByteArray()
                clients.forEach { addr -> socket.send(DatagramPacket(payload, payload.size, addr, DISC_PORT)) }
            }
        }
    }

    // ------------------------------------------------------------
    //  CLIENT
    // ------------------------------------------------------------

    private var clientSocket: DatagramSocket? = null
    private var hostAddr: InetAddress? = null
    private var hostPort: Int = GAME_PORT
    private val stateChunks = HashMap<Int, String>()
    private var stateTotal = -1

    fun startDiscovery(onUpdate: (List<NetGameInfo>) -> Unit) {
        if (running) return
        stopHost()
        running = true
        onDiscovered = onUpdate
        runCatching {
            val socket = DatagramSocket(DISC_PORT)
            clientSocket = socket
            clientThread = Thread {
                val buf = ByteArray(65535)
                while (running) {
                    runCatching {
                        val packet = DatagramPacket(buf, buf.size)
                        socket.receive(packet)
                        val msg = String(packet.data, 0, packet.length)
                        when {
                            msg.startsWith(MAGIC + "|") -> {
                                val parts = msg.split("|")
                                if (parts.size >= 3) {
                                    val info = NetGameInfo(packet.address, parts[1], parts[2].toInt())
                                    discovered[info.address.hostAddress ?: "?"] = info
                                    onDiscovered?.invoke(discovered.values.toList())
                                }
                            }
                            msg.startsWith("STATE|") -> {
                                val parts = msg.split("|", limit = 4)
                                if (parts.size == 4) {
                                    val idx = parts[1].toInt()
                                    val total = parts[2].toInt()
                                    if (stateTotal != total) { stateChunks.clear(); stateTotal = total }
                                    stateChunks[idx] = parts[3]
                                    if (stateChunks.size == total) {
                                        val b64 = (0 until total).joinToString("") { stateChunks[it] ?: "" }
                                        val json = String(Base64.getUrlDecoder().decode(b64), Charsets.UTF_8)
                                        stateChunks.clear(); stateTotal = -1
                                        onState?.invoke(json)
                                    }
                                }
                            }
                        }
                    }
                }
            }.also { it.isDaemon = true; it.start() }
        }
    }

    fun sendJoin(addr: InetAddress, port: Int) {
        hostAddr = addr; hostPort = port
        val socket = clientSocket ?: return
        runCatching {
            val payload = "JOIN|".toByteArray()
            socket.send(DatagramPacket(payload, payload.size, addr, port))
        }
    }

    fun sendCommand(cmd: String) {
        val addr = hostAddr ?: return
        val socket = clientSocket ?: return
        runCatching {
            val payload = ("CMD|" + cmd).toByteArray()
            socket.send(DatagramPacket(payload, payload.size, addr, hostPort))
        }
    }

    // ------------------------------------------------------------
    //  Aufräumen
    // ------------------------------------------------------------

    fun stopHost() {
        runCatching { hostSocket?.close() }
        hostSocket = null
        beaconThread?.interrupt(); beaconThread = null
    }

    fun stopClient() {
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientThread?.interrupt(); clientThread = null
    }

    fun stopAll() {
        running = false
        stopHost()
        stopClient()
        discovered.clear()
    }
}
