package com.example.data.model

enum class ResidentType(val labelFr: String) {
    PROPRIETAIRE("Propriétaire"),
    LOCATAIRE("Locataire");

    companion object {
        fun fromName(name: String): ResidentType =
            entries.firstOrNull { it.name == name } ?: PROPRIETAIRE
    }
}

enum class PaymentMethod(val labelFr: String) {
    ESPECES("Espèces"),
    VIREMENT("Virement"),
    CHEQUE("Chèque"),
    CARTE("Carte bancaire");

    companion object {
        fun fromName(name: String): PaymentMethod =
            entries.firstOrNull { it.name == name } ?: ESPECES
    }
}

enum class LedgerType(val labelFr: String) {
    RECETTE("Recette"),
    DEPENSE("Dépense");

    companion object {
        fun fromName(name: String): LedgerType =
            entries.firstOrNull { it.name == name } ?: DEPENSE
    }
}

enum class LedgerCategory(val labelFr: String, val type: LedgerType) {
    COTISATION("Cotisations", LedgerType.RECETTE),
    COTISATION_EXTRA("Cotisation exceptionnelle", LedgerType.RECETTE),
    PARKING("Location parking", LedgerType.RECETTE),
    SUBVENTION("Subvention / Fonds", LedgerType.RECETTE),
    AUTRE_RECETTE("Autre recette", LedgerType.RECETTE),

    ELECTRICITE("Électricité", LedgerType.DEPENSE),
    EAU("Eau & Citernes", LedgerType.DEPENSE),
    ASCENSEUR("Ascenseur", LedgerType.DEPENSE),
    NETTOYAGE("Nettoyage", LedgerType.DEPENSE),
    GARDIENNAGE("Gardiennage", LedgerType.DEPENSE),
    TRAVAUX("Travaux & Réparations", LedgerType.DEPENSE),
    ASSURANCE("Assurance", LedgerType.DEPENSE),
    ADMINISTRATION("Frais de gestion", LedgerType.DEPENSE),
    AUTRE_DEPENSE("Autre dépense", LedgerType.DEPENSE);

    companion object {
        fun fromName(name: String): LedgerCategory =
            entries.firstOrNull { it.name == name } ?: AUTRE_DEPENSE

        fun forType(type: LedgerType): List<LedgerCategory> =
            entries.filter { it.type == type }
    }
}

data class CustomLedgerCategory(
    val key: String,
    val label: String,
    val type: LedgerType
)

data class LedgerCategoryOption(
    val key: String,
    val label: String,
    val type: LedgerType,
    val isCustom: Boolean,
    val builtIn: LedgerCategory? = null
)

object LedgerCategoryResolver {
    const val CUSTOM_PREFIX = "CUSTOM_"

    fun isCustom(key: String): Boolean = key.startsWith(CUSTOM_PREFIX)

    fun createKey(label: String, existingKeys: Set<String> = emptySet()): String {
        val normalized = java.text.Normalizer.normalize(label.trim(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .uppercase(java.util.Locale.US)
            .replace(Regex("[^A-Z0-9]+"), "_")
            .trim('_')
            .take(20)
            .ifBlank { "CAT" }
        var candidate = "${CUSTOM_PREFIX}$normalized"
        var suffix = 2
        while (candidate in existingKeys || LedgerCategory.entries.any { it.name == candidate }) {
            candidate = "${CUSTOM_PREFIX}${normalized}_$suffix"
            suffix++
        }
        return candidate
    }

    fun optionsFor(
        type: LedgerType,
        customCategories: List<CustomLedgerCategory>
    ): List<LedgerCategoryOption> {
        val builtIns = LedgerCategory.forType(type).map { cat ->
            LedgerCategoryOption(
                key = cat.name,
                label = cat.labelFr,
                type = type,
                isCustom = false,
                builtIn = cat
            )
        }
        val customs = customCategories
            .filter { it.type == type }
            .map { cc ->
                LedgerCategoryOption(
                    key = cc.key,
                    label = cc.label,
                    type = type,
                    isCustom = true,
                    builtIn = null
                )
            }
        return builtIns + customs
    }

    fun labelFor(
        categoryKey: String,
        customCategories: List<CustomLedgerCategory>
    ): String {
        LedgerCategory.entries.firstOrNull { it.name == categoryKey }?.let { return it.labelFr }
        customCategories.firstOrNull { it.key == categoryKey }?.let { return it.label }
        if (isCustom(categoryKey)) {
            return categoryKey
                .removePrefix(CUSTOM_PREFIX)
                .replace('_', ' ')
                .trim()
                .lowercase(java.util.Locale.FRENCH)
                .replaceFirstChar { it.titlecase(java.util.Locale.FRENCH) }
                .ifBlank { "Autre catégorie" }
        }
        return LedgerCategory.AUTRE_DEPENSE.labelFr
    }

    fun builtInOrFallback(categoryKey: String, type: LedgerType = LedgerType.DEPENSE): LedgerCategory {
        LedgerCategory.entries.firstOrNull { it.name == categoryKey }?.let { return it }
        return if (type == LedgerType.RECETTE) LedgerCategory.AUTRE_RECETTE else LedgerCategory.AUTRE_DEPENSE
    }
}

enum class UserRole(val labelFr: String, val shortLabel: String) {
    SYNDIC("Syndic", "Syndic"),
    GARDIEN("Gardien", "Gardien");

    companion object {
        fun fromName(name: String): UserRole =
            entries.firstOrNull { it.name == name } ?: SYNDIC
    }
}

enum class SyncTransport(val labelFr: String) {
    BLUETOOTH("Bluetooth"),
    WIFI_DIRECT("Wi-Fi Direct");

    companion object {
        fun fromName(name: String): SyncTransport =
            entries.firstOrNull { it.name == name } ?: BLUETOOTH
    }
}

enum class MonthStatus(val labelFr: String) {
    PAYE("Payé"),
    PARTIEL("Partiel"),
    IMPAYE("Impayé")
}

enum class ResidentFilter(val labelFr: String) {
    TOUS("Tous"),
    IMPAYES("Impayés"),
    PARTIELS("Partiels"),
    A_JOUR("À jour")
}

enum class AccountingFilter(val labelFr: String) {
    TOUT("Tout"),
    RECETTES("Recettes"),
    DEPENSES("Dépenses")
}

enum class AccountingCategoryGroup(val labelFr: String, val shortLabelFr: String) {
    MENSUALITES("Recettes mensualités", "Mensualités"),
    EXTRAS("Recettes extras", "Extras"),
    AUTRES_RECETTES("Autres recettes", "Autres"),
    DEPENSES("Dépenses", "Dépenses");

    companion object {
        fun of(entry: LedgerEntryEntity): AccountingCategoryGroup {
            return if (entry.type == LedgerType.DEPENSE.name) {
                DEPENSES
            } else {
                when (entry.category) {
                    LedgerCategory.COTISATION.name -> MENSUALITES
                    LedgerCategory.COTISATION_EXTRA.name -> EXTRAS
                    else -> AUTRES_RECETTES
                }
            }
        }
    }
}

enum class CurrencyOption(
    val symbol: String,
    val code: String,
    val flag: String,
    val labelFr: String
) {
    EUR("€", "EUR", "🇪🇺", "Euro"),
    DZD("DA", "DZD", "🇩🇿", "Dinar algérien"),
    MAD("DH", "MAD", "🇲🇦", "Dirham marocain"),
    TND("DT", "TND", "🇹🇳", "Dinar tunisien"),
    CHF("CHF", "CHF", "🇨🇭", "Franc suisse"),
    CAD("CAD", "CAD", "🇨🇦", "Dollar canadien"),
    USD("$", "USD", "🇺🇸", "Dollar américain"),
    GBP("£", "GBP", "🇬🇧", "Livre sterling"),
    XOF("CFA", "XOF", "🇸🇳", "Franc CFA (Ouest)"),
    XAF("FCFA", "XAF", "🇨🇲", "Franc CFA (Centre)"),
    TRY("₺", "TRY", "🇹🇷", "Livre turque"),
    AED("AED", "AED", "🇦🇪", "Dirham émirati");

    val displayBadge: String get() = "$flag $code"
    val fullLabel: String get() = "$flag $labelFr ($symbol)"

    companion object {
        fun fromSymbol(symbol: String): CurrencyOption =
            entries.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) || it.code.equals(symbol, ignoreCase = true) } ?: EUR
    }
}

enum class ExtraCategory(val labelFr: String, val emoji: String, val ledgerCategory: LedgerCategory) {
    CITERNE_EAU("Citerne d'eau", "💧", LedgerCategory.EAU),
    REPARATION("Réparation urgente", "🔧", LedgerCategory.TRAVAUX),
    ASCENSEUR("Ascenseur", "🛗", LedgerCategory.ASCENSEUR),
    TOITURE_FACADE("Toiture / Façade", "🧱", LedgerCategory.TRAVAUX),
    ELECTRICITE_GROUPE("Électricité / Groupe", "⚡", LedgerCategory.ELECTRICITE),
    SECURITE("Sécurité / Caméras", "🛡️", LedgerCategory.TRAVAUX),
    NETTOYAGE("Grand nettoyage", "🧹", LedgerCategory.NETTOYAGE),
    AUTRE("Autre projet", "📋", LedgerCategory.AUTRE_DEPENSE);

    companion object {
        fun fromName(name: String): ExtraCategory =
            entries.firstOrNull { it.name == name } ?: AUTRE
    }
}

enum class ExtraUrgency(val labelFr: String) {
    URGENT("Urgent"),
    PLANIFIE("En cours"),
    CLOTURE("Clôturé");

    companion object {
        fun fromName(name: String): ExtraUrgency =
            entries.firstOrNull { it.name == name } ?: PLANIFIE
    }
}

data class NeighborColorOption(val hex: String, val labelFr: String)

object ResidentColorPalette {
    val options = listOf(
        NeighborColorOption("#0F5C4D", "Émeraude"),
        NeighborColorOption("#0E7490", "Cyan"),
        NeighborColorOption("#2563EB", "Océan"),
        NeighborColorOption("#7C3AED", "Prune"),
        NeighborColorOption("#C026D3", "Fuchsia"),
        NeighborColorOption("#BE123C", "Rubis"),
        NeighborColorOption("#C86D3B", "Terracotta"),
        NeighborColorOption("#B7791F", "Ambre"),
        NeighborColorOption("#4D7C0F", "Olive"),
        NeighborColorOption("#475569", "Ardoise")
    )

    fun labelFor(hex: String): String =
        options.firstOrNull { it.hex.equals(hex, ignoreCase = true) }?.labelFr ?: "Émeraude"

    fun byIndex(index: Int): String = options[index.mod(options.size)].hex
}
