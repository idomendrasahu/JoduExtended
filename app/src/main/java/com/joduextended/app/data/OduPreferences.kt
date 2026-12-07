package com.joduextended.app.data

import android.content.Context
import com.joduextended.app.ops.WidgetId

enum class OnyxThemeMode(val label: String) {
    SYSTEM("Auto System"),
    WRT_NAVY("WrtPulse Navy"),
    WRT_TEAL("Emerald Terminal"),
    AMOLED_ONYX("AMOLED Black"),
    CYBER_AMBER("RF Amber Night"),
    SLATE_LIGHT("Slate Light"),
}

class OduPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("joduextended_prefs_v1", Context.MODE_PRIVATE)

    fun loadVisibleWidgets(): Set<WidgetId> {
        val raw = prefs.getString(KEY_WIDGETS, null) ?: return defaultVisibleWidgets()
        if (raw == "NONE") return emptySet()
        val keys = raw.split(',').toSet()
        return WidgetId.entries.filter { it.key in keys }.toSet()
    }

    fun saveVisibleWidgets(widgets: Set<WidgetId>) {
        val serialized = if (widgets.isEmpty()) "NONE" else widgets.joinToString(",") { it.key }
        prefs.edit().putString(KEY_WIDGETS, serialized).apply()
    }

    fun loadWidgetOrder(): List<WidgetId> {
        val raw = prefs.getString(KEY_WIDGET_ORDER, null) ?: return WidgetId.entries.toList()
        val byKey = WidgetId.entries.associateBy { it.key }
        val parsed = raw.split(',').mapNotNull { byKey[it] }.distinct().toMutableList()
        // Append any newly added widgets not yet present in saved order
        WidgetId.entries.forEach { w ->
            if (w !in parsed) parsed.add(w)
        }
        return parsed
    }

    fun saveWidgetOrder(order: List<WidgetId>) {
        val serialized = order.joinToString(",") { it.key }
        prefs.edit().putString(KEY_WIDGET_ORDER, serialized).apply()
    }

    fun resetWidgets(): Pair<Set<WidgetId>, List<WidgetId>> {
        val defaults = defaultVisibleWidgets()
        val defaultOrder = WidgetId.entries.toList()
        prefs.edit()
            .remove(KEY_WIDGETS)
            .remove(KEY_WIDGET_ORDER)
            .putBoolean(KEY_DISCOVER_DISMISSED, false)
            .apply()
        return defaults to defaultOrder
    }

    fun isDiscoverDismissed(): Boolean = prefs.getBoolean(KEY_DISCOVER_DISMISSED, false)

    fun setDiscoverDismissed(dismissed: Boolean) {
        prefs.edit().putBoolean(KEY_DISCOVER_DISMISSED, dismissed).apply()
    }

    fun loadThemeMode(): OnyxThemeMode {
        val name = prefs.getString(KEY_THEME_MODE, OnyxThemeMode.SYSTEM.name)
        return runCatching { OnyxThemeMode.valueOf(name ?: OnyxThemeMode.SYSTEM.name) }
            .getOrDefault(OnyxThemeMode.SYSTEM)
    }

    fun saveThemeMode(mode: OnyxThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    companion object {
        private const val KEY_WIDGETS = "visible_widgets"
        private const val KEY_WIDGET_ORDER = "widget_order"
        private const val KEY_DISCOVER_DISMISSED = "discover_dismissed"
        private const val KEY_THEME_MODE = "theme_mode"

        fun defaultVisibleWidgets(): Set<WidgetId> =
            WidgetId.entries.filter { it.defaultVisible }.toSet()
    }
}
