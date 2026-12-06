package com.flowshortcuts.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnTunnelFilterTest {

    @Test
    fun acceptsValidTunnelNames() {
        assertTrue(ShortcutRepository.isValidVpnTunnelName("Asanov_AWG_KZ"))
        assertTrue(ShortcutRepository.isValidVpnTunnelName("Home-WG"))
        assertTrue(ShortcutRepository.isValidVpnTunnelName("NL Amsterdam 1"))
    }

    @Test
    fun rejectsAmneziaSettingsAndMetricsLabels() {
        assertFalse(ShortcutRepository.isValidVpnTunnelName("Интерфейс"))
        assertFalse(ShortcutRepository.isValidVpnTunnelName("AmneziaWG для Android v3.1.4"))
        assertFalse(ShortcutRepository.isValidVpnTunnelName("Экспорт туннелей в zip-файл"))
        assertFalse(ShortcutRepository.isValidVpnTunnelName("Добавить элемент в панель быстрых настроек"))
        assertFalse(ShortcutRepository.isValidVpnTunnelName("Просмотр журналов приложения"))
        assertFalse(ShortcutRepository.isValidVpnTunnelName("Дополнительно"))
        assertFalse(ShortcutRepository.isValidVpnTunnelName("Разрешить управление через внешние приложения"))
        assertFalse(ShortcutRepository.isValidVpnTunnelName("10.0.0.2/32"))
        assertFalse(ShortcutRepository.isValidVpnTunnelName("tx: 1.2 MB"))
    }
}
