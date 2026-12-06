package com.flowshortcuts.app.system

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.flowshortcuts.app.FlowShortcutsApp
import com.flowshortcuts.app.R
import com.flowshortcuts.app.domain.model.Shortcut
import com.flowshortcuts.app.ui.MainActivity
import com.flowshortcuts.app.ui.ShortcutTrampolineActivity
import kotlinx.coroutines.delay

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable? = null,
    val isVpnLikely: Boolean = false
)

data class PairedBluetoothInfo(
    val name: String,
    val address: String
)

data class UniversalVpnControlStatus(
    val installedVpnApps: List<InstalledAppInfo>,
    val missingTunnelPermissions: List<String>,
    val accessibilityEnabled: Boolean,
    val isReady: Boolean
)

object SystemIntegrationHelper {

    private val vpnKeywords = listOf(
        "vpn", "wireguard", "amnezia", "outline", "v2ray", "xray", "nekobox",
        "adguard", "proton", "mullvad", "openvpn", "psiphon", "warp",
        "cloudflare", "surfshark", "nord", "windscribe", "tunnel", "shadowsocks",
        "hiddify", "singbox", "sing-box", "bye", "tor"
    )

    fun pinShortcutToHome(context: Context, shortcut: Shortcut): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false

        val intent = Intent(context, ShortcutTrampolineActivity::class.java).apply {
            action = ShortcutTrampolineActivity.ACTION_RUN_SHORTCUT
            putExtra(ShortcutTrampolineActivity.EXTRA_SHORTCUT_ID, shortcut.id)
            putExtra(ShortcutTrampolineActivity.EXTRA_TRIGGER_SOURCE, "Pinned Shortcut")
        }

        val info = ShortcutInfoCompat.Builder(context, "pin_${shortcut.id}")
            .setShortLabel(shortcut.name.take(25))
            .setLongLabel(shortcut.name)
            .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(intent)
            .build()

        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }

    fun getLaunchableApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString() ?: pkg
                val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                val lower = "${pkg.lowercase()} ${label.lowercase()}"
                val isVpn = vpnKeywords.any { lower.contains(it) }
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    icon = icon,
                    isVpnLikely = isVpn
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    @SuppressLint("MissingPermission")
    fun getPairedBluetoothDevices(context: Context): List<PairedBluetoothInfo> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return emptyList()
        }
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val devices = runCatching { bm?.adapter?.bondedDevices }.getOrNull().orEmpty()
        return devices
            .map { dev ->
                val name = runCatching { dev.name }.getOrNull().orEmpty().ifBlank { dev.address }
                PairedBluetoothInfo(name = name, address = dev.address)
            }
            .sortedBy { it.name.lowercase() }
    }

    fun getCurrentWifiSsid(context: Context): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm != null) {
            val active = cm.activeNetwork
            val caps = cm.getNetworkCapabilities(active)
            if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val info = caps.transportInfo as? WifiInfo
                    val clean = cleanSsid(info?.ssid)
                    if (clean.isNotEmpty()) return clean
                }
            }
        }
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        @Suppress("DEPRECATION")
        return cleanSsid(runCatching { wm?.connectionInfo?.ssid }.getOrNull())
    }

    fun cleanSsid(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim().trim('"')
        return if (trimmed.equals("<unknown ssid>", ignoreCase = true)) "" else trimmed
    }

    suspend fun scanVpnTunnelsFromApp(context: Context, packageName: String): List<String> {
        val service = AppMonitorAccessibilityService.instance ?: return emptyList()
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return emptyList()

        FlowShortcutsApp.instance.automationCoordinator.suppressAppTriggers(8_000L)
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        service.startActivity(launchIntent)

        repeat(14) {
            delay(250)
            if (AppMonitorAccessibilityService.currentForegroundPackage == packageName) {
                return@repeat
            }
        }
        delay(550)

        val found = service.extractVpnTunnelsFromScreen(packageName)
        if (found.isNotEmpty()) {
            FlowShortcutsApp.instance.repository.addDiscoveredTunnels(packageName, found, replace = true)
        }

        val returnIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        service.startActivity(returnIntent)
        return found
    }

    fun getDeclaredVpnTunnelPermissions(context: Context): List<String> {
        val pm = context.packageManager
        val candidates = linkedSetOf(
            "org.amnezia.awg.permission.CONTROL_TUNNELS",
            "com.wireguard.android.permission.CONTROL_TUNNELS",
            "org.amnezia.vpn.permission.CONTROL_TUNNELS"
        )
        runCatching {
            getLaunchableApps(context)
                .filter { it.isVpnLikely }
                .forEach { app ->
                    val pkgInfo = pm.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
                    pkgInfo.permissions?.forEach { permInfo ->
                        if (permInfo.name.endsWith("CONTROL_TUNNELS", ignoreCase = true)) {
                            candidates.add(permInfo.name)
                        }
                    }
                }
        }
        return candidates.filter { perm ->
            runCatching { pm.getPermissionInfo(perm, 0) }.isSuccess
        }
    }

    fun getUniversalVpnControlStatus(context: Context): UniversalVpnControlStatus {
        val vpnApps = getLaunchableApps(context).filter { it.isVpnLikely }
        val declaredTunnelPerms = getDeclaredVpnTunnelPermissions(context)
        val missingPerms = declaredTunnelPerms.filter { perm ->
            ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
        }
        val accessibilityEnabled = AppMonitorAccessibilityService.instance != null
        val isReady = missingPerms.isEmpty() && accessibilityEnabled
        return UniversalVpnControlStatus(
            installedVpnApps = vpnApps,
            missingTunnelPermissions = missingPerms,
            accessibilityEnabled = accessibilityEnabled,
            isReady = isReady
        )
    }
}
