package com.flowshortcuts.app.ui

import com.flowshortcuts.app.domain.model.ActionCategory

data class UiStrings(val isRu: Boolean) {
    val appTitle = "A.C.L"
    val appSubtitle = "Android Command Lab"
    val tabShortcuts = if (isRu) "Команды" else "Shortcuts"
    val tabAutomation = if (isRu) "Автоматизация" else "Automation"
    val tabGallery = if (isRu) "Галерея" else "Gallery"
    val tabActivity = if (isRu) "Журнал" else "Activity"

    val searchPlaceholder = if (isRu) "Поиск команд и действий…" else "Search shortcuts or actions…"
    val newShortcut = if (isRu) "Новая команда" else "New Shortcut"
    val newAutomation = if (isRu) "Новая автоматизация" else "New Automation"
    val run = if (isRu) "Запуск" else "Run"
    val save = if (isRu) "Сохранить" else "Save"
    val cancel = if (isRu) "Отмена" else "Cancel"
    val delete = if (isRu) "Удалить" else "Delete"
    val duplicate = if (isRu) "Дублировать" else "Duplicate"
    val edit = if (isRu) "Изменить" else "Edit"
    val add = if (isRu) "Добавить" else "Add"
    val ok = if (isRu) "ОК" else "OK"
    val close = if (isRu) "Закрыть" else "Close"
    val pinToHome = if (isRu) "На экран «Домой»" else "Add to Home Screen"
    val exportJson = if (isRu) "Экспорт JSON" else "Export JSON"
    val importJson = if (isRu) "Импорт JSON" else "Import JSON"
    val permissions = if (isRu) "Разрешения и настройки" else "Permissions & Settings"

    val emptyShortcuts = if (isRu) {
        "Пока нет команд. Нажмите + чтобы создать сценарий, или выберите готовый в Галерее."
    } else {
        "No shortcuts yet. Tap + to build a workflow or add one from the Gallery."
    }
    val emptyAutomations = if (isRu) {
        "Нет автоматизаций. Нажмите +, чтобы запускать команды по времени, заряду, Wi-Fi, NFC или геозоне."
    } else {
        "No automations yet. Tap + to trigger shortcuts by time, battery, Wi-Fi, NFC, or location."
    }
    val emptyLogs = if (isRu) "История запусков пуста." else "No runs recorded yet."
    val clearLogs = if (isRu) "Очистить" else "Clear"

    val shortcutName = if (isRu) "Название команды" else "Shortcut Name"
    val addAction = if (isRu) "Добавить действие" else "Add Action"
    val showInWidget = if (isRu) "В виджете" else "Home Widget"
    val showInShareSheet = if (isRu) "Поделиться" else "Share Sheet"
    val quickTile = if (isRu) "Плитка шторки" else "Quick Tile"
    val branchThen = if (isRu) "Тогда" else "Then"
    val branchElse = if (isRu) "Иначе" else "Otherwise"
    val branchBody = if (isRu) "Повторять" else "Do"
    val outputVarLabel = if (isRu) "Имя переменной результата (необяз.)" else "Output variable name (optional)"
    val pickApp = if (isRu) "Выбрать приложение" else "Select App"
    val pickShortcut = if (isRu) "Выбрать команду" else "Select Shortcut"
    val variablesInsert = if (isRu) "Вставить переменную:" else "Insert variable:"

    val gallerySubtitle = if (isRu) {
        "Готовые сценарии в стиле Apple Shortcuts («Команды»)"
    } else {
        "Ready-to-use workflows inspired by Apple Shortcuts"
    }

    fun stepsCount(n: Int): String = if (isRu) "$n действ." else "$n actions"

    fun categoryLabel(cat: ActionCategory): String = when (cat) {
        ActionCategory.SCRIPTING -> if (isRu) "Скрипты и логика" else "Scripting & Flow"
        ActionCategory.DEVICE -> if (isRu) "Устройство и система" else "Device & System"
        ActionCategory.APPS -> if (isRu) "Приложения и сигналы" else "Apps & Alerts"
        ActionCategory.TEXT_FILES -> if (isRu) "Текст, буфер и файлы" else "Text, Clipboard & Files"
        ActionCategory.WEB_DATA -> if (isRu) "Сеть и JSON" else "Web & JSON"
    }
}
