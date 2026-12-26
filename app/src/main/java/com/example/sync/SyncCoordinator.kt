package com.example.sync

import android.content.Context
import com.example.data.local.AppPreferences
import com.example.data.local.AppSettings
import com.example.data.model.SyncTransport
import com.example.data.model.UserRole
import com.example.data.repository.SyndicRepository
import com.example.util.AttachmentStorage
import com.example.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SyncCoordinator(
    private val context: Context,
    private val repository: SyndicRepository,
    private val preferences: AppPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(SyncUiState())
    val uiState: StateFlow<SyncUiState> = _uiState.asStateFlow()

    private val bluetoothManager = BluetoothSyncManager(
        context = context,
        scope = scope,
        onPacketReceived = { packet, peerName -> handleIncomingPacket(packet, peerName, SyncTransport.BLUETOOTH) },
        onConnected = { peerName -> handlePeerConnected(peerName, SyncTransport.BLUETOOTH) },
        onDisconnected = { reason -> handlePeerDisconnected(SyncTransport.BLUETOOTH, reason) }
    )

    private val wifiDirectManager = WifiDirectSyncManager(
        context = context,
        scope = scope,
        onPacketReceived = { packet, peerName -> handleIncomingPacket(packet, peerName, SyncTransport.WIFI_DIRECT) },
        onConnected = { peerName -> handlePeerConnected(peerName, SyncTransport.WIFI_DIRECT) },
        onDisconnected = { reason -> handlePeerDisconnected(SyncTransport.WIFI_DIRECT, reason) }
    )

    init {
        scope.launch {
            bluetoothManager.peers.collect { peers ->
                _uiState.update { it.copy(bluetoothPeers = peers) }
            }
        }
        scope.launch {
            wifiDirectManager.peers.collect { peers ->
                _uiState.update { it.copy(wifiDirectPeers = peers) }
            }
        }
        scope.launch {
            bluetoothManager.isScanning.collect { scanning ->
                if (_uiState.value.activeTransport == SyncTransport.BLUETOOTH) {
                    _uiState.update { it.copy(isScanning = scanning) }
                }
            }
        }
        scope.launch {
            wifiDirectManager.isScanning.collect { scanning ->
                if (_uiState.value.activeTransport == SyncTransport.WIFI_DIRECT) {
                    _uiState.update { it.copy(isScanning = scanning) }
                }
            }
        }
        scope.launch {
            bluetoothManager.isListening.collect { listening ->
                _uiState.update {
                    it.copy(
                        isListening = listening,
                        phase = if (listening && it.connectedPeerName == null) ConnectionPhase.LISTENING else it.phase
                    )
                }
            }
        }
        scope.launch {
            bluetoothManager.status.collect { msg ->
                if (_uiState.value.activeTransport == SyncTransport.BLUETOOTH) {
                    _uiState.update { it.copy(statusMessage = msg) }
                }
            }
        }
        scope.launch {
            wifiDirectManager.status.collect { msg ->
                if (_uiState.value.activeTransport == SyncTransport.WIFI_DIRECT) {
                    _uiState.update { it.copy(statusMessage = msg) }
                }
            }
        }
    }

    fun selectTransport(transport: SyncTransport) {
        _uiState.update { it.copy(activeTransport = transport) }
        scope.launch { preferences.setPreferredTransport(transport) }
    }

    fun requiredPermissionsFor(transport: SyncTransport): Array<String> = when (transport) {
        SyncTransport.BLUETOOTH -> BluetoothSyncManager.requiredPermissions()
        SyncTransport.WIFI_DIRECT -> WifiDirectSyncManager.requiredPermissions()
    }

    fun refreshBluetoothPaired() {
        bluetoothManager.refreshPairedDevices()
    }

    fun startDiscovery(transport: SyncTransport = _uiState.value.activeTransport) {
        _uiState.update { it.copy(activeTransport = transport, phase = ConnectionPhase.DISCOVERING) }
        when (transport) {
            SyncTransport.BLUETOOTH -> bluetoothManager.startDiscovery()
            SyncTransport.WIFI_DIRECT -> wifiDirectManager.startDiscovery()
        }
    }

    fun toggleListeningMode() {
        if (bluetoothManager.isListening.value) {
            bluetoothManager.stopServer()
            _uiState.update {
                it.copy(
                    phase = if (it.connectedPeerName != null) ConnectionPhase.CONNECTED else ConnectionPhase.IDLE,
                    statusMessage = "Mode écoute arrêté."
                )
            }
        } else {
            _uiState.update { it.copy(activeTransport = SyncTransport.BLUETOOTH) }
            bluetoothManager.startServerListening()
        }
    }

    fun connectToPeer(peer: PeerDevice) {
        _uiState.update {
            it.copy(
                activeTransport = peer.transport,
                phase = ConnectionPhase.CONNECTING,
                statusMessage = "Connexion à ${peer.name}…"
            )
        }
        when (peer.transport) {
            SyncTransport.BLUETOOTH -> bluetoothManager.connectToPeer(peer.address)
            SyncTransport.WIFI_DIRECT -> wifiDirectManager.connectToPeer(peer.address, peer.name)
        }
    }

    fun disconnect() {
        bluetoothManager.disconnect()
        wifiDirectManager.disconnect()
        _uiState.update {
            it.copy(
                phase = ConnectionPhase.IDLE,
                connectedPeerName = null,
                connectedPeerTransport = null,
                statusMessage = "Mode hors ligne actif · Toutes les modifications sont sauvegardées."
            )
        }
    }

    fun triggerManualSync(fullSync: Boolean = true) {
        val transport = _uiState.value.connectedPeerTransport ?: run {
            _uiState.update {
                it.copy(statusMessage = "Connectez d'abord le téléphone du gardien ou du syndic.")
            }
            return
        }
        scope.launch {
            sendSnapshot(transport, fullSync = fullSync)
        }
    }

    /**
     * Appelé automatiquement à chaque paiement/écriture si auto-sync est activé
     * et qu'un smartphone pair est connecté en Bluetooth ou Wi-Fi Direct.
     */
    fun notifyLocalChange() {
        scope.launch {
            val settings = preferences.settingsFlow.first()
            if (!settings.autoSyncEnabled) return@launch
            val transport = _uiState.value.connectedPeerTransport ?: return@launch
            sendSnapshot(transport, fullSync = false)
        }
    }

    private fun handlePeerConnected(peerName: String, transport: SyncTransport) {
        _uiState.update {
            it.copy(
                phase = ConnectionPhase.CONNECTED,
                connectedPeerName = peerName,
                connectedPeerTransport = transport,
                statusMessage = "Connecté à $peerName (${transport.labelFr}) · Synchronisation auto active"
            )
        }
        scope.launch {
            // Synchronisation initiale bilatérale dès la connexion
            val settings = preferences.settingsFlow.first()
            if (settings.autoSyncEnabled) {
                sendSnapshot(transport, fullSync = true)
            }
        }
    }

    private fun handlePeerDisconnected(transport: SyncTransport, reason: String?) {
        if (_uiState.value.connectedPeerTransport == transport || _uiState.value.connectedPeerTransport == null) {
            _uiState.update {
                it.copy(
                    phase = ConnectionPhase.IDLE,
                    connectedPeerName = null,
                    connectedPeerTransport = null,
                    statusMessage = reason ?: "Mode hors ligne actif."
                )
            }
        }
    }

    private suspend fun sendSnapshot(transport: SyncTransport, fullSync: Boolean) {
        _uiState.update { it.copy(isSyncingNow = true) }
        val settings: AppSettings = preferences.settingsFlow.first()
        val snapshot = repository.getSnapshotForSync(fullSync = fullSync)
        val totalToSend = snapshot.residents.size + snapshot.payments.size +
            snapshot.ledgerEntries.size + snapshot.extraAssessments.size +
            snapshot.extraContributions.size + snapshot.attachments.size

        if (totalToSend == 0 && !fullSync) {
            _uiState.update { it.copy(isSyncingNow = false) }
            return
        }

        val isAdminSender = settings.userRole == UserRole.SYNDIC && settings.adminPinUpdatedAt > 0L
        val packet = SyncPacket.fromSnapshot(
            type = if (fullSync) "SYNC_FULL" else "SYNC_DELTA",
            senderName = settings.deviceLabel,
            senderRole = settings.userRole.name,
            snapshot = snapshot,
            adminPinHash = if (isAdminSender) settings.adminPinHash else null,
            adminPinSalt = if (isAdminSender) settings.adminPinSalt else null,
            adminPinUpdatedAt = if (isAdminSender) settings.adminPinUpdatedAt else 0L
        )
        val ok = when (transport) {
            SyncTransport.BLUETOOTH -> bluetoothManager.sendPacket(packet)
            SyncTransport.WIFI_DIRECT -> wifiDirectManager.sendPacket(packet)
        }
        var filesSent = 0
        if (ok) {
            // Envoyer chaque photo / pièce jointe dans un paquet dédié (Base64 NO_WRAP)
            for (att in snapshot.attachments.filter { !it.isDeleted }) {
                val base64 = AttachmentStorage.readBase64ForSync(context, att.localFileName) ?: continue
                val filePacket = SyncPacket(
                    packetType = "SYNC_ATTACHMENT",
                    senderName = settings.deviceLabel,
                    senderRole = settings.userRole.name,
                    timestamp = System.currentTimeMillis(),
                    attachmentPayload = SyncAttachmentDto.fromEntity(att, contentBase64 = base64)
                )
                val sent = when (transport) {
                    SyncTransport.BLUETOOTH -> bluetoothManager.sendPacket(filePacket)
                    SyncTransport.WIFI_DIRECT -> wifiDirectManager.sendPacket(filePacket)
                }
                if (sent) filesSent++
            }
            repository.markSnapshotSynced(snapshot)
            val now = System.currentTimeMillis()
            preferences.setLastSyncTimestamp(now)
            val peerName = _uiState.value.connectedPeerName ?: transport.labelFr
            repository.logSyncEvent(
                transport = transport.name,
                direction = "ENVOI",
                peerName = peerName,
                recordsCount = totalToSend,
                success = true,
                summary = "$totalToSend élément(s) envoyé(s) · ${snapshot.payments.size} mens., $filesSent pièce(s)/photo(s)"
            )
            _uiState.update {
                it.copy(
                    isSyncingNow = false,
                    statusMessage = "$totalToSend élément(s) et $filesSent fichier(s) envoyés à $peerName."
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    isSyncingNow = false,
                    statusMessage = "Échec d'envoi des données. Restent en file d'attente hors ligne."
                )
            }
        }
    }

    private fun handleIncomingPacket(packet: SyncPacket, peerName: String, transport: SyncTransport) {
        scope.launch {
            val settings = preferences.settingsFlow.first()
            when (packet.packetType) {
                "SYNC_ACK" -> {
                    _uiState.update {
                        it.copy(
                            isSyncingNow = false,
                            statusMessage = "Confirmé par $peerName · ${packet.ackCount} mise(s) à jour appliquée(s)."
                        )
                    }
                }
                "SYNC_ATTACHMENT" -> {
                    val dto = packet.attachmentPayload ?: return@launch
                    val b64 = dto.contentBase64
                    if (!b64.isNullOrBlank()) {
                        val writtenSize = AttachmentStorage.writeBase64FromSync(context, dto.localFileName, b64)
                        val entity = dto.toEntity().let {
                            if (writtenSize != null) it.copy(byteSize = writtenSize) else it
                        }
                        repository.upsertSyncedAttachment(entity)
                        _uiState.update {
                            it.copy(statusMessage = "Pièce jointe reçue : ${dto.displayName}")
                        }
                    }
                }
                else -> {
                    val result = repository.mergeIncomingSnapshot(packet.toSnapshot())
                    // Propager le code admin (hash + sel) uniquement depuis un téléphone Syndic
                    if (packet.senderRole == UserRole.SYNDIC.name &&
                        packet.adminPinUpdatedAt > settings.adminPinUpdatedAt
                    ) {
                        val h = packet.adminPinHash.orEmpty()
                        val s = packet.adminPinSalt.orEmpty()
                        if (h.isNotBlank() && s.isNotBlank()) {
                            preferences.setAdminPin(h, s, packet.adminPinUpdatedAt)
                        } else {
                            preferences.clearAdminPin(packet.adminPinUpdatedAt)
                        }
                    }
                    val now = System.currentTimeMillis()
                    preferences.setLastSyncTimestamp(now)
                    repository.logSyncEvent(
                        transport = transport.name,
                        direction = "RECEPTION",
                        peerName = packet.senderName.ifBlank { peerName },
                        recordsCount = result.totalApplied,
                        success = true,
                        summary = "${result.paymentsApplied} paiem., ${result.residentsApplied} voisin(s), ${result.ledgerApplied} écr., ${result.attachmentsApplied} pièce(s) reçus"
                    )
                    // Envoyer un ACK en retour
                    val ack = SyncPacket(
                        packetType = "SYNC_ACK",
                        senderName = settings.deviceLabel,
                        senderRole = settings.userRole.name,
                        timestamp = now,
                        ackCount = result.totalApplied
                    )
                    when (transport) {
                        SyncTransport.BLUETOOTH -> bluetoothManager.sendPacket(ack)
                        SyncTransport.WIFI_DIRECT -> wifiDirectManager.sendPacket(ack)
                    }
                    if (result.totalApplied > 0) {
                        NotificationHelper.showSyncNotification(
                            context = context,
                            title = "Synchronisation réussie (${transport.labelFr})",
                            body = "${result.totalApplied} mise(s) à jour reçue(s) depuis ${packet.senderName.ifBlank { peerName }}."
                        )
                    }
                    _uiState.update {
                        it.copy(
                            statusMessage = "Synchronisé avec ${packet.senderName.ifBlank { peerName }} · ${result.totalApplied} maj appliquée(s)."
                        )
                    }
                }
            }
        }
    }

    fun release() {
        bluetoothManager.release()
        wifiDirectManager.release()
    }
}
