package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.cloud.CloudAuthHelper
import com.example.data.model.AttachmentEntity
import com.example.ui.SyndicUiState
import com.example.ui.theme.LocalSyndicColors
import com.example.util.AttachmentStorage
import com.example.util.Formatters
import com.google.firebase.auth.FirebaseUser

@Composable
fun AttachmentThumbnailStrip(
    existingAttachments: List<AttachmentEntity>,
    pendingUris: List<Uri> = emptyList(),
    onPreviewExisting: (AttachmentEntity) -> Unit,
    onRemoveExisting: (AttachmentEntity) -> Unit,
    onRemovePendingUri: (Uri) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (existingAttachments.isEmpty() && pendingUris.isEmpty()) return
    val context = LocalContext.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        existingAttachments.forEach { att ->
            val file = remember(att.localFileName) {
                AttachmentStorage.resolveFile(context, att.localFileName)
            }
            val isImage = att.mimeType.startsWith("image/")
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .clickable { onPreviewExisting(att) }
                    .testTag("attachment_thumb_${att.syncId}")
            ) {
                if (isImage && file != null && file.exists()) {
                    AsyncImage(
                        model = file,
                        contentDescription = att.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.Description,
                            contentDescription = att.displayName,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = att.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .clickable { onRemoveExisting(att) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Retirer ${att.displayName}",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        pendingUris.forEach { uri ->
            val mime = remember(uri) {
                runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            }
            val isImage = mime.startsWith("image/") || mime.isEmpty()
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                    .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
            ) {
                if (isImage) {
                    AsyncImage(
                        model = uri,
                        contentDescription = "Nouvelle photo sélectionnée",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.Description,
                            contentDescription = "Document sélectionné",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "À joindre",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error)
                        .clickable { onRemovePendingUri(uri) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Annuler la sélection",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AttachmentPreviewDialog(
    attachment: AttachmentEntity,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val file = remember(attachment.localFileName) {
        AttachmentStorage.resolveFile(context, attachment.localFileName)
    }
    val isImage = attachment.mimeType.startsWith("image/")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = attachment.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${AttachmentStorage.formatByteSize(attachment.byteSize)} · ${Formatters.dateTime(attachment.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer l'aperçu")
                    }
                }

                if (isImage && file != null && file.exists()) {
                    AsyncImage(
                        model = file,
                        contentDescription = attachment.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp, max = 420.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.06f))
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = attachment.displayName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = if (file != null && file.exists()) {
                                    "Document enregistré localement (${attachment.mimeType}). Synchronisé avec le gardien et votre compte Google."
                                } else {
                                    "En attente de réception du fichier depuis l'appareil distant."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = {
                            onDelete()
                            onDismiss()
                        }
                    ) {
                        Text("Supprimer", color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = onDismiss) {
                        Text("Fermer")
                    }
                }
            }
        }
    }
}

@Composable
fun GoogleCloudBackupCard(
    state: SyndicUiState,
    onSignedIn: (FirebaseUser) -> Unit,
    onSignedOut: () -> Unit,
    onAuthError: (String) -> Unit,
    onBackupNow: () -> Unit,
    onRestoreNow: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalSyndicColors.current
    var isSigningIn by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }
    var showAlternativeSignIn by remember { mutableStateOf(false) }

    SyndicCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.isCloudSignedIn) semantic.paidContainer
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isCloudSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.AccountCircle,
                        contentDescription = "Compte Google Cloud",
                        tint = if (state.isCloudSignedIn) semantic.paid else MaterialTheme.colorScheme.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Compte Google & Sauvegarde Cloud",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (state.isCloudSignedIn) {
                            state.cloudUserEmail ?: state.cloudUserDisplayName ?: "Connecté"
                        } else {
                            "Conservez vos données et photos en ligne"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.isCloudSignedIn) semantic.paid else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!state.isCloudSignedIn) {
                Text(
                    text = "Connectez votre compte Google pour sauvegarder automatiquement tous les voisins, paiements, factures et photos en ligne, même si vous changez de téléphone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                authErrorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth().testTag("google_sign_in_error_box")
                    ) {
                        Text(
                            text = err,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
                Button(
                    onClick = {
                        isSigningIn = true
                        authErrorMessage = null
                        CloudAuthHelper.onGoogleSignInClicked(
                            context = context,
                            scope = scope,
                            onAuthSuccess = { user ->
                                isSigningIn = false
                                authErrorMessage = null
                                showAlternativeSignIn = false
                                onSignedIn(user)
                            },
                            onAuthError = { msg ->
                                isSigningIn = false
                                authErrorMessage = msg
                                showAlternativeSignIn = true
                                onAuthError(msg)
                            },
                            onAuthCancelled = { hint ->
                                isSigningIn = false
                                if (!hint.isNullOrBlank()) {
                                    authErrorMessage = hint
                                    showAlternativeSignIn = true
                                }
                            },
                            useAlternativeOption = false
                        )
                    },
                    enabled = !isSigningIn,
                    modifier = Modifier.fillMaxWidth().testTag("google_sign_in_button")
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Connexion…")
                    } else {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Se connecter avec Google")
                    }
                }
                if (showAlternativeSignIn) {
                    OutlinedButton(
                        onClick = {
                            isSigningIn = true
                            authErrorMessage = null
                            CloudAuthHelper.onGoogleSignInClicked(
                                context = context,
                                scope = scope,
                                onAuthSuccess = { user ->
                                    isSigningIn = false
                                    authErrorMessage = null
                                    showAlternativeSignIn = false
                                    onSignedIn(user)
                                },
                                onAuthError = { msg ->
                                    isSigningIn = false
                                    authErrorMessage = msg
                                    onAuthError(msg)
                                },
                                onAuthCancelled = { hint ->
                                    isSigningIn = false
                                    if (!hint.isNullOrBlank()) {
                                        authErrorMessage = hint
                                    }
                                },
                                useAlternativeOption = true
                            )
                        },
                        enabled = !isSigningIn,
                        modifier = Modifier.fillMaxWidth().testTag("google_sign_in_alt_button")
                    ) {
                        Text("Essayer la méthode alternative")
                    }
                }
            } else {
                // Sauvegarde automatique active pour Syndic et Gardien dès qu'un compte Google est connecté
                val hasPending = state.pendingCloudChangesCount > 0
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasPending) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        semantic.paidContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = when {
                                state.settings.lastCloudBackupTimestamp <= 0L ->
                                    "Aucune synchronisation Google effectuée"
                                hasPending ->
                                    "${state.pendingCloudChangesCount} changement(s) en attente de synchronisation Google"
                                else ->
                                    "À jour avec Google"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (hasPending) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                semantic.paid
                            }
                        )
                        if (state.settings.lastCloudBackupTimestamp > 0L) {
                            Text(
                                text = "Dernière synchro Google : ${Formatters.dateTime(state.settings.lastCloudBackupTimestamp)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val statusText = state.lastCloudDiffSummary ?: state.cloudStatusMessage
                        statusText?.takeIf { it.isNotBlank() }?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sauvegarde Google automatique",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Inclut voisins, paiements, caisse, catégories personnalisées et intitulés enregistrés (Syndic & Gardien).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    androidx.compose.material3.Switch(
                        checked = state.settings.autoCloudBackupEnabled,
                        onCheckedChange = onToggleAutoBackup,
                        modifier = Modifier.testTag("auto_cloud_backup_switch")
                    )
                }

                Button(
                    onClick = onBackupNow,
                    enabled = !state.isCloudBusy,
                    modifier = Modifier.fillMaxWidth().testTag("cloud_backup_now_button")
                ) {
                    if (state.isCloudBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Synchroniser avec Google", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onRestoreNow,
                    enabled = !state.isCloudBusy,
                    modifier = Modifier.fillMaxWidth().testTag("cloud_restore_now_button")
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Récupérer depuis Google", maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        CloudAuthHelper.signOut(
                            context = context,
                            scope = scope,
                            onSignOutComplete = onSignedOut
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("google_sign_out_button")
                ) {
                    Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Déconnecter le compte Google")
                }
            }
        }
    }
}
