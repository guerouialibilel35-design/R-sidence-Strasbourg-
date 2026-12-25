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
    PARKING("Location parking", LedgerType.RECETTE),
    SUBVENTION("Subvention / Fonds", LedgerType.RECETTE),
    AUTRE_RECETTE("Autre recette", LedgerType.RECETTE),

    ELECTRICITE("Électricité", LedgerType.DEPENSE),
    EAU("Eau", LedgerType.DEPENSE),
    ASCENSEUR("Ascenseur", LedgerType.DEPENSE),
    NETTOYAGE("Nettoyage", LedgerType.DEPENSE),
    GARDIENNAGE("Gardiennage", LedgerType.DEPENSE),
    TRAVAUX("Travaux & Entretien", LedgerType.DEPENSE),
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
