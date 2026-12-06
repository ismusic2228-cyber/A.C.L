package com.flowshortcuts.app.system

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.flowshortcuts.app.FlowShortcutsApp
import com.flowshortcuts.app.data.ShortcutRepository

enum class TileTapOutcome {
    CLICKED,
    ALREADY_ON,
    NOT_FOUND
}

class AppMonitorAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == "com.android.systemui" || pkg == "android") return

        val appWindows = runCatching {
            windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
                .mapNotNull { it.root?.packageName?.toString() }
                .toSet()
        }.getOrDefault(emptySet())

        val activeRootPkg = rootInActiveWindow?.packageName?.toString()
        val hasAppWindows = appWindows.isNotEmpty()
        // Ignore IME/keyboard/overlay popups that do not represent an actual app switch
        val isNonAppOverlay = hasAppWindows && pkg !in appWindows && pkg != activeRootPkg
        if (isNonAppOverlay) return

        val visibleApps = buildSet {
            addAll(appWindows)
            if (activeRootPkg != null && activeRootPkg != "com.android.systemui" && activeRootPkg != "android") {
                add(activeRootPkg)
            }
            add(pkg)
        }

        currentForegroundPackage = pkg
        if (pkg == "org.amnezia.awg" || pkg == "com.wireguard.android") {
            val found = extractVpnTunnelsFromScreen(pkg)
            if (found.isNotEmpty()) {
                FlowShortcutsApp.instance.repository.addDiscoveredTunnels(pkg, found)
            }
        }
        FlowShortcutsApp.instance.automationCoordinator.handleForegroundStateChanged(pkg, visibleApps)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    fun performSystemAction(actionKey: String): Boolean {
        val actionId = when (actionKey) {
            "HOME" -> GLOBAL_ACTION_HOME
            "BACK" -> GLOBAL_ACTION_BACK
            "RECENTS" -> GLOBAL_ACTION_RECENTS
            "NOTIFICATIONS" -> GLOBAL_ACTION_NOTIFICATIONS
            "QUICK_SETTINGS" -> GLOBAL_ACTION_QUICK_SETTINGS
            "LOCK_SCREEN" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                GLOBAL_ACTION_LOCK_SCREEN
            } else {
                return false
            }
            "SCREENSHOT" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                GLOBAL_ACTION_TAKE_SCREENSHOT
            } else {
                return false
            }
            else -> return false
        }
        return performGlobalAction(actionId)
    }

    fun findAndTapQuickTile(
        keywords: List<String>,
        onlyIfInactive: Boolean = true,
        onlyIfActive: Boolean = false
    ): TileTapOutcome {
        val normalized = keywords.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (normalized.isEmpty()) return TileTapOutcome.NOT_FOUND

        val windowRoots = runCatching { windows.mapNotNull { it.root } }.getOrDefault(emptyList())
        val allRoots = (windowRoots + listOfNotNull(rootInActiveWindow)).distinct()
        val systemRoots = allRoots.filter { it.packageName?.toString() == "com.android.systemui" }
            .ifEmpty { allRoots }

        val nodes = mutableListOf<AccessibilityNodeInfo>()
        systemRoots.forEach { collectNodes(it, nodes, 0) }

        for (kw in normalized) {
            val match = nodes.firstOrNull { node ->
                val txt = node.text?.toString()?.lowercase().orEmpty()
                val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
                txt.contains(kw) || desc.contains(kw)
            } ?: continue

            val clickable = findClickableAncestor(match) ?: continue
            val active = isTileNodeActive(clickable, match)
            if (onlyIfInactive && active) {
                return TileTapOutcome.ALREADY_ON
            }
            if (onlyIfActive && !active) {
                return TileTapOutcome.NOT_FOUND
            }
            if (clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return TileTapOutcome.CLICKED
            }
        }
        return TileTapOutcome.NOT_FOUND
    }

    private fun isTileNodeActive(clickable: AccessibilityNodeInfo, labelNode: AccessibilityNodeInfo): Boolean {
        if (clickable.isChecked || clickable.isSelected) return true
        val stateTexts = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                clickable.stateDescription?.toString()?.let { add(it) }
                labelNode.stateDescription?.toString()?.let { add(it) }
            }
            clickable.contentDescription?.toString()?.let { add(it) }
            labelNode.contentDescription?.toString()?.let { add(it) }
        }.joinToString(" ").lowercase()

        if (stateTexts.isBlank()) return false
        val negativeHints = listOf("off", "выкл", "отключ", "inactive", "disconnected", "не подключ")
        if (negativeHints.any { stateTexts.contains(it) }) return false
        val positiveHints = listOf("on", "вкл", "connected", "подключ", "active", "актив")
        return positiveHints.any { stateTexts.contains(it) }
    }

    fun clickButtonByKeywords(
        keywords: List<String>,
        targetPackage: String? = null,
        allowToggleFallback: Boolean = false
    ): Boolean {
        val root = rootInActiveWindow ?: return false
        if (targetPackage != null && root.packageName?.toString() != targetPackage) {
            return false
        }

        val normalizedKeywords = keywords.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val allNodes = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root, allNodes, 0)

        if (normalizedKeywords.isNotEmpty()) {
            for (kw in normalizedKeywords) {
                val match = allNodes.firstOrNull { node ->
                    val txt = node.text?.toString()?.lowercase().orEmpty()
                    val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
                    txt.contains(kw) || desc.contains(kw)
                }
                if (match != null && clickSelfOrParent(match)) {
                    return true
                }
            }
        }

        if (allowToggleFallback) {
            val viewIdHints = listOf("connect", "vpn", "power", "toggle", "switch", "fab", "start", "status")
            val idMatch = allNodes.firstOrNull { node ->
                val vid = node.viewIdResourceName?.lowercase().orEmpty()
                node.isClickable && node.isEnabled && viewIdHints.any { vid.contains(it) }
            }
            if (idMatch != null && clickSelfOrParent(idMatch)) {
                return true
            }

            val switchNode = allNodes.firstOrNull { node ->
                val cls = node.className?.toString().orEmpty()
                node.isEnabled && (
                    cls.contains("Switch") ||
                        cls.contains("ToggleButton") ||
                        cls.contains("FloatingActionButton")
                    )
            }
            if (switchNode != null && clickSelfOrParent(switchNode)) {
                return true
            }
        }

        return false
    }

    fun setSwitchChecked(desiredChecked: Boolean, rowKeywords: List<String> = emptyList()): Boolean {
        val windowRoots = runCatching { windows.mapNotNull { it.root } }.getOrDefault(emptyList())
        val allRoots = (listOfNotNull(rootInActiveWindow) + windowRoots).distinct()
        if (allRoots.isEmpty()) return false

        val normalizedKw = rowKeywords.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val allNodes = mutableListOf<AccessibilityNodeInfo>()
        allRoots.forEach { collectNodes(it, allNodes, 0) }

        val checkableSwitches = allNodes.filter { node ->
            val cls = node.className?.toString().orEmpty()
            node.isEnabled && node.isCheckable && (
                cls.contains("Switch") || cls.contains("ToggleButton") || cls.contains("CompoundButton")
                )
        }
        if (checkableSwitches.isEmpty()) return false

        val targetSwitch = if (normalizedKw.isNotEmpty()) {
            checkableSwitches.firstOrNull { sw ->
                val parent = sw.parent ?: return@firstOrNull false
                val rowNodes = mutableListOf<AccessibilityNodeInfo>()
                collectNodes(parent, rowNodes, 0)
                rowNodes.any { n ->
                    val t = n.text?.toString()?.lowercase().orEmpty()
                    val d = n.contentDescription?.toString()?.lowercase().orEmpty()
                    normalizedKw.any { kw -> t.contains(kw) || d.contains(kw) }
                }
            } ?: checkableSwitches.first()
        } else {
            checkableSwitches.first()
        }

        if (targetSwitch.isChecked == desiredChecked) return true
        return clickSelfOrParent(targetSwitch)
    }

    fun extractVpnTunnelsFromScreen(targetPackage: String): List<String> {
        val windowRoots = runCatching { windows.mapNotNull { it.root } }.getOrDefault(emptyList())
        val root = windowRoots.firstOrNull { it.packageName?.toString() == targetPackage }
            ?: rootInActiveWindow?.takeIf { it.packageName?.toString() == targetPackage }
            ?: return emptyList()

        val allNodes = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root, allNodes, 0)

        // Skip Settings / Advanced / Logs screens so preference rows are never saved as tunnel names
        val isSettingsOrInfoScreen = allNodes.any { node ->
            val low = node.text?.toString()?.trim()?.lowercase().orEmpty()
            low == "настройки" ||
                low == "settings" ||
                low == "дополнительно" ||
                low == "advanced" ||
                ShortcutRepository.SETTINGS_SCREEN_MARKERS.any { low.contains(it) }
        }
        if (isSettingsOrInfoScreen) return emptyList()

        val discovered = mutableListOf<String>()

        // Strategy 1: Find Switch/CheckBox rows (WireGuard & AmneziaWG tunnel items each have a Switch)
        val switches = allNodes.filter { node ->
            val cls = node.className?.toString().orEmpty()
            cls.contains("Switch") || cls.contains("ToggleButton") || cls.contains("CheckBox")
        }

        for (sw in switches) {
            var rowContainer: AccessibilityNodeInfo? = sw.parent
            var hops = 0
            while (rowContainer != null && hops < 3) {
                val cls = rowContainer.className?.toString().orEmpty()
                if (cls.contains("RecyclerView") || cls.contains("ListView")) {
                    rowContainer = null
                    break
                }
                val rowNodes = mutableListOf<AccessibilityNodeInfo>()
                collectNodes(rowContainer, rowNodes, 0)
                val switchCount = rowNodes.count {
                    val c = it.className?.toString().orEmpty()
                    c.contains("Switch") || c.contains("ToggleButton") || c.contains("CheckBox")
                }
                if (switchCount == 1) {
                    val candidate = rowNodes.firstOrNull { n ->
                        n.className?.toString()?.contains("TextView") == true &&
                            !n.text.isNullOrBlank() &&
                            ShortcutRepository.isValidVpnTunnelName(n.text.toString())
                    }?.text?.toString()?.trim()
                    if (!candidate.isNullOrEmpty()) {
                        discovered.add(candidate)
                        break
                    }
                }
                rowContainer = rowContainer.parent
                hops++
            }
        }

        // Strategy 2: Fallback to RecyclerView / ListView direct items
        if (discovered.isEmpty()) {
            val listNode = allNodes.firstOrNull { node ->
                val cls = node.className?.toString().orEmpty()
                cls.contains("RecyclerView") || cls.contains("ListView")
            }
            if (listNode != null) {
                for (i in 0 until listNode.childCount) {
                    val row = listNode.getChild(i) ?: continue
                    val rowNodes = mutableListOf<AccessibilityNodeInfo>()
                    collectNodes(row, rowNodes, 0)
                    val candidate = rowNodes.firstOrNull { n ->
                        n.className?.toString()?.contains("TextView") == true &&
                            !n.text.isNullOrBlank() &&
                            ShortcutRepository.isValidVpnTunnelName(n.text.toString())
                    }?.text?.toString()?.trim()
                    if (!candidate.isNullOrEmpty()) {
                        discovered.add(candidate)
                    }
                }
            }
        }

        return discovered.distinct()
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo,
        out: MutableList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (depth > 32) return
        out.add(node)
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectNodes(child, out, depth + 1)
        }
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var hops = 0
        while (current != null && hops < 6) {
            if (current.isClickable && current.isEnabled) {
                return current
            }
            current = current.parent
            hops++
        }
        return null
    }

    private fun clickSelfOrParent(node: AccessibilityNodeInfo): Boolean {
        return findClickableAncestor(node)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }

    companion object {
        @Volatile
        var instance: AppMonitorAccessibilityService? = null
            private set

        @Volatile
        var currentForegroundPackage: String = ""
            private set
    }
}
