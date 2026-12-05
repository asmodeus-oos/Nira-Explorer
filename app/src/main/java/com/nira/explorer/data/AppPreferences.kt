package com.nira.explorer.data

import android.content.Context
import android.content.res.Configuration
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences("nira_settings", Context.MODE_PRIVATE)

    /**
     * Follows the system dark theme until the user explicitly toggles the in-app theme,
     * after which their choice is persisted.
     */
    var darkTheme: Boolean
        get() = if (prefs.contains(KEY_DARK)) prefs.getBoolean(KEY_DARK, false) else systemDark()
        set(value) = prefs.edit().putBoolean(KEY_DARK, value).apply()

    private fun systemDark(): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    var dynamicColor: Boolean
        get() = prefs.getBoolean(KEY_DYNAMIC, false)
        set(value) = prefs.edit().putBoolean(KEY_DYNAMIC, value).apply()

    var splitRatio: Float
        get() = prefs.getFloat(KEY_SPLIT, 0.5f).coerceIn(0.3f, 0.7f)
        set(value) = prefs.edit().putFloat(KEY_SPLIT, value).apply()

    var lastPaneZero: String?
        get() = prefs.getString(KEY_PANE_ZERO, null)
        set(value) = prefs.edit().putString(KEY_PANE_ZERO, value).apply()

    var lastPaneOne: String?
        get() = prefs.getString(KEY_PANE_ONE, null)
        set(value) = prefs.edit().putString(KEY_PANE_ONE, value).apply()

    var gridMode: Boolean
        get() = prefs.getBoolean(KEY_GRID, false)
        set(value) = prefs.edit().putBoolean(KEY_GRID, value).apply()

    var dualPane: Boolean
        get() = prefs.getBoolean(KEY_DUAL_PANE, true)
        set(value) = prefs.edit().putBoolean(KEY_DUAL_PANE, value).apply()

    var showActionBar: Boolean
        get() = prefs.getBoolean(KEY_ACTION_BAR, true)
        set(value) = prefs.edit().putBoolean(KEY_ACTION_BAR, value).apply()

    var drawerEnabled: Boolean
        get() = prefs.getBoolean(KEY_DRAWER_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_DRAWER_ENABLED, value).apply()

    var menuButtonEnabled: Boolean
        get() = prefs.getBoolean(KEY_MENU_BUTTON, false)
        set(value) = prefs.edit().putBoolean(KEY_MENU_BUTTON, value).apply()

    var showHidden: Boolean
        get() = prefs.getBoolean(KEY_SHOW_HIDDEN, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_HIDDEN, value).apply()

    var recycleBinEnabled: Boolean
        get() = prefs.getBoolean(KEY_RECYCLE_BIN, true)
        set(value) = prefs.edit().putBoolean(KEY_RECYCLE_BIN, value).apply()

    var rootEnabled: Boolean
        get() = prefs.getBoolean(KEY_ROOT_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ROOT_ENABLED, value).apply()

    var safTreeUris: Set<String>
        get() = prefs.getStringSet(KEY_SAF_TREES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_SAF_TREES, value).apply()

    var appLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_APP_LOCK, false)
        set(value) = prefs.edit().putBoolean(KEY_APP_LOCK, value).apply()

    var lockedFolders: Set<String>
        get() = prefs.getStringSet(KEY_LOCKED_FOLDERS, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_LOCKED_FOLDERS, value).apply()

    var recyclePurgeDays: Int
        get() = prefs.getInt(KEY_RECYCLE_PURGE, 30)
        set(value) = prefs.edit().putInt(KEY_RECYCLE_PURGE, value).apply()

    /**
     * The folder PIN is stored as a salted PBKDF2 hash. Legacy plaintext values
     * (written by older versions) are migrated on first use.
     */
    fun hasFolderPin(): Boolean {
        migrateLegacyPin()
        return folderPinHash.isNotEmpty()
    }

    fun setFolderPin(pin: String) {
        val trimmed = pin.trim()
        prefs.edit()
            .putString(KEY_FOLDER_PIN_HASH, if (trimmed.isEmpty()) "" else PinHasher.hash(trimmed))
            .remove(KEY_FOLDER_PIN)
            .apply()
    }

    fun verifyFolderPin(pin: String): Boolean {
        migrateLegacyPin()
        val stored = folderPinHash
        return stored.isNotEmpty() && PinHasher.verify(pin, stored)
    }

    private var folderPinHash: String
        get() = prefs.getString(KEY_FOLDER_PIN_HASH, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FOLDER_PIN_HASH, value).apply()

    private fun migrateLegacyPin() {
        val legacy = prefs.getString(KEY_FOLDER_PIN, "") ?: ""
        if (legacy.isEmpty()) return
        prefs.edit()
            .putString(KEY_FOLDER_PIN_HASH, PinHasher.hash(legacy))
            .remove(KEY_FOLDER_PIN)
            .apply()
    }

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATIONS, value).apply()

    var defaultGridView: Boolean
        get() = prefs.getBoolean(KEY_DEFAULT_GRID, false)
        set(value) = prefs.edit().putBoolean(KEY_DEFAULT_GRID, value).apply()

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS, value).apply()

    var springMotionEnabled: Boolean
        get() = prefs.getBoolean(KEY_SPRING_MOTION, true)
        set(value) = prefs.edit().putBoolean(KEY_SPRING_MOTION, value).apply()

    var defaultStartPath: String?
        get() = prefs.getString(KEY_DEFAULT_START, null)
        set(value) = prefs.edit().putString(KEY_DEFAULT_START, value).apply()

    var iconPack: String
        get() = prefs.getString(KEY_ICON_PACK, "coolicons") ?: "coolicons"
        set(value) = prefs.edit().putString(KEY_ICON_PACK, value).apply()

    var storageIndexed: Boolean
        get() = prefs.getBoolean(KEY_STORAGE_INDEXED, false)
        set(value) = prefs.edit().putBoolean(KEY_STORAGE_INDEXED, value).apply()

    var indexStorageEnabled: Boolean
        get() = prefs.getBoolean(KEY_INDEX_STORAGE_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_INDEX_STORAGE_ENABLED, value).apply()

    private companion object {
        const val KEY_DARK = "dark_theme"
        const val KEY_DYNAMIC = "dynamic_color"
        const val KEY_SPLIT = "split_ratio"
        const val KEY_PANE_ZERO = "pane_zero"
        const val KEY_PANE_ONE = "pane_one"
        const val KEY_GRID = "grid_mode"
        const val KEY_DUAL_PANE = "dual_pane"
        const val KEY_ACTION_BAR = "show_action_bar"
        const val KEY_DRAWER_ENABLED = "drawer_enabled"
        const val KEY_MENU_BUTTON = "menu_button_enabled"
        const val KEY_SHOW_HIDDEN = "show_hidden"
        const val KEY_RECYCLE_BIN = "recycle_bin_enabled"
        const val KEY_ROOT_ENABLED = "root_enabled"
        const val KEY_SAF_TREES = "saf_trees"
        const val KEY_APP_LOCK = "app_lock"
        const val KEY_LOCKED_FOLDERS = "locked_folders"
        const val KEY_RECYCLE_PURGE = "recycle_purge_days"
        const val KEY_FOLDER_PIN = "folder_pin"
        const val KEY_FOLDER_PIN_HASH = "folder_pin_hash"
        const val KEY_NOTIFICATIONS = "notifications_enabled"
        const val KEY_DEFAULT_GRID = "default_grid_view"
        const val KEY_HAPTICS = "haptics_enabled"
        const val KEY_SPRING_MOTION = "spring_motion_enabled_v2"
        const val KEY_DEFAULT_START = "default_start_path"
        const val KEY_ICON_PACK = "icon_pack"
        const val KEY_STORAGE_INDEXED = "storage_indexed"
        const val KEY_INDEX_STORAGE_ENABLED = "index_storage_enabled"
    }
}
