package com.example.data.local

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CustomLedgerCategory
import com.example.data.model.LedgerType
import com.example.data.model.SyncTransport
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "syndicpro_prefs")

data class AppSettings(
    val residenceName: String = "Residence Strasbourg",
    val residenceAddress: String = "14 Avenue des Oliviers",
    val defaultMonthlyFee: Double = 90.0,
    val currencySymbol: String = "€",
    val userRole: UserRole = UserRole.SYNDIC,
    val deviceLabel: String = Build.MODEL ?: "Smartphone Android",
    val preferredTransport: SyncTransport = SyncTransport.BLUETOOTH,
    val autoSyncEnabled: Boolean = true,
    val autoCloudBackupEnabled: Boolean = true,
    val remindersEnabled: Boolean = true,
    val reminderDayOfMonth: Int = 5,
    val lastSyncTimestamp: Long = 0L,
    val lastCloudBackupTimestamp: Long = 0L,
    val lastCloudSyncSummary: String = "",
    val hasSeededOnce: Boolean = false,
    val adminPinHash: String = "",
    val adminPinSalt: String = "",
    val adminPinUpdatedAt: Long = 0L,
    val customCategories: List<CustomLedgerCategory> = emptyList(),
    val savedLedgerTitles: List<String> = emptyList(),
    val savedExtraTitles: List<String> = emptyList()
) {
    val isRoleLockEnabled: Boolean
        get() = adminPinHash.isNotBlank() && adminPinSalt.isNotBlank()
}

object SavedTitleHelper {
    const val MAX_SAVED_TITLES = 60

    /** Fusionne les intitulés enregistrés (en priorité, les plus récents d'abord) et ceux issus de l'historique existant. */
    fun merge(
        persisted: List<String>,
        fromRecords: List<String>,
        maxCount: Int = MAX_SAVED_TITLES
    ): List<String> {
        val seen = HashSet<String>()
        val result = ArrayList<String>()
        for (raw in persisted) {
            val clean = raw.trim()
            if (clean.isEmpty()) continue
            val key = clean.lowercase()
            if (seen.add(key)) {
                result.add(clean)
                if (result.size >= maxCount) return result
            }
        }
        for (raw in fromRecords) {
            val clean = raw.trim()
            if (clean.isEmpty()) continue
            val key = clean.lowercase()
            if (seen.add(key)) {
                result.add(clean)
                if (result.size >= maxCount) return result
            }
        }
        return result
    }

    /** Place le nouvel intitulé en tête de liste sans doublon (insensible à la casse). */
    fun prepend(
        current: List<String>,
        newTitle: String,
        maxCount: Int = MAX_SAVED_TITLES
    ): List<String> {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return current
        val rest = current.filterNot { it.equals(clean, ignoreCase = true) }
        return (listOf(clean) + rest).take(maxCount)
    }
}

object AppSettingsJson {
    const val MAX_FIRESTORE_JSON_LENGTH = 16_000

    fun encodeCustomCategories(categories: List<CustomLedgerCategory>): String {
        val arr = JSONArray()
        categories.forEach { cat ->
            arr.put(
                JSONObject().apply {
                    put("key", cat.key)
                    put("label", cat.label)
                    put("type", cat.type.name)
                }
            )
        }
        return arr.toString()
    }

    /** Encode en JSON valide garanti <= maxLength caractères (tronque par la fin si nécessaire). */
    fun encodeCustomCategoriesBounded(
        categories: List<CustomLedgerCategory>,
        maxLength: Int = MAX_FIRESTORE_JSON_LENGTH
    ): String {
        if (categories.isEmpty()) return "[]"
        val arr = JSONArray()
        for (cat in categories) {
            val obj = JSONObject().apply {
                put("key", cat.key.take(60))
                put("label", cat.label.take(120))
                put("type", cat.type.name)
            }
            arr.put(obj)
            if (arr.toString().length > maxLength) {
                arr.remove(arr.length() - 1)
                break
            }
        }
        return arr.toString()
    }

    fun decodeCustomCategories(raw: String?): List<CustomLedgerCategory> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val key = obj.optString("key").trim()
                    val label = obj.optString("label").trim()
                    val typeName = obj.optString("type").trim()
                    if (key.isNotEmpty() && label.isNotEmpty()) {
                        add(
                            CustomLedgerCategory(
                                key = key,
                                label = label,
                                type = LedgerType.fromName(typeName)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun mergeCustomCategories(
        primary: List<CustomLedgerCategory>,
        secondary: List<CustomLedgerCategory>
    ): List<CustomLedgerCategory> {
        val seenKeys = HashSet<String>()
        val seenLabels = HashSet<String>()
        val result = ArrayList<CustomLedgerCategory>()
        for (cat in primary + secondary) {
            val cleanKey = cat.key.trim()
            val cleanLabel = cat.label.trim()
            if (cleanKey.isEmpty() || cleanLabel.isEmpty()) continue
            val labelSig = "${cat.type.name}|${cleanLabel.lowercase()}"
            if (seenKeys.add(cleanKey) && seenLabels.add(labelSig)) {
                result.add(cat.copy(key = cleanKey, label = cleanLabel))
            }
        }
        return result
    }

    fun encodeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    /** Encode une liste de libellés en JSON valide garanti <= maxLength caractères. */
    fun encodeStringListBounded(
        items: List<String>,
        maxLength: Int = MAX_FIRESTORE_JSON_LENGTH
    ): String {
        if (items.isEmpty()) return "[]"
        val arr = JSONArray()
        for (raw in items) {
            val clean = raw.trim().take(200)
            if (clean.isEmpty()) continue
            arr.put(clean)
            if (arr.toString().length > maxLength) {
                arr.remove(arr.length() - 1)
                break
            }
        }
        return arr.toString()
    }

    fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }.getOrDefault(emptyList())
    }
}

class AppPreferences(private val context: Context) {

    private object Keys {
        val RESIDENCE_NAME = stringPreferencesKey("residence_name")
        val RESIDENCE_ADDRESS = stringPreferencesKey("residence_address")
        val DEFAULT_MONTHLY_FEE = doublePreferencesKey("default_monthly_fee")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val USER_ROLE = stringPreferencesKey("user_role")
        val DEVICE_LABEL = stringPreferencesKey("device_label")
        val PREFERRED_TRANSPORT = stringPreferencesKey("preferred_transport")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val AUTO_CLOUD_BACKUP_ENABLED = booleanPreferencesKey("auto_cloud_backup_enabled")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_DAY = intPreferencesKey("reminder_day")
        val LAST_SYNC_TS = longPreferencesKey("last_sync_ts")
        val LAST_CLOUD_BACKUP_TS = longPreferencesKey("last_cloud_backup_ts")
        val LAST_CLOUD_SYNC_SUMMARY = stringPreferencesKey("last_cloud_sync_summary")
        val HAS_SEEDED_ONCE = booleanPreferencesKey("has_seeded_once")
        val ADMIN_PIN_HASH = stringPreferencesKey("admin_pin_hash")
        val ADMIN_PIN_SALT = stringPreferencesKey("admin_pin_salt")
        val ADMIN_PIN_UPDATED_AT = longPreferencesKey("admin_pin_updated_at")
        val CUSTOM_CATEGORIES_JSON = stringPreferencesKey("custom_categories_json")
        val SAVED_LEDGER_TITLES_JSON = stringPreferencesKey("saved_ledger_titles_json")
        val SAVED_EXTRA_TITLES_JSON = stringPreferencesKey("saved_extra_titles_json")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            residenceName = prefs[Keys.RESIDENCE_NAME] ?: "Residence Strasbourg",
            residenceAddress = prefs[Keys.RESIDENCE_ADDRESS] ?: "14 Avenue des Oliviers",
            defaultMonthlyFee = prefs[Keys.DEFAULT_MONTHLY_FEE] ?: 90.0,
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "€",
            userRole = UserRole.fromName(prefs[Keys.USER_ROLE] ?: UserRole.SYNDIC.name),
            deviceLabel = prefs[Keys.DEVICE_LABEL] ?: (Build.MODEL ?: "Smartphone Android"),
            preferredTransport = SyncTransport.fromName(prefs[Keys.PREFERRED_TRANSPORT] ?: SyncTransport.BLUETOOTH.name),
            autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: true,
            autoCloudBackupEnabled = prefs[Keys.AUTO_CLOUD_BACKUP_ENABLED] ?: true,
            remindersEnabled = prefs[Keys.REMINDERS_ENABLED] ?: true,
            reminderDayOfMonth = prefs[Keys.REMINDER_DAY] ?: 5,
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_TS] ?: 0L,
            lastCloudBackupTimestamp = prefs[Keys.LAST_CLOUD_BACKUP_TS] ?: 0L,
            lastCloudSyncSummary = prefs[Keys.LAST_CLOUD_SYNC_SUMMARY] ?: "",
            hasSeededOnce = prefs[Keys.HAS_SEEDED_ONCE] ?: false,
            adminPinHash = prefs[Keys.ADMIN_PIN_HASH] ?: "",
            adminPinSalt = prefs[Keys.ADMIN_PIN_SALT] ?: "",
            adminPinUpdatedAt = prefs[Keys.ADMIN_PIN_UPDATED_AT] ?: 0L,
            customCategories = AppSettingsJson.decodeCustomCategories(prefs[Keys.CUSTOM_CATEGORIES_JSON]),
            savedLedgerTitles = AppSettingsJson.decodeStringList(prefs[Keys.SAVED_LEDGER_TITLES_JSON]),
            savedExtraTitles = AppSettingsJson.decodeStringList(prefs[Keys.SAVED_EXTRA_TITLES_JSON])
        )
    }

    suspend fun updateResidenceInfo(name: String, address: String, defaultFee: Double, currency: String) {
        context.dataStore.edit {
            it[Keys.RESIDENCE_NAME] = name.trim().ifEmpty { "Residence Strasbourg" }
            it[Keys.RESIDENCE_ADDRESS] = address.trim()
            it[Keys.DEFAULT_MONTHLY_FEE] = defaultFee.coerceAtLeast(1.0)
            it[Keys.CURRENCY_SYMBOL] = currency.trim().ifEmpty { "€" }
        }
    }

    suspend fun setUserRole(role: UserRole) {
        context.dataStore.edit { it[Keys.USER_ROLE] = role.name }
    }

    suspend fun setDeviceLabel(label: String) {
        context.dataStore.edit { it[Keys.DEVICE_LABEL] = label.trim().ifEmpty { Build.MODEL ?: "Android" } }
    }

    suspend fun setPreferredTransport(transport: SyncTransport) {
        context.dataStore.edit { it[Keys.PREFERRED_TRANSPORT] = transport.name }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SYNC_ENABLED] = enabled }
    }

    suspend fun setAutoCloudBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CLOUD_BACKUP_ENABLED] = enabled }
    }

    suspend fun setRemindersConfig(enabled: Boolean, dayOfMonth: Int) {
        context.dataStore.edit {
            it[Keys.REMINDERS_ENABLED] = enabled
            it[Keys.REMINDER_DAY] = dayOfMonth.coerceIn(1, 28)
        }
    }

    suspend fun setLastSyncTimestamp(ts: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_TS] = ts }
    }

    suspend fun setLastCloudBackupTimestamp(ts: Long) {
        context.dataStore.edit { it[Keys.LAST_CLOUD_BACKUP_TS] = ts }
    }

    suspend fun setLastCloudBackupStatus(ts: Long, summary: String) {
        context.dataStore.edit {
            it[Keys.LAST_CLOUD_BACKUP_TS] = ts
            it[Keys.LAST_CLOUD_SYNC_SUMMARY] = summary
        }
    }

    suspend fun markSeededOnce() {
        context.dataStore.edit { it[Keys.HAS_SEEDED_ONCE] = true }
    }

    suspend fun setAdminPin(hash: String, salt: String, updatedAt: Long = System.currentTimeMillis()) {
        context.dataStore.edit {
            it[Keys.ADMIN_PIN_HASH] = hash
            it[Keys.ADMIN_PIN_SALT] = salt
            it[Keys.ADMIN_PIN_UPDATED_AT] = updatedAt
        }
    }

    suspend fun clearAdminPin(updatedAt: Long = System.currentTimeMillis()) {
        context.dataStore.edit {
            it[Keys.ADMIN_PIN_HASH] = ""
            it[Keys.ADMIN_PIN_SALT] = ""
            it[Keys.ADMIN_PIN_UPDATED_AT] = updatedAt
        }
    }

    suspend fun setCustomCategories(categories: List<CustomLedgerCategory>) {
        context.dataStore.edit {
            it[Keys.CUSTOM_CATEGORIES_JSON] = AppSettingsJson.encodeCustomCategories(categories)
        }
    }

    suspend fun setSavedLedgerTitles(titles: List<String>) {
        context.dataStore.edit {
            it[Keys.SAVED_LEDGER_TITLES_JSON] = AppSettingsJson.encodeStringList(titles.take(SavedTitleHelper.MAX_SAVED_TITLES))
        }
    }

    suspend fun setSavedExtraTitles(titles: List<String>) {
        context.dataStore.edit {
            it[Keys.SAVED_EXTRA_TITLES_JSON] = AppSettingsJson.encodeStringList(titles.take(SavedTitleHelper.MAX_SAVED_TITLES))
        }
    }

    suspend fun addSavedLedgerTitle(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = AppSettingsJson.decodeStringList(prefs[Keys.SAVED_LEDGER_TITLES_JSON])
            prefs[Keys.SAVED_LEDGER_TITLES_JSON] = AppSettingsJson.encodeStringList(SavedTitleHelper.prepend(current, clean))
        }
    }

    suspend fun removeSavedLedgerTitle(title: String) {
        context.dataStore.edit { prefs ->
            val current = AppSettingsJson.decodeStringList(prefs[Keys.SAVED_LEDGER_TITLES_JSON])
            val updated = current.filterNot { it.equals(title.trim(), ignoreCase = true) }
            prefs[Keys.SAVED_LEDGER_TITLES_JSON] = AppSettingsJson.encodeStringList(updated)
        }
    }

    suspend fun addSavedExtraTitle(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = AppSettingsJson.decodeStringList(prefs[Keys.SAVED_EXTRA_TITLES_JSON])
            prefs[Keys.SAVED_EXTRA_TITLES_JSON] = AppSettingsJson.encodeStringList(SavedTitleHelper.prepend(current, clean))
        }
    }

    suspend fun removeSavedExtraTitle(title: String) {
        context.dataStore.edit { prefs ->
            val current = AppSettingsJson.decodeStringList(prefs[Keys.SAVED_EXTRA_TITLES_JSON])
            val updated = current.filterNot { it.equals(title.trim(), ignoreCase = true) }
            prefs[Keys.SAVED_EXTRA_TITLES_JSON] = AppSettingsJson.encodeStringList(updated)
        }
    }
}
