package com.flowshortcuts.app.domain.catalog

data class VariableDescriptor(
    val key: String,
    val labelRu: String,
    val labelEn: String,
    val descriptionRu: String,
    val descriptionEn: String,
    val showQuickChip: Boolean = true
) {
    val token: String get() = "{{$key}}"
    fun label(isRu: Boolean): String = if (isRu) labelRu else labelEn
    fun description(isRu: Boolean): String = if (isRu) descriptionRu else descriptionEn
}

object VariableCatalog {

    private val tokenPattern = Regex("""\{\{([A-Za-z0-9_.-]+)\}\}""")

    val all: List<VariableDescriptor> = listOf(
        VariableDescriptor(
            key = "PreviousOutput",
            labelRu = "Результат прошлого шага",
            labelEn = "Previous step result",
            descriptionRu = "Значение, которое вернул предыдущий блок действия",
            descriptionEn = "Value returned by the previous action block"
        ),
        VariableDescriptor(
            key = "Clipboard",
            labelRu = "Буфер обмена",
            labelEn = "Clipboard",
            descriptionRu = "Текущий скопированный текст из буфера обмена",
            descriptionEn = "Current text copied to the clipboard"
        ),
        VariableDescriptor(
            key = "BatteryLevel",
            labelRu = "Заряд батареи (%)",
            labelEn = "Battery (%)",
            descriptionRu = "Текущий уровень заряда батареи от 0 до 100",
            descriptionEn = "Current battery percentage from 0 to 100"
        ),
        VariableDescriptor(
            key = "CurrentDate",
            labelRu = "Текущая дата",
            labelEn = "Current date",
            descriptionRu = "Сегодняшняя дата в формате ГГГГ-ММ-ДД",
            descriptionEn = "Today's date in YYYY-MM-DD format"
        ),
        VariableDescriptor(
            key = "CurrentTime",
            labelRu = "Текущее время",
            labelEn = "Current time",
            descriptionRu = "Текущее время в формате ЧЧ:ММ",
            descriptionEn = "Current time in HH:MM format"
        ),
        VariableDescriptor(
            key = "ShareInput",
            labelRu = "Текст из «Поделиться»",
            labelEn = "Shared text",
            descriptionRu = "Текст или ссылка, переданные через меню «Поделиться»",
            descriptionEn = "Text or link received via the Android Share sheet"
        ),
        VariableDescriptor(
            key = "TriggerData",
            labelRu = "Данные триггера",
            labelEn = "Trigger data",
            descriptionRu = "Значение от сработавшего правила (имя Wi-Fi сети, ID NFC-метки, пакет приложения)",
            descriptionEn = "Value passed by the automation trigger (Wi-Fi SSID, NFC ID, package name)"
        ),
        VariableDescriptor(
            key = "IsCharging",
            labelRu = "Идёт зарядка",
            labelEn = "Is charging",
            descriptionRu = "true, если телефон подключён к зарядке, иначе false",
            descriptionEn = "true while charging, otherwise false",
            showQuickChip = false
        ),
        VariableDescriptor(
            key = "DeviceName",
            labelRu = "Модель телефона",
            labelEn = "Device model",
            descriptionRu = "Производитель и модель вашего устройства",
            descriptionEn = "Manufacturer and model name of your device",
            showQuickChip = false
        ),
        VariableDescriptor(
            key = "RepeatItem",
            labelRu = "Элемент списка",
            labelEn = "Loop item",
            descriptionRu = "Текущий элемент внутри цикла «Для каждого элемента»",
            descriptionEn = "Current item inside a Repeat with Each loop",
            showQuickChip = false
        ),
        VariableDescriptor(
            key = "RepeatIndex",
            labelRu = "Номер шага цикла",
            labelEn = "Loop index",
            descriptionRu = "Порядковый номер текущей итерации цикла (1, 2, 3…)",
            descriptionEn = "1-based index of the current loop iteration",
            showQuickChip = false
        ),
        VariableDescriptor(
            key = "LocationLat",
            labelRu = "Широта (GPS)",
            labelEn = "Latitude (GPS)",
            descriptionRu = "Широта после шага «Получить геолокацию»",
            descriptionEn = "Latitude filled after Get Location",
            showQuickChip = false
        ),
        VariableDescriptor(
            key = "LocationLon",
            labelRu = "Долгота (GPS)",
            labelEn = "Longitude (GPS)",
            descriptionRu = "Долгота после шага «Получить геолокацию»",
            descriptionEn = "Longitude filled after Get Location",
            showQuickChip = false
        ),
        VariableDescriptor(
            key = "HttpStatus",
            labelRu = "Код ответа HTTP",
            labelEn = "HTTP status",
            descriptionRu = "Числовой статус после HTTP-запроса (например, 200)",
            descriptionEn = "Numeric status code after HTTP Request (e.g. 200)",
            showQuickChip = false
        ),
        VariableDescriptor(
            key = "NfcTagId",
            labelRu = "ID NFC-метки",
            labelEn = "NFC tag ID",
            descriptionRu = "Уникальный идентификатор отсканированной NFC-метки",
            descriptionEn = "Unique identifier of the scanned NFC tag",
            showQuickChip = false
        ),
        VariableDescriptor(
            key = "NfcPayload",
            labelRu = "Текст NFC-метки",
            labelEn = "NFC text",
            descriptionRu = "Текстовое содержимое, прочитанное с NFC-метки",
            descriptionEn = "Text payload read from the NFC tag",
            showQuickChip = false
        )
    )

    val quickChips: List<VariableDescriptor> = all.filter { it.showQuickChip }

    fun findByKey(key: String): VariableDescriptor? {
        val root = key.substringBefore('.')
        return all.firstOrNull { it.key == key || it.key == root }
    }

    /**
     * Returns a concise human-readable explanation of all `{{...}}` tokens found in [text],
     * or null if [text] contains no placeholders.
     */
    fun explainTokensIn(text: String, isRu: Boolean): String? {
        if (!text.contains("{{")) return null
        val keys = tokenPattern.findAll(text).map { it.groupValues[1] }.distinct().toList()
        if (keys.isEmpty()) return null
        return keys.joinToString(" • ") { key ->
            val known = findByKey(key)
            if (known != null) {
                "{{${key}}} — ${known.label(isRu)}"
            } else {
                "{{${key}}} — ${if (isRu) "пользовательская переменная" else "custom variable"}"
            }
        }
    }
}
