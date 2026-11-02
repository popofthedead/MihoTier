package top.xing2387.mihotier.core.config

import top.xing2387.mihotier.core.storage.KeyValueStore
import top.xing2387.mihotier.core.storage.PlatformStorage

typealias BandwidthFormatter = top.xing2387.mihotier.core.model.BandwidthFormatter

object AppSettingsRepository {
    private const val PREFS_NAME = "clash_app_settings"
    private const val KEY_SHOW_SPEED_NOTIFICATION = "show_speed_notification"
    private const val KEY_EXCLUDE_FROM_RECENTS = "exclude_from_recents"

    private fun getStore(): KeyValueStore {
        return PlatformStorage.getStore(PREFS_NAME)
    }

    fun isShowSpeedNotification(): Boolean {
        return getStore().getBoolean(KEY_SHOW_SPEED_NOTIFICATION, true)
    }

    fun setShowSpeedNotification(show: Boolean) {
        getStore().putBoolean(KEY_SHOW_SPEED_NOTIFICATION, show)
    }

    fun isExcludeFromRecents(): Boolean {
        return getStore().getBoolean(KEY_EXCLUDE_FROM_RECENTS, false)
    }

    fun setExcludeFromRecents(exclude: Boolean) {
        getStore().putBoolean(KEY_EXCLUDE_FROM_RECENTS, exclude)
    }
}
