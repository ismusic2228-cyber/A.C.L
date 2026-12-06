package com.flowshortcuts.app.data

import android.content.Context
import com.flowshortcuts.app.BuildConfig
import com.flowshortcuts.app.domain.catalog.GalleryTemplates
import com.flowshortcuts.app.domain.model.AutomationRule
import com.flowshortcuts.app.domain.model.ExecutionLog
import com.flowshortcuts.app.domain.model.Shortcut
import com.flowshortcuts.app.domain.model.ShortcutBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale
import java.util.UUID

enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    RUSSIAN("ru"),
    ENGLISH("en")
}

class ShortcutRepository(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val ioMutex = Mutex()
    private val dataDir = File(context.filesDir, "flow_data").apply { mkdirs() }
    private val shortcutsFile = File(dataDir, "shortcuts.json")
    private val automationsFile = File(dataDir, "automations.json")
    private val logsFile = File(dataDir, "execution_logs.json")
    private val tunnelsFile = File(dataDir, "tunnels.json")
    private val prefs = context.getSharedPreferences("flow_shortcuts_prefs", Context.MODE_PRIVATE)

    private val _shortcuts = MutableStateFlow<List<Shortcut>>(emptyList())
    val shortcuts: StateFlow<List<Shortcut>> = _shortcuts.asStateFlow()

    private val _automations = MutableStateFlow<List<AutomationRule>>(emptyList())
    val automations: StateFlow<List<AutomationRule>> = _automations.asStateFlow()

    private val _logs = MutableStateFlow<List<ExecutionLog>>(emptyList())
    val logs: StateFlow<List<ExecutionLog>> = _logs.asStateFlow()

    private val _discoveredTunnels = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val discoveredTunnels: StateFlow<Map<String, List<String>>> = _discoveredTunnels.asStateFlow()

    private val _language = MutableStateFlow(loadSavedLanguage())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _onboardingCompleted = MutableStateFlow(prefs.getBoolean("onboarding_completed", false))
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    private val _otaUrl = MutableStateFlow(BuildConfig.OTA_UPDATE_URL)
    val otaUrl: StateFlow<String> = _otaUrl.asStateFlow()

    private val _otaAutoCheck = MutableStateFlow(prefs.getBoolean("ota_auto_check", true))
    val otaAutoCheck: StateFlow<Boolean> = _otaAutoCheck.asStateFlow()

    init {
        loadSynchronously()
    }

    fun markOnboardingCompleted() {
        prefs.edit().putBoolean("onboarding_completed", true).apply()
        _onboardingCompleted.value = true
    }

    fun setOtaAutoCheck(enabled: Boolean) {
        prefs.edit().putBoolean("ota_auto_check", enabled).apply()
        _otaAutoCheck.value = enabled
    }

    private fun loadSavedLanguage(): AppLanguage {
        val code = prefs.getString("app_language", AppLanguage.SYSTEM.code)
        return AppLanguage.entries.firstOrNull { it.code == code } ?: AppLanguage.SYSTEM
    }

    fun setLanguage(lang: AppLanguage) {
        prefs.edit().putString("app_language", lang.code).apply()
        _language.value = lang
    }

    fun isRussianActive(): Boolean {
        return when (_language.value) {
            AppLanguage.RUSSIAN -> true
            AppLanguage.ENGLISH -> false
            AppLanguage.SYSTEM -> Locale.getDefault().language.equals("ru", ignoreCase = true)
        }
    }

    private fun loadSynchronously() {
        if (shortcutsFile.exists()) {
            _shortcuts.value = runCatching {
                json.decodeFromString<List<Shortcut>>(shortcutsFile.readText())
            }.getOrDefault(emptyList())
        } else {
            val isRu = isRussianActive()
            val starterShortcuts = listOf(
                GalleryTemplates.templates[1].builder(isRu),
                GalleryTemplates.templates[5].builder(isRu)
            )
            _shortcuts.value = starterShortcuts
            runCatching {
                shortcutsFile.writeText(json.encodeToString(starterShortcuts))
            }
        }

        if (automationsFile.exists()) {
            _automations.value = runCatching {
                json.decodeFromString<List<AutomationRule>>(automationsFile.readText())
            }.getOrDefault(emptyList())
        }

        if (logsFile.exists()) {
            _logs.value = runCatching {
                json.decodeFromString<List<ExecutionLog>>(logsFile.readText())
            }.getOrDefault(emptyList())
        }

        if (tunnelsFile.exists()) {
            val loaded = runCatching {
                json.decodeFromString<Map<String, List<String>>>(tunnelsFile.readText())
            }.getOrDefault(emptyMap())
            val sanitized = loaded.mapValues { (_, list) ->
                list.map { it.trim() }.filter { isValidVpnTunnelName(it) }.distinct()
            }.filterValues { it.isNotEmpty() }
            _discoveredTunnels.value = sanitized
            if (sanitized != loaded) {
                runCatching { tunnelsFile.writeText(json.encodeToString(sanitized)) }
            }
        }
    }

    fun addDiscoveredTunnels(packageName: String, names: List<String>, replace: Boolean = false) {
        val cleaned = names.map { it.trim() }.filter { isValidVpnTunnelName(it) }.distinct()
        if (cleaned.isEmpty() && !replace) return
        val currentMap = _discoveredTunnels.value.toMutableMap()
        val existing = if (replace) emptyList() else currentMap[packageName].orEmpty().filter { isValidVpnTunnelName(it) }
        val merged = (existing + cleaned).distinct()
        if (merged == currentMap[packageName]) return
        currentMap[packageName] = merged
        _discoveredTunnels.value = currentMap
        runCatching {
            tunnelsFile.writeText(json.encodeToString(currentMap))
        }
    }

    fun getShortcutById(id: String): Shortcut? = _shortcuts.value.firstOrNull { it.id == id }

    fun getQuickTileShortcut(): Shortcut? =
        _shortcuts.value.firstOrNull { it.isQuickTileTarget } ?: _shortcuts.value.firstOrNull()

    suspend fun upsertShortcut(shortcut: Shortcut) = ioMutex.withLock {
        val updated = shortcut.copy(updatedAt = System.currentTimeMillis())
        val current = _shortcuts.value.toMutableList()
        val idx = current.indexOfFirst { it.id == updated.id }
        val normalized = if (updated.isQuickTileTarget) {
            current.map { it.copy(isQuickTileTarget = false) }.toMutableList()
        } else {
            current
        }
        if (idx >= 0) {
            normalized[idx] = updated
        } else {
            normalized.add(0, updated)
        }
        _shortcuts.value = normalized
        persistShortcuts(normalized)
    }

    suspend fun duplicateShortcut(shortcut: Shortcut): Shortcut {
        val copy = shortcut.copy(
            id = UUID.randomUUID().toString(),
            name = "${shortcut.name} (${if (isRussianActive()) "копия" else "copy"})",
            isQuickTileTarget = false,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            runCount = 0
        )
        upsertShortcut(copy)
        return copy
    }

    suspend fun deleteShortcut(shortcutId: String) = ioMutex.withLock {
        val updated = _shortcuts.value.filterNot { it.id == shortcutId }
        _shortcuts.value = updated
        persistShortcuts(updated)

        val updatedAuto = _automations.value.filterNot { it.shortcutId == shortcutId }
        _automations.value = updatedAuto
        persistAutomations(updatedAuto)
    }

    suspend fun incrementRunCount(shortcutId: String) = ioMutex.withLock {
        val updated = _shortcuts.value.map {
            if (it.id == shortcutId) it.copy(runCount = it.runCount + 1) else it
        }
        _shortcuts.value = updated
        persistShortcuts(updated)
    }

    suspend fun upsertAutomation(rule: AutomationRule) = ioMutex.withLock {
        val current = _automations.value.toMutableList()
        val idx = current.indexOfFirst { it.id == rule.id }
        if (idx >= 0) current[idx] = rule else current.add(0, rule)
        _automations.value = current
        persistAutomations(current)
    }

    suspend fun deleteAutomation(ruleId: String) = ioMutex.withLock {
        val updated = _automations.value.filterNot { it.id == ruleId }
        _automations.value = updated
        persistAutomations(updated)
    }

    suspend fun markAutomationTriggered(ruleId: String) = ioMutex.withLock {
        val now = System.currentTimeMillis()
        val updated = _automations.value.map {
            if (it.id == ruleId) it.copy(lastTriggeredAt = now) else it
        }
        _automations.value = updated
        persistAutomations(updated)
    }

    suspend fun appendLog(log: ExecutionLog) = ioMutex.withLock {
        val updated = (listOf(log) + _logs.value).take(200)
        _logs.value = updated
        persistLogs(updated)
    }

    suspend fun clearLogs() = ioMutex.withLock {
        _logs.value = emptyList()
        persistLogs(emptyList())
    }

    fun exportBundleJson(): String {
        val bundle = ShortcutBundle(
            version = 1,
            shortcuts = _shortcuts.value,
            automations = _automations.value
        )
        return json.encodeToString(bundle)
    }

    suspend fun importBundleJson(rawJson: String): Result<Int> = runCatching {
        val trimmed = rawJson.trim()
        val importedShortcuts: List<Shortcut>
        val importedAutomations: List<AutomationRule>

        if (trimmed.startsWith("[")) {
            importedShortcuts = json.decodeFromString(trimmed)
            importedAutomations = emptyList()
        } else if (trimmed.contains("\"shortcuts\"")) {
            val bundle = json.decodeFromString<ShortcutBundle>(trimmed)
            importedShortcuts = bundle.shortcuts
            importedAutomations = bundle.automations
        } else {
            importedShortcuts = listOf(json.decodeFromString<Shortcut>(trimmed))
            importedAutomations = emptyList()
        }

        ioMutex.withLock {
            val existingIds = _shortcuts.value.map { it.id }.toSet()
            val mergedShortcuts = _shortcuts.value + importedShortcuts.map {
                if (it.id in existingIds) it.copy(id = UUID.randomUUID().toString()) else it
            }
            _shortcuts.value = mergedShortcuts
            persistShortcuts(mergedShortcuts)

            if (importedAutomations.isNotEmpty()) {
                val mergedAuto = _automations.value + importedAutomations
                _automations.value = mergedAuto
                persistAutomations(mergedAuto)
            }
        }
        importedShortcuts.size
    }

    private suspend fun persistShortcuts(list: List<Shortcut>) = withContext(Dispatchers.IO) {
        shortcutsFile.writeText(json.encodeToString(list))
    }

    private suspend fun persistAutomations(list: List<AutomationRule>) = withContext(Dispatchers.IO) {
        automationsFile.writeText(json.encodeToString(list))
    }

    private suspend fun persistLogs(list: List<ExecutionLog>) = withContext(Dispatchers.IO) {
        logsFile.writeText(json.encodeToString(list))
    }

    companion object {
        private val NON_TUNNEL_EXACT_LABELS = setOf(
            "amneziawg", "wireguard", "settings", "настройки", "tunnels", "туннели",
            "add", "добавить", "import", "импорт", "log", "журнал", "logs",
            "interface", "интерфейс", "advanced", "дополнительно", "about", "о приложении",
            "dark theme", "тёмная тема", "темная тема", "appearance", "внешний вид",
            "allow remote control apps", "разрешить удалённое управление",
            "разрешить удаленное управление", "разрешить управление через внешние приложения",
            "export tunnels to zip file", "экспорт туннелей в zip-файл",
            "добавить элемент в панель быстрых настроек", "add quick settings tile",
            "просмотр журналов приложения", "view application logs"
        )

        val SETTINGS_SCREEN_MARKERS = listOf(
            "allow remote control",
            "разрешить управление через внешние",
            "разрешить удал",
            "экспорт туннелей",
            "export tunnels",
            "amneziawg для android",
            "wireguard for android",
            "просмотр журналов приложения",
            "view application logs",
            "добавить элемент в панель быстрых настроек",
            "quick settings tile"
        )

        fun isValidVpnTunnelName(raw: String): Boolean {
            val s = raw.trim()
            if (s.isEmpty() || s.length > 64) return false
            val low = s.lowercase()
            if (low in NON_TUNNEL_EXACT_LABELS) return false
            if (SETTINGS_SCREEN_MARKERS.any { low.contains(it) }) return false
            if (low.startsWith("tx:") || low.startsWith("rx:") || low.contains("handshake")) return false
            if (low.matches(Regex("""^\d+\.\d+\.\d+\.\d+.*"""))) return false
            if (low.matches(Regex("""^[\d.,]+\s*(b|kb|mb|gb|kib|mib|gib|кб|мб|гб)$"""))) return false
            return true
        }
    }
}
