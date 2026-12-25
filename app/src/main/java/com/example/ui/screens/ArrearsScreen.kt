package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.ResidentMonthSummary
import com.example.ui.SyndicUiState
import com.example.ui.components.CompactTag
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.SyndicCard
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.util.Formatters
import com.example.util.MonthUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArrearsScreen(
    state: SyndicUiState,
    onBack: () -> Unit,
    onNotifyAll: () -> Unit,
    onNotifyResident: (ResidentMonthSummary) -> Unit,
    onSmsResident: (ResidentMonthSummary) -> Unit,
    onQuickPay: (ResidentMonthSummary) -> Unit,
    onOpenResident: (String) -> Unit
) {
    val semantic = LocalSyndicColors.current
    val currency = state.settings.currencySymbol

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Impayés & rappels", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("arrears_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = semantic.overdueContainer
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "TOTAL DES IMPAYÉS",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.overdue
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = Formatters.money(state.totalArrearsAmount, currency),
                            style = MonoAmountStyle.copy(fontSize = 30.sp),
                            color = semantic.overdue
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${state.unpaidResidentsCount} voisin(s) · ${state.totalUnpaidMonthsCount} mensualité(s) en attente",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onNotifyAll,
                            enabled = state.arrearsSummaries.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.overdue,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("notify_all_arrears_button")
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Envoyer une notification récapitulative")
                        }
                    }
                }
            }

            if (state.arrearsSummaries.isEmpty()) {
                item {
                    SyndicCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyStateView(
                            icon = Icons.Rounded.CheckCircle,
                            title = "Aucun impayé en cours",
                            subtitle = "Tous les copropriétaires et locataires sont à jour de leurs mensualités."
                        )
                    }
                }
            } else {
                items(state.arrearsSummaries, key = { it.resident.syncId }) { summary ->
                    val r = summary.resident
                    val monthsText = summary.unpaidMonths.joinToString(", ") { MonthUtils.formatMonthShort(it) }
                    SyndicCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOpenResident(r.syncId) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val tagColor = com.example.ui.components.parseNeighborColor(r.colorTagHex)
                                        CompactTag(
                                            text = r.apartmentNumber,
                                            containerColor = tagColor.copy(alpha = 0.16f),
                                            contentColor = tagColor,
                                            monospace = true
                                        )
                                        Text(
                                            text = r.fullName,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Mois dus : $monthsText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = Formatters.money(summary.totalArrears, currency),
                                    style = MonoAmountStyle.copy(fontSize = 17.sp),
                                    color = semantic.overdue
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { onNotifyResident(summary) },
                                    modifier = Modifier.weight(1f).testTag("notify_res_${r.apartmentNumber.lowercase()}")
                                ) {
                                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Rappel")
                                }
                                FilledTonalButton(
                                    onClick = { onSmsResident(summary) },
                                    modifier = Modifier.weight(1f).testTag("sms_res_${r.apartmentNumber.lowercase()}")
                                ) {
                                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("SMS")
                                }
                                Button(
                                    onClick = { onQuickPay(summary) },
                                    modifier = Modifier.weight(1f).testTag("pay_arrear_${r.apartmentNumber.lowercase()}")
                                ) {
                                    Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Payer")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                SectionHeader(title = "Historique des rappels (${state.reminderLogs.size})")
            }

            if (state.reminderLogs.isEmpty()) {
                item {
                    Text(
                        text = "Aucun rappel envoyé pour le moment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(state.reminderLogs.take(15), key = { it.id }) { log ->
                    SyndicCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${log.apartmentNumber} · ${log.residentName}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "${log.channel} · ${Formatters.dateTime(log.sentAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = Formatters.money(log.amountDue, currency),
                                style = MonoAmountStyle.copy(fontSize = 14.sp),
                                color = semantic.overdue
                            )
                        }
                    }
                }
            }
        }
    }
}
