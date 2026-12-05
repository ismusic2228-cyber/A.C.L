package com.flowshortcuts.app.engine

import com.flowshortcuts.app.domain.model.BatteryComparison
import com.flowshortcuts.app.domain.model.ExtraCondition
import com.flowshortcuts.app.domain.model.VolumeStream

data class SystemSnapshot(
    val batteryPct: Int,
    val isCharging: Boolean,
    val currentHour: Int,
    val currentMinute: Int,
    val wifiConnected: Boolean,
    val wifiSsid: String,
    val dndEnabled: Boolean,
    val mediaVolumePct: Int,
    val ringVolumePct: Int,
    val alarmVolumePct: Int,
    val notificationVolumePct: Int,
    val foregroundApp: String = ""
) {
    fun volumeFor(stream: VolumeStream): Int = when (stream) {
        VolumeStream.MEDIA -> mediaVolumePct
        VolumeStream.RING -> ringVolumePct
        VolumeStream.ALARM -> alarmVolumePct
        VolumeStream.NOTIFICATION -> notificationVolumePct
    }
}

object ExtraConditionEvaluator {

    fun matchesAll(conditions: List<ExtraCondition>, snapshot: SystemSnapshot): Boolean {
        return conditions.all { matches(it, snapshot) }
    }

    fun matchesRuleConditions(
        extraConditions: List<ExtraCondition>,
        exceptConditions: List<ExtraCondition>,
        snapshot: SystemSnapshot
    ): Boolean {
        return extraConditions.all { matches(it, snapshot) } &&
            exceptConditions.none { matches(it, snapshot) }
    }

    fun matches(condition: ExtraCondition, snapshot: SystemSnapshot): Boolean {
        return when (condition) {
            is ExtraCondition.BatteryRange ->
                snapshot.batteryPct in condition.minPct..condition.maxPct

            is ExtraCondition.ChargingState ->
                snapshot.isCharging == condition.isCharging

            is ExtraCondition.TimeWindow ->
                isWithinTimeWindow(
                    hour = snapshot.currentHour,
                    minute = snapshot.currentMinute,
                    startHour = condition.startHour,
                    startMinute = condition.startMinute,
                    endHour = condition.endHour,
                    endMinute = condition.endMinute
                )

            is ExtraCondition.WifiRequired -> {
                if (snapshot.wifiConnected != condition.connected) return false
                if (!condition.connected || condition.ssidFilter.isBlank()) return true
                snapshot.wifiSsid.contains(condition.ssidFilter, ignoreCase = true)
            }

            is ExtraCondition.DndRequired ->
                snapshot.dndEnabled == condition.enabled

            is ExtraCondition.VolumeRange ->
                snapshot.volumeFor(condition.stream) in condition.minPct..condition.maxPct

            is ExtraCondition.ForegroundApp ->
                condition.packageName.isNotBlank() && snapshot.foregroundApp == condition.packageName
        }
    }

    fun matchesBatteryTrigger(
        levelPct: Int,
        threshold: Int,
        maxThreshold: Int,
        comparison: BatteryComparison
    ): Boolean = when (comparison) {
        BatteryComparison.BELOW_OR_EQUAL -> levelPct <= threshold
        BatteryComparison.ABOVE_OR_EQUAL -> levelPct >= threshold
        BatteryComparison.IN_RANGE -> levelPct in minOf(threshold, maxThreshold)..maxOf(threshold, maxThreshold)
    }

    fun isWithinTimeWindow(
        hour: Int,
        minute: Int,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ): Boolean {
        val now = hour * 60 + minute
        val start = startHour * 60 + startMinute
        val end = endHour * 60 + endMinute
        return if (start <= end) {
            now in start..end
        } else {
            // Overnight window e.g. 22:00 .. 07:00
            now >= start || now <= end
        }
    }
}
