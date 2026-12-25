package com.example.sync

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.NetworkInfo
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.data.model.SyncTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

class WifiDirectSyncManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onPacketReceived: (SyncPacket, String) -> Unit,
    private val onConnected: (String) -> Unit,
    private val onDisconnected: (String?) -> Unit
) {
    companion object {
        private const val TCP_PORT = 47892

        fun requiredPermissions(): Array<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
    }

    private val manager: WifiP2pManager? =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null

    private val _peers = MutableStateFlow<List<PeerDevice>>(emptyList())
    val peers: StateFlow<List<PeerDevice>> = _peers.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _status = MutableStateFlow("Wi-Fi Direct prêt")
    val status: StateFlow<String> = _status.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var activeSocket: Socket? = null
    private var writer: BufferedWriter? = null
    private var socketJob: Job? = null
    private var receiverRegistered = false
    private var lastPeerName: String = "Smartphone Wi-Fi Direct"

    private val p2pReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val mgr = manager ?: return
            val ch = channel ?: return
            when (intent?.action) {
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1)
                    if (state != WifiP2pManager.WIFI_P2P_STATE_ENABLED) {
                        _status.value = "Activez le Wi-Fi pour utiliser Wi-Fi Direct."
                    }
                }
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                    if (hasPermissions()) {
                        mgr.requestPeers(ch) { peerList ->
                            val found = peerList.deviceList.map { dev ->
                                PeerDevice(
                                    id = dev.deviceAddress,
                                    name = dev.deviceName.ifBlank { dev.deviceAddress },
                                    address = dev.deviceAddress,
                                    transport = SyncTransport.WIFI_DIRECT,
                                    isPaired = false
                                )
                            }
                            _peers.value = found
                            _isScanning.value = false
                            _status.value = "${found.size} smartphone(s) Wi-Fi Direct trouvé(s)."
                        }
                    }
                }
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    @Suppress("DEPRECATION")
                    val netInfo = intent.getParcelableExtra<NetworkInfo>(WifiP2pManager.EXTRA_NETWORK_INFO)
                    if (netInfo?.isConnected == true) {
                        mgr.requestConnectionInfo(ch) { info -> handleConnectionInfo(info) }
                    } else if (activeSocket != null) {
                        disconnectSocketOnly()
                        onDisconnected("Liaison Wi-Fi Direct fermée.")
                    }
                }
            }
        }
    }

    fun hasPermissions(): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun ensureInitialized(): Boolean {
        val mgr = manager ?: run {
            _status.value = "Wi-Fi Direct non supporté sur cet appareil."
            return false
        }
        if (channel == null) {
            channel = mgr.initialize(context, Looper.getMainLooper(), null)
        }
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(p2pReceiver, filter, Context.RECEIVER_EXPORTED)
                } else {
                    context.registerReceiver(p2pReceiver, filter)
                }
                receiverRegistered = true
            }
        }
        return channel != null
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        if (!hasPermissions()) {
            _status.value = "Autorisation Wi-Fi à proximité requise."
            return
        }
        if (!ensureInitialized()) return
        val mgr = manager ?: return
        val ch = channel ?: return

        _isScanning.value = true
        _status.value = "Recherche d'appareils Wi-Fi Direct…"
        mgr.discoverPeers(ch, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                _status.value = "Scan Wi-Fi Direct actif…"
            }

            override fun onFailure(reason: Int) {
                _isScanning.value = false
                _status.value = when (reason) {
                    WifiP2pManager.P2P_UNSUPPORTED -> "Wi-Fi Direct non supporté sur ce modèle."
                    WifiP2pManager.BUSY -> "Wi-Fi Direct occupé, réessayez."
                    else -> "Activez le Wi-Fi et la localisation si nécessaire."
                }
            }
        })
    }

    @SuppressLint("MissingPermission")
    fun connectToPeer(address: String, displayName: String) {
        if (!hasPermissions()) {
            _status.value = "Autorisation Wi-Fi à proximité requise."
            return
        }
        if (!ensureInitialized()) return
        val mgr = manager ?: return
        val ch = channel ?: return

        lastPeerName = displayName
        val config = WifiP2pConfig().apply {
            deviceAddress = address
            wps.setup = WpsInfo.PBC
        }
        _status.value = "Invitation Wi-Fi Direct envoyée à $displayName…"
        mgr.connect(ch, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                _status.value = "En attente d'acceptation sur $displayName…"
            }

            override fun onFailure(reason: Int) {
                _status.value = "Impossible de contacter $displayName (code $reason)."
                onDisconnected("Échec Wi-Fi Direct.")
            }
        })
    }

    private fun handleConnectionInfo(info: WifiP2pInfo) {
        if (!info.groupFormed) return
        val ownerAddress = info.groupOwnerAddress?.hostAddress ?: return
        disconnectSocketOnly()

        socketJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = if (info.isGroupOwner) {
                    _status.value = "Groupe Wi-Fi Direct créé · Attente du canal de synchro…"
                    val server = ServerSocket(TCP_PORT)
                    serverSocket = server
                    server.accept()
                } else {
                    _status.value = "Connexion directe vers $ownerAddress…"
                    connectWithRetry(ownerAddress)
                }
                if (socket == null) {
                    _status.value = "Délai dépassé sur le canal Wi-Fi Direct."
                    onDisconnected("Délai Wi-Fi Direct dépassé.")
                    return@launch
                }
                handleConnectedSocket(socket, lastPeerName)
            } catch (e: Exception) {
                if (isActive) {
                    _status.value = "Erreur canal Wi-Fi Direct : ${e.localizedMessage ?: "inconnue"}"
                    onDisconnected(e.localizedMessage)
                }
            }
        }
    }

    private suspend fun connectWithRetry(host: String): Socket? {
        repeat(6) { attempt ->
            try {
                val s = Socket()
                s.connect(InetSocketAddress(host, TCP_PORT), 2500)
                return s
            } catch (_: Exception) {
                delay(700L * (attempt + 1))
            }
        }
        return null
    }

    private suspend fun handleConnectedSocket(socket: Socket, peerName: String) {
        activeSocket = socket
        writer = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
        _status.value = "Connecté à $peerName via Wi-Fi Direct"
        onConnected(peerName)

        try {
            val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
            while (socket.isConnected && !socket.isClosed) {
                val line = reader.readLine() ?: break
                val packet = SyncJsonCodec.decode(line)
                if (packet != null) {
                    onPacketReceived(packet, peerName)
                }
            }
        } catch (_: Exception) {
            // Closed
        } finally {
            withContext(Dispatchers.Main) {
                disconnectSocketOnly()
                onDisconnected("Connexion Wi-Fi Direct terminée.")
            }
        }
    }

    suspend fun sendPacket(packet: SyncPacket): Boolean = withContext(Dispatchers.IO) {
        val currentWriter = writer ?: return@withContext false
        return@withContext try {
            val encoded = SyncJsonCodec.encode(packet)
            synchronized(currentWriter) {
                currentWriter.write(encoded)
                currentWriter.newLine()
                currentWriter.flush()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isConnected(): Boolean = activeSocket?.isConnected == true && activeSocket?.isClosed == false

    private fun disconnectSocketOnly() {
        socketJob?.cancel()
        socketJob = null
        runCatching { writer?.close() }
        runCatching { activeSocket?.close() }
        runCatching { serverSocket?.close() }
        writer = null
        activeSocket = null
        serverSocket = null
    }

    fun disconnect() {
        disconnectSocketOnly()
        val mgr = manager
        val ch = channel
        if (mgr != null && ch != null) {
            runCatching { mgr.removeGroup(ch, null) }
        }
    }

    fun release() {
        disconnect()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(p2pReceiver) }
            receiverRegistered = false
        }
    }
}
