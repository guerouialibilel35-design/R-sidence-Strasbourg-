package com.example.sync

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.SyncTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
import java.util.UUID

class BluetoothSyncManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onPacketReceived: (SyncPacket, String) -> Unit,
    private val onConnected: (String) -> Unit,
    private val onDisconnected: (String?) -> Unit
) {
    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("8f7d9e10-3a2c-4f6b-9c01-7e5d2a4b6c88")
        private const val SERVICE_NAME = "SyndicProSync"

        fun requiredPermissions(): Array<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_ADVERTISE
                )
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
    }

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _peers = MutableStateFlow<List<PeerDevice>>(emptyList())
    val peers: StateFlow<List<PeerDevice>> = _peers.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _status = MutableStateFlow("Bluetooth prêt")
    val status: StateFlow<String> = _status.asStateFlow()

    private var serverSocket: BluetoothServerSocket? = null
    private var activeSocket: BluetoothSocket? = null
    private var writer: BufferedWriter? = null
    private var listenJob: Job? = null
    private var readJob: Job? = null
    private var receiverRegistered = false

    private val discoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (device != null && hasConnectPermission()) {
                        val name = runCatching { device.name }.getOrNull() ?: "Appareil ${device.address.takeLast(5)}"
                        val peer = PeerDevice(
                            id = device.address,
                            name = name,
                            address = device.address,
                            transport = SyncTransport.BLUETOOTH,
                            isPaired = device.bondState == BluetoothDevice.BOND_BONDED
                        )
                        val updated = _peers.value.toMutableList()
                        val idx = updated.indexOfFirst { it.address == peer.address }
                        if (idx >= 0) updated[idx] = peer else updated.add(peer)
                        _peers.value = updated.sortedByDescending { it.isPaired }
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanning.value = false
                    _status.value = "${_peers.value.size} appareil(s) Bluetooth disponible(s)"
                }
            }
        }
    }

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    fun isAvailableAndEnabled(): Boolean {
        val bt = adapter ?: return false
        return runCatching { bt.isEnabled }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices() {
        val bt = adapter
        if (bt == null) {
            _status.value = "Bluetooth non disponible sur cet appareil."
            return
        }
        if (!hasConnectPermission()) {
            _status.value = "Autorisation Bluetooth requise."
            return
        }
        if (!isAvailableAndEnabled()) {
            _status.value = "Activez le Bluetooth pour détecter le smartphone du gardien."
            return
        }
        val paired = runCatching { bt.bondedDevices }.getOrNull().orEmpty().map { dev ->
            PeerDevice(
                id = dev.address,
                name = runCatching { dev.name }.getOrNull() ?: dev.address,
                address = dev.address,
                transport = SyncTransport.BLUETOOTH,
                isPaired = true
            )
        }
        val currentDiscovered = _peers.value.filter { p -> paired.none { it.address == p.address } }
        _peers.value = paired + currentDiscovered
        _status.value = "${paired.size} appareil(s) appairé(s) détecté(s)."
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        val bt = adapter
        if (bt == null) {
            _status.value = "Aucun module Bluetooth détecté."
            return
        }
        if (!hasScanPermission() || !hasConnectPermission()) {
            _status.value = "Autorisations Bluetooth manquantes."
            return
        }
        if (!isAvailableAndEnabled()) {
            _status.value = "Veuillez d'abord activer le Bluetooth."
            return
        }
        registerReceiverIfNeeded()
        refreshPairedDevices()
        runCatching {
            if (bt.isDiscovering) bt.cancelDiscovery()
            val started = bt.startDiscovery()
            _isScanning.value = started
            _status.value = if (started) {
                "Recherche Bluetooth en cours…"
            } else {
                "Impossible de démarrer le scan Bluetooth."
            }
        }.onFailure {
            _isScanning.value = false
            _status.value = "Erreur Bluetooth : ${it.localizedMessage ?: "inconnue"}"
        }
    }

    @SuppressLint("MissingPermission")
    fun startServerListening() {
        val bt = adapter
        if (bt == null) {
            _status.value = "Bluetooth non disponible."
            return
        }
        if (!hasConnectPermission()) {
            _status.value = "Autorisation Bluetooth requise."
            return
        }
        if (!isAvailableAndEnabled()) {
            _status.value = "Activez le Bluetooth pour recevoir une connexion."
            return
        }
        stopServer()
        listenJob = scope.launch(Dispatchers.IO) {
            try {
                serverSocket = bt.listenUsingRfcommWithServiceRecord(SERVICE_NAME, SERVICE_UUID)
                _isListening.value = true
                _status.value = "En attente de connexion Bluetooth (Syndic / Gardien)…"
                val socket = serverSocket?.accept() ?: return@launch
                _isListening.value = false
                runCatching { serverSocket?.close() }
                serverSocket = null
                val peerName = runCatching { socket.remoteDevice?.name }.getOrNull() ?: "Smartphone pairé"
                handleConnectedSocket(socket, peerName)
            } catch (e: Exception) {
                _isListening.value = false
                if (isActive) {
                    _status.value = "Serveur Bluetooth arrêté (${e.localizedMessage ?: "fermé"})."
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToPeer(address: String) {
        val bt = adapter ?: return
        if (!hasConnectPermission()) {
            _status.value = "Autorisation Bluetooth requise."
            return
        }
        if (!isAvailableAndEnabled()) {
            _status.value = "Activez le Bluetooth avant de vous connecter."
            return
        }
        disconnect()
        scope.launch(Dispatchers.IO) {
            try {
                runCatching { if (bt.isDiscovering) bt.cancelDiscovery() }
                _isScanning.value = false
                val device = bt.getRemoteDevice(address)
                val peerName = runCatching { device.name }.getOrNull() ?: address
                _status.value = "Connexion Bluetooth à $peerName…"
                val socket = device.createRfcommSocketToServiceRecord(SERVICE_UUID)
                socket.connect()
                handleConnectedSocket(socket, peerName)
            } catch (e: Exception) {
                _status.value = "Échec connexion Bluetooth : vérifiez que l'autre téléphone écoute."
                onDisconnected(e.localizedMessage)
            }
        }
    }

    private fun handleConnectedSocket(socket: BluetoothSocket, peerName: String) {
        activeSocket = socket
        writer = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
        _status.value = "Connecté à $peerName via Bluetooth"
        onConnected(peerName)

        readJob?.cancel()
        readJob = scope.launch(Dispatchers.IO) {
            try {
                val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
                while (isActive && socket.isConnected) {
                    val line = reader.readLine() ?: break
                    val packet = SyncJsonCodec.decode(line)
                    if (packet != null) {
                        onPacketReceived(packet, peerName)
                    }
                }
            } catch (_: Exception) {
                // Socket closed
            } finally {
                withContext(Dispatchers.Main) {
                    cleanupActiveSocket()
                    onDisconnected("Connexion Bluetooth interrompue.")
                }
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

    fun isConnected(): Boolean = activeSocket?.isConnected == true

    fun stopServer() {
        listenJob?.cancel()
        listenJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _isListening.value = false
    }

    fun disconnect() {
        stopServer()
        readJob?.cancel()
        readJob = null
        cleanupActiveSocket()
    }

    private fun cleanupActiveSocket() {
        runCatching { writer?.close() }
        runCatching { activeSocket?.close() }
        writer = null
        activeSocket = null
    }

    private fun registerReceiverIfNeeded() {
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(discoveryReceiver, filter, Context.RECEIVER_EXPORTED)
                } else {
                    context.registerReceiver(discoveryReceiver, filter)
                }
                receiverRegistered = true
            }
        }
    }

    fun release() {
        disconnect()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(discoveryReceiver) }
            receiverRegistered = false
        }
    }
}
