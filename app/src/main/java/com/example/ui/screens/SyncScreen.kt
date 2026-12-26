package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.SyncLogEntity
import com.example.data.model.SyncTransport
import com.example.data.model.UserRole
import com.example.sync.ConnectionPhase
import com.example.sync.PeerDevice
import com.example.ui.SyndicUiState
import com.example.ui.components.CompactTag
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GoogleCloudBackupCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SyndicCard
import com.example.ui.theme.LocalSyndicColors
import com.example.util.Formatters
import com.google.firebase.auth.FirebaseUser

@Composable
fun SyncScreen(
    state: SyndicUiState,
    onSelectTransport: (SyncTransport) -> Unit,
    onSetRole: (UserRole) -> Unit,
    onOpenAdminPinSetup: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onStartScan: (SyncTransport) -> Unit,
    onToggleListening: () -> Unit,
    onConnectPeer: (PeerDevice) -> Unit,
    onDisconnect: () -> Unit,
    onTriggerSync: () -> Unit,
    onOpenSettings: () -> Unit,
    onCloudSignedIn: (FirebaseUser) -> Unit,
    onCloudSignedOut: () -> Unit,
    onCloudAuthError: (String) -> Unit,
    onBackupCloudNow: () -> Unit,
    onRestoreCloudNow: () -> Unit,
    onToggleAutoCloudBackup: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSyndicColors.current
    val syncState = state.syncState
    val isAdmin = state.settings.userRole == UserRole.SYNDIC
    val isConnected = syncState.phase == ConnectionPhase.CONNECTED
    val previewBanner = if (LocalInspectionMode.current) painterResource(R.drawable.img_sync_banner) else null
    val peers = if (syncState.activeTransport == SyncTransport.BLUETOOTH) {
        syncState.bluetoothPeers
    } else {
        syncState.wifiDirectPeers
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sync Hors Ligne P2P",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Échange temps réel Syndic ↔ Gardien (fiches, paiements, factures & photos)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isAdmin) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("sync_settings_button")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Paramètres")
                    }
                }
            }
        }

        // Bannière visuelle de synchronisation P2P
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = Color.Transparent
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                ) {
                    AsyncImage(
                        model = R.drawable.img_sync_banner,
                        contentDescription = "Synchronisation entre deux smartphones",
                        placeholder = previewBanner,
                        error = previewBanner,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x5508261F), Color(0xDC08261F))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = if (isConnected) semantic.paid else Color.White.copy(alpha = 0.2f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = syncState.phase.labelFr,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                            if (state.pendingSyncCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.secondary
                                ) {
                                    Text(
                                        text = "${state.pendingSyncCount} en attente",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Column {
                            Text(
                                text = if (isConnected) {
                                    "Lié à ${syncState.connectedPeerName ?: "Appareil"}"
                                } else {
                                    "Base locale autonome active"
                                },
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = syncState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.86f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Rôle du smartphone + synchronisation automatique
        item {
            SyndicCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Rôle de ce smartphone",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (state.settings.isRoleLockEnabled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.settings.isRoleLockEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = if (state.settings.isRoleLockEnabled) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = if (state.settings.isRoleLockEnabled) "Protégé" else "Libre",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (state.settings.isRoleLockEnabled) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserRole.entries.forEach { role ->
                            FilterChip(
                                selected = state.settings.userRole == role,
                                onClick = { onSetRole(role) },
                                label = { Text(role.labelFr) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Smartphone,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("role_chip_${role.name.lowercase()}")
                            )
                        }
                    }
                    if (isAdmin) {
                        OutlinedButton(
                            onClick = onOpenAdminPinSetup,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sync_admin_pin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (state.settings.isRoleLockEnabled) {
                                    "Gérer le code admin du rôle"
                                } else {
                                    "Protéger le rôle par code admin"
                                }
                            )
                        }
                    }
                    if (isAdmin) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Synchronisation automatique",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Envoie instantanément paiements, fiches, factures et photos dès la connexion.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.settings.autoSyncEnabled,
                                onCheckedChange = onToggleAutoSync,
                                modifier = Modifier.testTag("auto_sync_switch")
                            )
                        }
                    }
                    if (state.settings.lastSyncTimestamp > 0L) {
                        Text(
                            text = "Dernière synchronisation : ${Formatters.dateTime(state.settings.lastSyncTimestamp)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Sauvegarde & synchro Google (visible uniquement pour l'admin Syndic)
        if (isAdmin) {
            item {
                GoogleCloudBackupCard(
                    state = state,
                    onSignedIn = onCloudSignedIn,
                    onSignedOut = onCloudSignedOut,
                    onAuthError = onCloudAuthError,
                    onBackupNow = onBackupCloudNow,
                    onRestoreNow = onRestoreCloudNow,
                    onToggleAutoBackup = onToggleAutoCloudBackup
                )
            }
        }

        // Sélecteur Bluetooth / Wi-Fi Direct
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TransportCard(
                    transport = SyncTransport.BLUETOOTH,
                    selected = syncState.activeTransport == SyncTransport.BLUETOOTH,
                    subtitle = "Appairage simple & portée pièce",
                    onClick = { onSelectTransport(SyncTransport.BLUETOOTH) },
                    modifier = Modifier.weight(1f).testTag("transport_bluetooth")
                )
                TransportCard(
                    transport = SyncTransport.WIFI_DIRECT,
                    selected = syncState.activeTransport == SyncTransport.WIFI_DIRECT,
                    subtitle = "Transfert rapide sans routeur",
                    onClick = { onSelectTransport(SyncTransport.WIFI_DIRECT) },
                    modifier = Modifier.weight(1f).testTag("transport_wifi_direct")
                )
            }
        }

        // Boutons de contrôle P2P
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isConnected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onTriggerSync,
                            enabled = !syncState.isSyncingNow,
                            modifier = Modifier.weight(1f).testTag("sync_now_button")
                        ) {
                            if (syncState.isSyncingNow) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Envoyer les maj")
                        }
                        OutlinedButton(
                            onClick = onDisconnect,
                            modifier = Modifier.testTag("disconnect_peer_button")
                        ) {
                            Icon(Icons.Rounded.LinkOff, contentDescription = "Déconnecter", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Couper")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onStartScan(syncState.activeTransport) },
                            modifier = Modifier.weight(1f).testTag("scan_peers_button")
                        ) {
                            if (syncState.isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = if (syncState.activeTransport == SyncTransport.BLUETOOTH) {
                                        Icons.Rounded.BluetoothSearching
                                    } else Icons.Rounded.Radar,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (syncState.isScanning) "Recherche…" else "Détecter")
                        }
                        if (syncState.activeTransport == SyncTransport.BLUETOOTH) {
                            OutlinedButton(
                                onClick = onToggleListening,
                                colors = if (syncState.isListening) {
                                    ButtonDefaults.outlinedButtonColors(contentColor = semantic.sync)
                                } else ButtonDefaults.outlinedButtonColors(),
                                modifier = Modifier.weight(1f).testTag("listen_bluetooth_button")
                            ) {
                                Icon(Icons.Rounded.PhonelinkSetup, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (syncState.isListening) "Écoute active" else "Recevoir")
                            }
                        }
                    }
                }
            }
        }

        // Liste des appareils détectés
        item {
            SectionHeader(
                title = if (syncState.activeTransport == SyncTransport.BLUETOOTH) {
                    "Appareils Bluetooth (${peers.size})"
                } else {
                    "Smartphones Wi-Fi Direct (${peers.size})"
                }
            )
        }

        if (peers.isEmpty()) {
            item {
                SyndicCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyStateView(
                        icon = if (syncState.activeTransport == SyncTransport.BLUETOOTH) {
                            Icons.Rounded.Bluetooth
                        } else Icons.Rounded.Wifi,
                        title = "Aucun smartphone détecté",
                        subtitle = if (syncState.activeTransport == SyncTransport.BLUETOOTH) {
                            "Appuyez sur « Recevoir » sur le téléphone du gardien puis « Détecter » sur le vôtre."
                        } else {
                            "Activez le Wi-Fi sur les deux téléphones puis appuyez sur « Détecter »."
                        }
                    )
                }
            }
        } else {
            items(peers, key = { it.id }) { peer ->
                SyndicCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onConnectPeer(peer) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(semantic.syncContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (peer.transport == SyncTransport.BLUETOOTH) {
                                    Icons.Rounded.Bluetooth
                                } else Icons.Rounded.Wifi,
                                contentDescription = peer.name,
                                tint = semantic.sync
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = peer.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = peer.address,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        CompactTag(
                            text = if (peer.isPaired) "Appairé" else "Connecter",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Journal des synchronisations
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(title = "Journal des échanges")
        }

        if (state.syncLogs.isEmpty()) {
            item {
                Text(
                    text = "Aucun échange enregistré pour le moment.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.syncLogs.take(10), key = { it.id }) { log ->
                SyncLogRow(log = log)
            }
        }
    }
}

@Composable
private fun TransportCard(
    transport: SyncTransport,
    selected: Boolean,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSyndicColors.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) semantic.syncContainer else MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) semantic.sync else semantic.cardBorder
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(
                imageVector = if (transport == SyncTransport.BLUETOOTH) Icons.Rounded.Bluetooth else Icons.Rounded.Wifi,
                contentDescription = transport.labelFr,
                tint = if (selected) semantic.sync else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = transport.labelFr,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun SyncLogRow(log: SyncLogEntity) {
    val semantic = LocalSyndicColors.current
    SyndicCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (log.success) semantic.paid else semantic.overdue,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${log.peerName} · ${SyncTransport.fromName(log.transport).labelFr}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = log.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = Formatters.dateTime(log.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
