package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Elevator
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LedgerCategory
import com.example.data.model.MonthStatus
import com.example.data.model.ResidentColorPalette
import com.example.data.model.SyncTransport
import com.example.data.repository.CategoryBreakdown
import com.example.data.repository.MonthlyCashflowPoint
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.MonoBadgeStyle
import com.example.util.Formatters
import com.example.util.MonthUtils

fun parseNeighborColor(hex: String): Color {
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }
        .getOrElse { Color(0xFF0F5C4D) }
}

@Composable
fun SyndicCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val semantic = LocalSyndicColors.current
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        tonalElevation = 1.dp
    ) {
        content()
    }
}

@Composable
fun AnnualYearProgressStrip(
    year: Int,
    monthsStatuses: List<Pair<String, MonthStatus>>,
    paidMonthsCount: Int,
    yearProgress: Float,
    modifier: Modifier = Modifier,
    showMonthInitials: Boolean = false
) {
    val semantic = LocalSyndicColors.current
    val currentMonth = MonthUtils.currentMonthKey()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Progression $year : $paidMonthsCount/12 mois",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${(yearProgress * 100).toInt()} %",
                style = MonoBadgeStyle.copy(fontSize = 11.sp),
                color = if (yearProgress >= 0.99f) semantic.paid else MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            val monthInitials = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
            monthsStatuses.forEachIndexed { idx, (mk, status) ->
                val isFuture = mk > currentMonth
                val color = when {
                    status == MonthStatus.PAYE -> semantic.paid
                    status == MonthStatus.PARTIEL -> semantic.partial
                    isFuture -> MaterialTheme.colorScheme.surfaceVariant
                    else -> semantic.overdue.copy(alpha = 0.72f)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (showMonthInitials) 10.dp else 7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(color)
                    )
                    if (showMonthInitials) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = monthInitials.getOrElse(idx) { "" },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ColorTagPicker(
    selectedHex: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ResidentColorPalette.options.forEach { opt ->
            val color = parseNeighborColor(opt.hex)
            val isSelected = selectedHex.equals(opt.hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onSelect(opt.hex) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isSelected) 36.dp else 30.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.6f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = opt.labelFr,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatusPill(
    status: MonthStatus,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSyndicColors.current
    val (fg, bg) = when (status) {
        MonthStatus.PAYE -> semantic.paid to semantic.paidContainer
        MonthStatus.PARTIEL -> semantic.partial to semantic.partialContainer
        MonthStatus.IMPAYE -> semantic.overdue to semantic.overdueContainer
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(99.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Text(
                text = status.labelFr,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CompactTag(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    monospace: Boolean = false
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = if (monospace) MonoBadgeStyle else MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SyncStatusChip(
    isConnected: Boolean,
    transport: SyncTransport?,
    pendingCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSyndicColors.current
    val bg = if (isConnected) semantic.syncContainer else Color.Black.copy(alpha = 0.35f)
    val fg = if (isConnected) semantic.sync else Color.White
    val label = when {
        isConnected && transport != null -> "${transport.labelFr} actif"
        pendingCount > 0 -> "Hors ligne · $pendingCount en att."
        else -> "Hors ligne"
    }
    val icon = when {
        isConnected && transport == SyncTransport.WIFI_DIRECT -> Icons.Rounded.Wifi
        isConnected -> Icons.Rounded.Bluetooth
        pendingCount > 0 -> Icons.Rounded.Sync
        else -> Icons.Rounded.CloudOff
    }

    Surface(
        modifier = modifier
            .testTag("sync_status_chip")
            .clickable(onClick = onClick),
        color = bg,
        shape = RoundedCornerShape(99.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MonthSelectorBar(
    monthKey: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSyndicColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onPrevious, modifier = Modifier.testTag("month_prev_button")) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Mois précédent")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = MonthUtils.formatMonthLabel(monthKey),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Période sélectionnée",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.testTag("month_next_button")) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Mois suivant")
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onActionClick != null) {
            Surface(
                modifier = Modifier.clickable(onClick = onActionClick),
                shape = RoundedCornerShape(8.dp),
                color = Color.Transparent
            ) {
                Text(
                    text = actionLabel,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun CashflowBarChart(
    points: List<MonthlyCashflowPoint>,
    currency: String,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSyndicColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    if (points.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.ReceiptLong,
            title = "Aucune donnée",
            subtitle = "Ajoutez des recettes et dépenses pour visualiser l'évolution."
        )
        return
    }

    val maxVal = points.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(100.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = semantic.income, label = "Recettes")
            LegendDot(color = semantic.expense, label = "Dépenses")
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "Max ${Formatters.money(maxVal, currency)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
            val h = size.height
            val w = size.width
            repeat(3) { i ->
                val y = h * (i / 2f)
                drawLine(color = gridColor, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1.dp.toPx())
            }
            val groupWidth = w / points.size
            val barWidth = (groupWidth * 0.28f).coerceAtMost(24.dp.toPx())
            val gap = 6.dp.toPx()
            points.forEachIndexed { index, point ->
                val centerX = groupWidth * index + groupWidth / 2f
                val incH = ((point.income / maxVal).toFloat() * (h - 6.dp.toPx())).coerceAtLeast(3.dp.toPx())
                val expH = ((point.expense / maxVal).toFloat() * (h - 6.dp.toPx())).coerceAtLeast(3.dp.toPx())
                drawRoundRect(
                    color = semantic.income,
                    topLeft = Offset(centerX - barWidth - gap / 2f, h - incH),
                    size = Size(barWidth, incH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawRoundRect(
                    color = semantic.expense,
                    topLeft = Offset(centerX + gap / 2f, h - expH),
                    size = Size(barWidth, expH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { point ->
                Text(
                    text = point.shortLabel,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ExpenseDonutChart(
    items: List<CategoryBreakdown>,
    totalExpense: Double,
    currency: String,
    modifier: Modifier = Modifier
) {
    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        LocalSyndicColors.current.partial,
        LocalSyndicColors.current.overdue,
        Color(0xFF5C6B73)
    )
    if (items.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.ReceiptLong,
            title = "Aucune dépense",
            subtitle = "Enregistrez vos factures d'immeuble pour afficher la répartition."
        )
        return
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 18.dp.toPx()
                var startAngle = -90f
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                val arcSize = Size(diameter, diameter)
                items.take(6).forEachIndexed { idx, item ->
                    val sweep = (item.share * 360f).coerceAtLeast(4f)
                    drawArc(
                        color = palette[idx % palette.size],
                        startAngle = startAngle,
                        sweepAngle = (sweep - 2.5f).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    Formatters.money(totalExpense, currency),
                    style = MonoAmountStyle.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.take(5).forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(palette[idx % palette.size]))
                        Text(
                            text = item.category.labelFr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${(item.share * 100).toInt()} %",
                        style = MonoBadgeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

fun categoryIcon(category: LedgerCategory): ImageVector = when (category) {
    LedgerCategory.COTISATION -> Icons.Rounded.Paid
    LedgerCategory.COTISATION_EXTRA -> Icons.Rounded.VolunteerActivism
    LedgerCategory.PARKING -> Icons.Rounded.DirectionsCar
    LedgerCategory.SUBVENTION -> Icons.Rounded.HomeWork
    LedgerCategory.AUTRE_RECETTE -> Icons.Rounded.Paid
    LedgerCategory.ELECTRICITE -> Icons.Rounded.Bolt
    LedgerCategory.EAU -> Icons.Rounded.WaterDrop
    LedgerCategory.ASCENSEUR -> Icons.Rounded.Elevator
    LedgerCategory.NETTOYAGE -> Icons.Rounded.CleaningServices
    LedgerCategory.GARDIENNAGE -> Icons.Rounded.Security
    LedgerCategory.TRAVAUX -> Icons.Rounded.Build
    LedgerCategory.ASSURANCE -> Icons.Rounded.Shield
    LedgerCategory.ADMINISTRATION -> Icons.Rounded.ReceiptLong
    LedgerCategory.AUTRE_DEPENSE -> Icons.Rounded.ReceiptLong
}
