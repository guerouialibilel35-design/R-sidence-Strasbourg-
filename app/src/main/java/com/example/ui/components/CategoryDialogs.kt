package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomLedgerCategory
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerType

@Composable
fun AddCustomCategoryDialog(
    initialType: LedgerType = LedgerType.DEPENSE,
    existingLabels: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onCreate: (label: String, type: LedgerType) -> Unit
) {
    var type by remember { mutableStateOf(initialType) }
    var label by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Nouvelle catégorie", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedgerType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t; errorMsg = null },
                            label = { Text(t.labelFr, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("new_cat_type_${t.name.lowercase()}")
                        )
                    }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it; errorMsg = null },
                    label = { Text("Nom de la catégorie *") },
                    placeholder = { Text("Ex. Jardinage, Plomberie, Interphone…") },
                    singleLine = true,
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { msg -> { Text(msg) } },
                    modifier = Modifier.fillMaxWidth().testTag("new_cat_label_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = label.trim()
                    when {
                        trimmed.length < 2 -> errorMsg = "Saisissez au moins 2 caractères."
                        existingLabels.any { it.equals(trimmed, ignoreCase = true) } ->
                            errorMsg = "Cette catégorie existe déjà."
                        else -> onCreate(trimmed, type)
                    }
                },
                modifier = Modifier.testTag("save_new_cat_button")
            ) { Text("Ajouter") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
fun ManageCategoriesDialog(
    customCategories: List<CustomLedgerCategory>,
    onAddCategory: (label: String, type: LedgerType) -> String,
    onDeleteCategory: (CustomLedgerCategory) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(LedgerType.DEPENSE) }
    var newLabel by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val builtIns = remember(selectedType) { LedgerCategory.forType(selectedType) }
    val customsForType = remember(customCategories, selectedType) {
        customCategories.filter { it.type == selectedType }
    }
    val existingLabels = remember(builtIns, customsForType) {
        buildSet {
            builtIns.forEach { add(it.labelFr) }
            customsForType.forEach { add(it.label) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Gérer les catégories", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedgerType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t; errorMsg = null },
                            label = { Text(t.labelFr, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("manage_cat_type_${t.name.lowercase()}")
                        )
                    }
                }

                // Ajout rapide
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it; errorMsg = null },
                        label = { Text("Nouvelle catégorie") },
                        placeholder = { Text("Ex. Jardinage…") },
                        singleLine = true,
                        isError = errorMsg != null,
                        supportingText = errorMsg?.let { msg -> { Text(msg) } },
                        modifier = Modifier.weight(1f).testTag("manage_cat_input")
                    )
                    Button(
                        onClick = {
                            val trimmed = newLabel.trim()
                            when {
                                trimmed.length < 2 -> errorMsg = "Min. 2 caractères."
                                existingLabels.any { it.equals(trimmed, ignoreCase = true) } ->
                                    errorMsg = "Déjà existante."
                                else -> {
                                    onAddCategory(trimmed, selectedType)
                                    newLabel = ""
                                    errorMsg = null
                                }
                            }
                        },
                        modifier = Modifier.padding(top = 8.dp).testTag("manage_cat_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Ajouter la catégorie", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ajouter")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = "Catégories ajoutées (${customsForType.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (customsForType.isEmpty()) {
                    Text(
                        text = "Aucune catégorie personnalisée pour « ${selectedType.labelFr} ».",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    customsForType.forEach { cat ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Label,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onDeleteCategory(cat) },
                                    modifier = Modifier.testTag("delete_cat_${cat.key}")
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Supprimer ${cat.label}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = "Catégories intégrées",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                builtIns.forEach { cat ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            categoryIcon(cat),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = cat.labelFr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        }
    )
}
