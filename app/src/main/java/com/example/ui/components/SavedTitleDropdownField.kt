package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Champ « Intitulé » combinant saisie libre et liste déroulante des intitulés déjà utilisés.
 * Permet de choisir rapidement un intitulé enregistré ou d'en saisir un nouveau qui sera sauvegardé.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedTitleDropdownField(
    value: String,
    onValueChange: (String) -> Unit,
    suggestions: List<String>,
    label: String = "Intitulé *",
    placeholder: String? = null,
    isError: Boolean = false,
    removableSuggestions: Set<String> = emptySet(),
    onRemoveSuggestion: ((String) -> Unit)? = null,
    testTag: String = "title_dropdown_input",
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val filteredSuggestions = remember(value, suggestions) {
        val query = value.trim()
        if (query.isEmpty() || suggestions.any { it.equals(query, ignoreCase = true) }) {
            suggestions
        } else {
            val matching = suggestions.filter { it.contains(query, ignoreCase = true) }
            matching.ifEmpty { suggestions }
        }
    }

    val isNewValue = remember(value, suggestions) {
        val trimmed = value.trim()
        trimmed.isNotEmpty() && suggestions.none { it.equals(trimmed, ignoreCase = true) }
    }

    ExposedDropdownMenuBox(
        expanded = expanded && filteredSuggestions.isNotEmpty(),
        onExpandedChange = { shouldExpand ->
            expanded = shouldExpand && filteredSuggestions.isNotEmpty()
        },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { next ->
                onValueChange(next)
                if (suggestions.isNotEmpty()) expanded = true
            },
            label = { Text(label) },
            placeholder = placeholder?.let { p -> { Text(p) } },
            singleLine = true,
            isError = isError,
            supportingText = if (isNewValue) {
                { Text("Sera enregistré dans la liste", style = MaterialTheme.typography.labelSmall) }
            } else null,
            trailingIcon = {
                if (suggestions.isNotEmpty()) {
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.testTag("${testTag}_toggle")
                    ) {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                    }
                }
            },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                .testTag(testTag)
        )

        ExposedDropdownMenu(
            expanded = expanded && filteredSuggestions.isNotEmpty(),
            onDismissRequest = { expanded = false }
        ) {
            filteredSuggestions.forEach { suggestion ->
                val canRemove = onRemoveSuggestion != null &&
                    removableSuggestions.any { it.equals(suggestion, ignoreCase = true) }
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (canRemove) {
                                IconButton(
                                    onClick = { onRemoveSuggestion?.invoke(suggestion) },
                                    modifier = Modifier.testTag("${testTag}_remove_${suggestion.hashCode()}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Retirer $suggestion",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    },
                    onClick = {
                        onValueChange(suggestion)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )
            }
        }
    }
}
