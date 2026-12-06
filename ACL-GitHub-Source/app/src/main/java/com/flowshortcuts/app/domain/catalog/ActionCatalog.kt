package com.flowshortcuts.app.domain.catalog

import com.flowshortcuts.app.domain.model.ActionCategory
import com.flowshortcuts.app.domain.model.ActionStep
import com.flowshortcuts.app.domain.model.ActionType

enum class ParamInputType {
    TEXT,
    MULTILINE_TEXT,
    NUMBER,
    SELECT,
    APP_PICKER,
    SHORTCUT_PICKER,
    TUNNEL_PICKER
}

data class ParamSpec(
    val key: String,
    val labelEn: String,
    val labelRu: String,
    val inputType: ParamInputType = ParamInputType.TEXT,
    val defaultValue: String = "",
    val hintEn: String = "",
    val hintRu: String = "",
    val options: List<Pair<String, String>> = emptyList() // value to displayLabel
)

data class ActionMetadata(
    val type: ActionType,
    val titleEn: String,
    val titleRu: String,
    val descriptionEn: String,
    val descriptionRu: String,
    val colorHex: Long,
    val producesOutput: Boolean = true,
    val params: List<ParamSpec> = emptyList()
) {
    val category: ActionCategory get() = type.category
    fun title(isRussian: Boolean): String = if (isRussian) titleRu else titleEn
    fun description(isRussian: Boolean): String = if (isRussian) descriptionRu else descriptionEn
}

object ActionCatalog {

    val all: List<ActionMetadata> = listOf(
        // === SCRIPTING ===
        ActionMetadata(
            type = ActionType.COMMENT,
            titleEn = "Comment",
            titleRu = "Комментарий",
            descriptionEn = "Add a note explaining your shortcut steps",
            descriptionRu = "Пояснение к шагам команды",
            colorHex = 0xFF6B7280,
            producesOutput = false,
            params = listOf(
                ParamSpec("text", "Note", "Текст заметки", ParamInputType.MULTILINE_TEXT, "")
            )
        ),
        ActionMetadata(
            type = ActionType.WAIT,
            titleEn = "Wait",
            titleRu = "Ждать",
            descriptionEn = "Pause execution for a number of seconds",
            descriptionRu = "Пауза на указанное число секунд",
            colorHex = 0xFF6366F1,
            producesOutput = false,
            params = listOf(
                ParamSpec("seconds", "Seconds", "Секунды", ParamInputType.NUMBER, "1")
            )
        ),
        ActionMetadata(
            type = ActionType.SET_VARIABLE,
            titleEn = "Set Variable",
            titleRu = "Задать переменную",
            descriptionEn = "Save a value into a named variable",
            descriptionRu = "Сохранить значение в переменную",
            colorHex = 0xFFF59E0B,
            params = listOf(
                ParamSpec("name", "Variable name", "Имя переменной", ParamInputType.TEXT, "myVar"),
                ParamSpec("value", "Value", "Значение", ParamInputType.TEXT, "{{PreviousOutput}}")
            )
        ),
        ActionMetadata(
            type = ActionType.ASK_INPUT,
            titleEn = "Ask for Input",
            titleRu = "Запросить ввод",
            descriptionEn = "Show a dialog asking the user for text or numbers",
            descriptionRu = "Показать окно ввода текста пользователю",
            colorHex = 0xFF8B5CF6,
            params = listOf(
                ParamSpec("prompt", "Prompt", "Вопрос", ParamInputType.TEXT, "Enter text:"),
                ParamSpec("defaultValue", "Default value", "По умолчанию", ParamInputType.TEXT, "")
            )
        ),
        ActionMetadata(
            type = ActionType.CHOOSE_FROM_MENU,
            titleEn = "Choose from Menu",
            titleRu = "Выбрать из меню",
            descriptionEn = "Present options and output the selected item",
            descriptionRu = "Показать меню выбора и передать выбранный пункт",
            colorHex = 0xFF8B5CF6,
            params = listOf(
                ParamSpec("prompt", "Prompt", "Заголовок", ParamInputType.TEXT, "Choose an option"),
                ParamSpec("options", "Options (one per line)", "Варианты (по строкам)", ParamInputType.MULTILINE_TEXT, "Option 1\nOption 2")
            )
        ),
        ActionMetadata(
            type = ActionType.IF_CONDITION,
            titleEn = "If Condition",
            titleRu = "Если (условие)",
            descriptionEn = "Run different blocks depending on a condition",
            descriptionRu = "Выполнить ветку «То» или «Иначе» по условию",
            colorHex = 0xFF64748B,
            producesOutput = false,
            params = listOf(
                ParamSpec("left", "Input", "Значение", ParamInputType.TEXT, "{{PreviousOutput}}"),
                ParamSpec(
                    "operator",
                    "Condition",
                    "Условие",
                    ParamInputType.SELECT,
                    "CONTAINS",
                    options = listOf(
                        "EQUALS" to "Equals / Равно",
                        "NOT_EQUALS" to "Not equals / Не равно",
                        "CONTAINS" to "Contains / Содержит",
                        "NOT_CONTAINS" to "Does not contain / Не содержит",
                        "GREATER_THAN" to "Greater than / Больше (>)",
                        "LESS_THAN" to "Less than / Меньше (<)",
                        "IS_EMPTY" to "Is empty / Пусто",
                        "IS_NOT_EMPTY" to "Is not empty / Не пусто"
                    )
                ),
                ParamSpec("right", "Compare to", "Сравнить с", ParamInputType.TEXT, "")
            )
        ),
        ActionMetadata(
            type = ActionType.REPEAT_COUNT,
            titleEn = "Repeat",
            titleRu = "Повторить N раз",
            descriptionEn = "Repeat nested actions a specified number of times",
            descriptionRu = "Повторить вложенные действия заданное число раз",
            colorHex = 0xFF64748B,
            producesOutput = false,
            params = listOf(
                ParamSpec("count", "Count", "Количество", ParamInputType.NUMBER, "3")
            )
        ),
        ActionMetadata(
            type = ActionType.FOR_EACH,
            titleEn = "Repeat with Each",
            titleRu = "Для каждого элемента",
            descriptionEn = "Iterate over each item in a list (sets 'Loop item' {{RepeatItem}})",
            descriptionRu = "Перебор элементов списка (переменная «Элемент списка» {{RepeatItem}})",
            colorHex = 0xFF64748B,
            producesOutput = false,
            params = listOf(
                ParamSpec("items", "List", "Список", ParamInputType.MULTILINE_TEXT, "{{PreviousOutput}}"),
                ParamSpec(
                    "delimiter",
                    "Delimiter",
                    "Разделитель",
                    ParamInputType.SELECT,
                    "NEWLINE",
                    options = listOf(
                        "NEWLINE" to "New line / Новая строка",
                        "COMMA" to "Comma / Запятая",
                        "SPACE" to "Space / Пробел"
                    )
                )
            )
        ),
        ActionMetadata(
            type = ActionType.CALCULATE,
            titleEn = "Calculate Expression",
            titleRu = "Вычислить",
            descriptionEn = "Evaluate math expressions (+, -, *, /, %)",
            descriptionRu = "Вычислить математическое выражение (+, -, *, /, %)",
            colorHex = 0xFF0EA5E9,
            params = listOf(
                ParamSpec("expression", "Expression", "Выражение", ParamInputType.TEXT, "({{BatteryLevel}} * 2) + 10")
            )
        ),
        ActionMetadata(
            type = ActionType.RUN_SHORTCUT,
            titleEn = "Run Shortcut",
            titleRu = "Запустить команду",
            descriptionEn = "Execute another shortcut and receive its output",
            descriptionRu = "Вызвать другую команду и получить её результат",
            colorHex = 0xFF3B5BDB,
            params = listOf(
                ParamSpec("shortcutId", "Shortcut", "Команда", ParamInputType.SHORTCUT_PICKER, "")
            )
        ),
        ActionMetadata(
            type = ActionType.STOP_SHORTCUT,
            titleEn = "Stop This Shortcut",
            titleRu = "Остановить команду",
            descriptionEn = "Immediately end execution",
            descriptionRu = "Немедленно завершить выполнение команды",
            colorHex = 0xFFEF4444,
            producesOutput = false
        ),

        // === DEVICE ===
        ActionMetadata(
            type = ActionType.SET_BRIGHTNESS,
            titleEn = "Set Brightness",
            titleRu = "Яркость экрана",
            descriptionEn = "Set screen brightness (0 to 100%)",
            descriptionRu = "Установить яркость экрана (0–100%)",
            colorHex = 0xFFF59E0B,
            params = listOf(
                ParamSpec("level", "Brightness (0-100)", "Яркость (0-100)", ParamInputType.NUMBER, "50")
            )
        ),
        ActionMetadata(
            type = ActionType.TOGGLE_FLASHLIGHT,
            titleEn = "Flashlight",
            titleRu = "Фонарик",
            descriptionEn = "Turn flashlight on, off, or toggle it",
            descriptionRu = "Включить, выключить или переключить фонарик",
            colorHex = 0xFFF59E0B,
            params = listOf(
                ParamSpec(
                    "mode",
                    "Mode",
                    "Режим",
                    ParamInputType.SELECT,
                    "TOGGLE",
                    options = listOf(
                        "TOGGLE" to "Toggle / Переключить",
                        "ON" to "Turn On / Включить",
                        "OFF" to "Turn Off / Выключить"
                    )
                )
            )
        ),
        ActionMetadata(
            type = ActionType.SET_VOLUME,
            titleEn = "Set Volume",
            titleRu = "Громкость",
            descriptionEn = "Adjust Media, Ring, Alarm, or Notification volume",
            descriptionRu = "Настроить громкость мультимедиа, звонка или будильника",
            colorHex = 0xFFEC4899,
            params = listOf(
                ParamSpec(
                    "stream",
                    "Stream",
                    "Канал",
                    ParamInputType.SELECT,
                    "MEDIA",
                    options = listOf(
                        "MEDIA" to "Media / Мультимедиа",
                        "RING" to "Ring / Звонок",
                        "ALARM" to "Alarm / Будильник",
                        "NOTIFICATION" to "Notification / Уведомления"
                    )
                ),
                ParamSpec("level", "Level (0-100)", "Уровень (0-100)", ParamInputType.NUMBER, "50")
            )
        ),
        ActionMetadata(
            type = ActionType.SET_DND,
            titleEn = "Do Not Disturb",
            titleRu = "Не беспокоить",
            descriptionEn = "Enable, disable, or toggle Do Not Disturb mode",
            descriptionRu = "Управление режимом «Не беспокоить»",
            colorHex = 0xFF7C3AED,
            params = listOf(
                ParamSpec(
                    "mode",
                    "Mode",
                    "Режим",
                    ParamInputType.SELECT,
                    "TOGGLE",
                    options = listOf(
                        "TOGGLE" to "Toggle / Переключить",
                        "ON" to "Turn On / Включить",
                        "OFF" to "Turn Off / Выключить"
                    )
                )
            )
        ),
        ActionMetadata(
            type = ActionType.OPEN_SETTINGS_PANEL,
            titleEn = "Open Settings Panel",
            titleRu = "Панель настроек",
            descriptionEn = "Open quick Android panel for Wi-Fi, Bluetooth, Internet, or NFC",
            descriptionRu = "Открыть быструю панель Wi-Fi, Bluetooth, интернета или NFC",
            colorHex = 0xFF0284C7,
            producesOutput = false,
            params = listOf(
                ParamSpec(
                    "panel",
                    "Panel",
                    "Панель",
                    ParamInputType.SELECT,
                    "WIFI",
                    options = listOf(
                        "WIFI" to "Wi-Fi",
                        "INTERNET" to "Internet / Интернет",
                        "BLUETOOTH" to "Bluetooth",
                        "VOLUME" to "Volume / Громкость",
                        "NFC" to "NFC"
                    )
                )
            )
        ),
        ActionMetadata(
            type = ActionType.VIBRATE,
            titleEn = "Vibrate Device",
            titleRu = "Вибрация",
            descriptionEn = "Trigger haptic feedback or vibration",
            descriptionRu = "Короткая или длинная вибрация устройства",
            colorHex = 0xFF6366F1,
            producesOutput = false,
            params = listOf(
                ParamSpec("durationMs", "Duration (ms)", "Длительность (мс)", ParamInputType.NUMBER, "250")
            )
        ),
        ActionMetadata(
            type = ActionType.GET_BATTERY_STATUS,
            titleEn = "Get Battery Level",
            titleRu = "Статус батареи",
            descriptionEn = "Read current battery percentage and charging state",
            descriptionRu = "Получить текущий процент заряда и статус зарядки",
            colorHex = 0xFF10B981
        ),
        ActionMetadata(
            type = ActionType.GET_LOCATION,
            titleEn = "Get Current Location",
            titleRu = "Текущая геолокация",
            descriptionEn = "Get latitude, longitude, and Google Maps link",
            descriptionRu = "Получить координаты и ссылку на карту",
            colorHex = 0xFF10B981
        ),
        ActionMetadata(
            type = ActionType.ACCESSIBILITY_ACTION,
            titleEn = "System Navigation",
            titleRu = "Системное действие",
            descriptionEn = "Perform Back, Home, Recents, Lock Screen, or Screenshot (requires Accessibility)",
            descriptionRu = "Назад, Домой, Недавние, Блокировка или Скриншот (через спец. возможности)",
            colorHex = 0xFF475569,
            producesOutput = false,
            params = listOf(
                ParamSpec(
                    "action",
                    "Action",
                    "Действие",
                    ParamInputType.SELECT,
                    "SCREENSHOT",
                    options = listOf(
                        "SCREENSHOT" to "Take Screenshot / Скриншот",
                        "HOME" to "Home / Домой",
                        "BACK" to "Back / Назад",
                        "RECENTS" to "Recents / Недавние",
                        "NOTIFICATIONS" to "Notifications / Шторка",
                        "LOCK_SCREEN" to "Lock Screen / Заблокировать"
                    )
                )
            )
        ),
        ActionMetadata(
            type = ActionType.CONTROL_VPN,
            titleEn = "Connect / Toggle VPN",
            titleRu = "Включить VPN (в фоне / без открытия)",
            descriptionEn = "Start VPN silently via WireGuard/Broadcast, via Quick Settings tile (no VPN app UI), or via app tap",
            descriptionRu = "Включить VPN в фоне (WireGuard / Broadcast), через плитку шторки (не открывая VPN-приложение) или через окно VPN",
            colorHex = 0xFF0EA5E9,
            producesOutput = false,
            params = listOf(
                ParamSpec(
                    "mode",
                    "Mode",
                    "Способ включения",
                    ParamInputType.SELECT,
                    "QUICK_TILE_TOGGLE",
                    options = listOf(
                        "QUICK_TILE_TOGGLE" to "Quick Settings Tile (no VPN app UI) / Плитка шторки (без окна VPN)",
                        "WIREGUARD_TUNNEL" to "Background: WireGuard / AmneziaWG / В фоне: WireGuard / AmneziaWG",
                        "SILENT_BROADCAST" to "Background: AdGuard / Broadcast / В фоне: Broadcast Intent",
                        "AUTO_TAP_APP" to "Open VPN app & tap Connect / Открыть VPN и нажать кнопку",
                        "VPN_SETTINGS" to "Open Android VPN Settings / Настройки VPN Android"
                    )
                ),
                ParamSpec("tileKeywords", "Quick Tile name(s)", "Название плитки в шторке (через запятую)", ParamInputType.TEXT, "VPN,WireGuard,Amnezia,v2rayNG,Outline,AdGuard,Happ"),
                ParamSpec("packageName", "VPN Application", "VPN-приложение", ParamInputType.APP_PICKER, ""),
                ParamSpec("tunnelName", "WireGuard / AmneziaWG tunnel name", "Имя туннеля (для WireGuard / AmneziaWG)", ParamInputType.TUNNEL_PICKER, ""),
                ParamSpec("broadcastAction", "Broadcast Action (for Silent Broadcast)", "Broadcast Action (для фонового Intent)", ParamInputType.TEXT, "com.adguard.android.action.START_PROTECTION"),
                ParamSpec("buttonText", "Button text (for Open VPN app mode)", "Текст кнопки (для режима через окно VPN)", ParamInputType.TEXT, "Подключить,Connect,Start,Включить"),
                ParamSpec(
                    "returnBack",
                    "Return to previous app after connecting",
                    "Вернуться обратно после нажатия",
                    ParamInputType.SELECT,
                    "true",
                    options = listOf(
                        "true" to "Yes / Да",
                        "false" to "No / Нет"
                    )
                )
            )
        ),
        ActionMetadata(
            type = ActionType.CLICK_UI_TEXT,
            titleEn = "Tap UI Button in App",
            titleRu = "Нажать кнопку в приложении",
            descriptionEn = "Find and tap an on-screen button by text using Accessibility Service",
            descriptionRu = "Найти и нажать кнопку на экране по тексту (через спец. возможности)",
            colorHex = 0xFF6366F1,
            producesOutput = false,
            params = listOf(
                ParamSpec("keywords", "Button text (comma-separated)", "Текст кнопки (через запятую)", ParamInputType.TEXT, "Подключить,Connect"),
                ParamSpec("waitMs", "Delay before tapping (ms)", "Задержка перед нажатием (мс)", ParamInputType.NUMBER, "1200")
            )
        ),
        ActionMetadata(
            type = ActionType.CONNECT_BLUETOOTH,
            titleEn = "Bluetooth Control & Connect",
            titleRu = "Bluetooth: вкл/выкл и подключение",
            descriptionEn = "Enable/disable Bluetooth and connect or disconnect a paired device",
            descriptionRu = "Включение/выключение Bluetooth, подключение и отключение устройства",
            colorHex = 0xFF2563EB,
            producesOutput = false,
            params = listOf(
                ParamSpec(
                    "mode",
                    "Mode",
                    "Режим",
                    ParamInputType.SELECT,
                    "CONNECT",
                    options = listOf(
                        "ENABLE_AND_CONNECT" to "Enable & Connect / Включить и подключиться",
                        "DISCONNECT_AND_DISABLE" to "Disconnect & Disable / Отключиться и выключить",
                        "CONNECT" to "Connect device / Подключиться к устройству",
                        "DISCONNECT" to "Disconnect device / Отключиться от устройства",
                        "ENABLE" to "Turn On Bluetooth / Включить Bluetooth",
                        "DISABLE" to "Turn Off Bluetooth / Выключить Bluetooth"
                    )
                ),
                ParamSpec("deviceName", "Device name (for connect/disconnect)", "Имя устройства (напр. JBL)", ParamInputType.TEXT, ""),
                ParamSpec("deviceAddress", "MAC address (optional)", "MAC-адрес (необязательно)", ParamInputType.TEXT, "")
            )
        ),
        ActionMetadata(
            type = ActionType.SET_RINGER_MODE,
            titleEn = "Sound / Ringer Mode",
            titleRu = "Режим звука",
            descriptionEn = "Switch between Normal sound, Vibrate, or Silent mode",
            descriptionRu = "Переключить режим: Звук, Вибрация или Без звука",
            colorHex = 0xFFEC4899,
            producesOutput = false,
            params = listOf(
                ParamSpec(
                    "mode",
                    "Sound Mode",
                    "Режим",
                    ParamInputType.SELECT,
                    "SILENT",
                    options = listOf(
                        "NORMAL" to "Normal / Звук включён",
                        "VIBRATE" to "Vibrate / Вибрация",
                        "SILENT" to "Silent / Без звука"
                    )
                )
            )
        ),
        ActionMetadata(
            type = ActionType.MEDIA_CONTROL,
            titleEn = "Media Playback Control",
            titleRu = "Управление плеером",
            descriptionEn = "Play/Pause, Next track, Previous track, or Stop media",
            descriptionRu = "Пауза/Пуск, Следующий трек, Предыдущий трек или Стоп",
            colorHex = 0xFF8B5CF6,
            producesOutput = false,
            params = listOf(
                ParamSpec(
                    "command",
                    "Command",
                    "Команда",
                    ParamInputType.SELECT,
                    "PLAY_PAUSE",
                    options = listOf(
                        "PLAY_PAUSE" to "Play / Pause — Пуск / Пауза",
                        "NEXT" to "Next Track — Следующий трек",
                        "PREVIOUS" to "Previous Track — Предыдущий трек",
                        "STOP" to "Stop — Стоп"
                    )
                )
            )
        ),
        ActionMetadata(
            type = ActionType.READ_NFC_TAG,
            titleEn = "Scan NFC Tag",
            titleRu = "Сканировать NFC-метку",
            descriptionEn = "Wait for an NFC tag tap and output its text/URL and ID",
            descriptionRu = "Считать текст/ссылку и ID с приложенной NFC-метки",
            colorHex = 0xFFEC4899,
            params = listOf(
                ParamSpec("prompt", "Prompt", "Подсказка", ParamInputType.TEXT, "Hold NFC tag near the back of your phone")
            )
        ),
        ActionMetadata(
            type = ActionType.WRITE_NFC_TAG,
            titleEn = "Write NFC Tag",
            titleRu = "Записать на NFC-метку",
            descriptionEn = "Write text or a URL onto a physical NFC tag",
            descriptionRu = "Записать текст или ссылку (URL) на NFC-метку",
            colorHex = 0xFFEC4899,
            params = listOf(
                ParamSpec("content", "Text or URL", "Текст или ссылка", ParamInputType.TEXT, "{{PreviousOutput}}"),
                ParamSpec(
                    "asUri",
                    "Format",
                    "Формат записи",
                    ParamInputType.SELECT,
                    "false",
                    options = listOf(
                        "false" to "Text / Обычный текст",
                        "true" to "URL / Deep Link"
                    )
                )
            )
        ),

        // === APPS ===
        ActionMetadata(
            type = ActionType.OPEN_APP,
            titleEn = "Open App",
            titleRu = "Открыть приложение",
            descriptionEn = "Launch an installed application",
            descriptionRu = "Запустить выбранное приложение",
            colorHex = 0xFF2563EB,
            producesOutput = false,
            params = listOf(
                ParamSpec("packageName", "Application", "Приложение", ParamInputType.APP_PICKER, "")
            )
        ),
        ActionMetadata(
            type = ActionType.OPEN_URL,
            titleEn = "Open URL / Link",
            titleRu = "Открыть ссылку",
            descriptionEn = "Open a link or deep link in the default browser or chosen app",
            descriptionRu = "Открыть ссылку (URL) или deep-link в браузере или выбранном приложении",
            colorHex = 0xFF2563EB,
            producesOutput = false,
            params = listOf(
                ParamSpec("url", "URL / Link", "Ссылка (URL)", ParamInputType.TEXT, "https://"),
                ParamSpec("packageName", "Open in Browser / App (optional)", "Открыть в приложении (необязательно)", ParamInputType.APP_PICKER, "")
            )
        ),
        ActionMetadata(
            type = ActionType.CALL_NUMBER,
            titleEn = "Call Phone Number",
            titleRu = "Позвонить на номер",
            descriptionEn = "Start a phone call immediately or open the dialer with a number",
            descriptionRu = "Совершить звонок на указанный номер или открыть набор номера",
            colorHex = 0xFF16A34A,
            producesOutput = false,
            params = listOf(
                ParamSpec("phoneNumber", "Phone number", "Номер телефона", ParamInputType.TEXT, "+7"),
                ParamSpec(
                    "mode",
                    "Mode",
                    "Режим",
                    ParamInputType.SELECT,
                    "DIRECT",
                    options = listOf(
                        "DIRECT" to "Call immediately / Позвонить сразу",
                        "DIAL" to "Open dialer / Открыть набор номера"
                    )
                )
            )
        ),
        ActionMetadata(
            type = ActionType.SEND_APP_INTENT,
            titleEn = "Send App Intent / Deep Link",
            titleRu = "Действие другого приложения (Intent)",
            descriptionEn = "Launch an action or deep link URI targeted to a specific app",
            descriptionRu = "Вызвать действие или deep-link в выбранном приложении",
            colorHex = 0xFF2563EB,
            producesOutput = false,
            params = listOf(
                ParamSpec("packageName", "Target App (optional)", "Приложение (необязательно)", ParamInputType.APP_PICKER, ""),
                ParamSpec("action", "Intent Action", "Intent Action", ParamInputType.TEXT, "android.intent.action.VIEW"),
                ParamSpec("dataUri", "Data URI (optional)", "URI / Deep Link", ParamInputType.TEXT, "")
            )
        ),
        ActionMetadata(
            type = ActionType.SHOW_NOTIFICATION,
            titleEn = "Show Notification",
            titleRu = "Показать уведомление",
            descriptionEn = "Display a system notification with custom title and text",
            descriptionRu = "Отправить системное уведомление",
            colorHex = 0xFFEF4444,
            producesOutput = false,
            params = listOf(
                ParamSpec("title", "Title", "Заголовок", ParamInputType.TEXT, "A.C.L"),
                ParamSpec("body", "Message", "Текст", ParamInputType.MULTILINE_TEXT, "{{PreviousOutput}}")
            )
        ),
        ActionMetadata(
            type = ActionType.SHOW_ALERT,
            titleEn = "Show Result / Alert",
            titleRu = "Показать результат",
            descriptionEn = "Display a popup alert dialog with text",
            descriptionRu = "Показать диалоговое окно с результатом",
            colorHex = 0xFF8B5CF6,
            producesOutput = false,
            params = listOf(
                ParamSpec("title", "Title", "Заголовок", ParamInputType.TEXT, "Result"),
                ParamSpec("message", "Message", "Текст", ParamInputType.MULTILINE_TEXT, "{{PreviousOutput}}")
            )
        ),
        ActionMetadata(
            type = ActionType.SET_ALARM,
            titleEn = "Create Alarm",
            titleRu = "Создать будильник",
            descriptionEn = "Set an alarm in the Clock app",
            descriptionRu = "Установить будильник на заданное время",
            colorHex = 0xFFF97316,
            producesOutput = false,
            params = listOf(
                ParamSpec("hour", "Hour (0-23)", "Час (0-23)", ParamInputType.NUMBER, "8"),
                ParamSpec("minute", "Minute (0-59)", "Минуты (0-59)", ParamInputType.NUMBER, "0"),
                ParamSpec("label", "Label", "Подпись", ParamInputType.TEXT, "Shortcut Alarm")
            )
        ),
        ActionMetadata(
            type = ActionType.START_TIMER,
            titleEn = "Start Timer",
            titleRu = "Запустить таймер",
            descriptionEn = "Start a countdown timer in the Clock app",
            descriptionRu = "Запустить таймер в приложении «Часы»",
            colorHex = 0xFFF97316,
            producesOutput = false,
            params = listOf(
                ParamSpec("seconds", "Duration (seconds)", "Длительность (сек)", ParamInputType.NUMBER, "300"),
                ParamSpec("label", "Label", "Название", ParamInputType.TEXT, "Timer")
            )
        ),
        ActionMetadata(
            type = ActionType.SPEAK_TEXT,
            titleEn = "Speak Text",
            titleRu = "Произнести текст",
            descriptionEn = "Read text aloud using Text-to-Speech",
            descriptionRu = "Озвучить текст голосом (TTS)",
            colorHex = 0xFFEC4899,
            producesOutput = false,
            params = listOf(
                ParamSpec("text", "Text", "Текст", ParamInputType.MULTILINE_TEXT, "{{PreviousOutput}}")
            )
        ),

        // === TEXT & FILES ===
        ActionMetadata(
            type = ActionType.TEXT_BLOCK,
            titleEn = "Text",
            titleRu = "Текст",
            descriptionEn = "Create text with variable placeholders",
            descriptionRu = "Сформировать текст с подстановкой переменных",
            colorHex = 0xFFF59E0B,
            params = listOf(
                ParamSpec("text", "Text", "Текст", ParamInputType.MULTILINE_TEXT, "")
            )
        ),
        ActionMetadata(
            type = ActionType.REPLACE_TEXT,
            titleEn = "Replace Text",
            titleRu = "Заменить текст",
            descriptionEn = "Find and replace substrings in text",
            descriptionRu = "Найти и заменить фрагмент текста",
            colorHex = 0xFFF59E0B,
            params = listOf(
                ParamSpec("input", "Input text", "Исходный текст", ParamInputType.MULTILINE_TEXT, "{{PreviousOutput}}"),
                ParamSpec("find", "Find", "Найти", ParamInputType.TEXT, ""),
                ParamSpec("replaceWith", "Replace with", "Заменить на", ParamInputType.TEXT, "")
            )
        ),
        ActionMetadata(
            type = ActionType.SPLIT_TEXT,
            titleEn = "Split Text",
            titleRu = "Разделить текст",
            descriptionEn = "Split text by delimiter into lines",
            descriptionRu = "Разбить текст по разделителю на строки",
            colorHex = 0xFFF59E0B,
            params = listOf(
                ParamSpec("input", "Input text", "Исходный текст", ParamInputType.MULTILINE_TEXT, "{{PreviousOutput}}"),
                ParamSpec("delimiter", "Separator", "Разделитель", ParamInputType.TEXT, ",")
            )
        ),
        ActionMetadata(
            type = ActionType.GET_CLIPBOARD,
            titleEn = "Get Clipboard",
            titleRu = "Получить буфер обмена",
            descriptionEn = "Read current text from clipboard",
            descriptionRu = "Прочитать текст из буфера обмена",
            colorHex = 0xFF14B8A6
        ),
        ActionMetadata(
            type = ActionType.SET_CLIPBOARD,
            titleEn = "Copy to Clipboard",
            titleRu = "Копировать в буфер",
            descriptionEn = "Copy text into the system clipboard",
            descriptionRu = "Скопировать текст в буфер обмена",
            colorHex = 0xFF14B8A6,
            params = listOf(
                ParamSpec("text", "Text", "Текст", ParamInputType.MULTILINE_TEXT, "{{PreviousOutput}}")
            )
        ),
        ActionMetadata(
            type = ActionType.SAVE_FILE,
            titleEn = "Save File",
            titleRu = "Сохранить в файл",
            descriptionEn = "Write or append text to a file in app storage",
            descriptionRu = "Записать или дописать текст в файл",
            colorHex = 0xFF0D9488,
            params = listOf(
                ParamSpec("filename", "File name", "Имя файла", ParamInputType.TEXT, "notes.txt"),
                ParamSpec("content", "Content", "Содержимое", ParamInputType.MULTILINE_TEXT, "{{PreviousOutput}}"),
                ParamSpec(
                    "append",
                    "Mode",
                    "Режим",
                    ParamInputType.SELECT,
                    "true",
                    options = listOf(
                        "true" to "Append / Дописать в конец",
                        "false" to "Overwrite / Перезаписать"
                    )
                )
            )
        ),
        ActionMetadata(
            type = ActionType.READ_FILE,
            titleEn = "Read File",
            titleRu = "Прочитать файл",
            descriptionEn = "Read text content from a saved file",
            descriptionRu = "Прочитать содержимое сохранённого файла",
            colorHex = 0xFF0D9488,
            params = listOf(
                ParamSpec("filename", "File name", "Имя файла", ParamInputType.TEXT, "notes.txt")
            )
        ),
        ActionMetadata(
            type = ActionType.SHARE_TEXT,
            titleEn = "Share",
            titleRu = "Поделиться",
            descriptionEn = "Open Android Share Sheet with text",
            descriptionRu = "Открыть системное меню «Поделиться»",
            colorHex = 0xFF3B82F6,
            producesOutput = false,
            params = listOf(
                ParamSpec("text", "Text to share", "Текст", ParamInputType.MULTILINE_TEXT, "{{PreviousOutput}}")
            )
        ),

        // === WEB & JSON ===
        ActionMetadata(
            type = ActionType.HTTP_REQUEST,
            titleEn = "Get Contents of URL (HTTP)",
            titleRu = "HTTP-запрос",
            descriptionEn = "Perform GET, POST, PUT, or DELETE request and get response",
            descriptionRu = "Выполнить сетевой запрос GET/POST/PUT/DELETE",
            colorHex = 0xFF16A34A,
            params = listOf(
                ParamSpec(
                    "method",
                    "Method",
                    "Метод",
                    ParamInputType.SELECT,
                    "GET",
                    options = listOf(
                        "GET" to "GET",
                        "POST" to "POST",
                        "PUT" to "PUT",
                        "DELETE" to "DELETE"
                    )
                ),
                ParamSpec("url", "URL", "URL", ParamInputType.TEXT, "https://api.open-meteo.com/v1/forecast?latitude=55.75&longitude=37.61&current_weather=true"),
                ParamSpec("headers", "Headers (Key: Value per line)", "Заголовки (Ключ: Значение)", ParamInputType.MULTILINE_TEXT, ""),
                ParamSpec("body", "Request Body", "Тело запроса (JSON)", ParamInputType.MULTILINE_TEXT, "")
            )
        ),
        ActionMetadata(
            type = ActionType.GET_JSON_VALUE,
            titleEn = "Get Dictionary Value (JSON)",
            titleRu = "Значение из JSON",
            descriptionEn = "Extract a field from JSON by dot-path (e.g. current_weather.temperature)",
            descriptionRu = "Извлечь поле из JSON по пути (напр. current_weather.temperature)",
            colorHex = 0xFF16A34A,
            params = listOf(
                ParamSpec("json", "JSON text", "JSON", ParamInputType.MULTILINE_TEXT, "{{PreviousOutput}}"),
                ParamSpec("path", "Key path", "Путь к ключу", ParamInputType.TEXT, "current_weather.temperature")
            )
        ),
        ActionMetadata(
            type = ActionType.URL_ENCODE,
            titleEn = "URL Encode",
            titleRu = "URL-кодирование",
            descriptionEn = "Encode text safely for use in URLs",
            descriptionRu = "Закодировать текст для вставки в URL",
            colorHex = 0xFF16A34A,
            params = listOf(
                ParamSpec("text", "Text", "Текст", ParamInputType.TEXT, "{{PreviousOutput}}")
            )
        ),
        ActionMetadata(
            type = ActionType.PARSE_URL,
            titleEn = "Work with Links (URL)",
            titleRu = "Работа со ссылкой (URL)",
            descriptionEn = "Extract links from text, strip tracking params, get domain, path, or query params",
            descriptionRu = "Извлечь ссылку из текста, очистить от UTM-меток, получить домен или параметр",
            colorHex = 0xFF16A34A,
            params = listOf(
                ParamSpec(
                    "mode",
                    "Operation",
                    "Операция",
                    ParamInputType.SELECT,
                    "EXTRACT_FIRST",
                    options = listOf(
                        "EXTRACT_FIRST" to "Extract first link / Извлечь первую ссылку",
                        "EXTRACT_ALL" to "Extract all links / Извлечь все ссылки",
                        "STRIP_TRACKING" to "Clean tracking params / Очистить от UTM-меток",
                        "GET_HOST" to "Get domain (host) / Получить домен",
                        "GET_PATH" to "Get path / Получить путь",
                        "GET_QUERY_PARAM" to "Get query parameter / Получить параметр (?key=)",
                        "SET_QUERY_PARAM" to "Set query parameter / Добавить параметр (?key=val)",
                        "URL_DECODE" to "URL Decode / Декодировать URL"
                    )
                ),
                ParamSpec("input", "Text or URL", "Текст или ссылка", ParamInputType.MULTILINE_TEXT, "{{PreviousOutput}}"),
                ParamSpec("paramName", "Parameter name (for get/set)", "Имя параметра (для ?key=)", ParamInputType.TEXT, ""),
                ParamSpec("paramValue", "Parameter value (for set)", "Значение параметра", ParamInputType.TEXT, "")
            )
        )
    )

    private val byType: Map<ActionType, ActionMetadata> = all.associateBy { it.type }

    fun get(type: ActionType): ActionMetadata = byType.getValue(type)

    fun byCategory(category: ActionCategory): List<ActionMetadata> =
        all.filter { it.category == category }

    fun createDefaultStep(type: ActionType): ActionStep {
        val meta = get(type)
        val defaults = meta.params.associate { it.key to it.defaultValue }
        return ActionStep(type = type, parameters = defaults)
    }
}
