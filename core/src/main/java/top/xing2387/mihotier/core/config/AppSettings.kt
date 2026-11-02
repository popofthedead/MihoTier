package top.xing2387.mihotier.core.config

import android.app.ActivityManager
import android.content.Context
import top.xing2387.mihotier.core.storage.AndroidStorageProvider
import top.xing2387.mihotier.core.storage.KeyValueStore
import top.xing2387.mihotier.core.storage.PlatformStorage

typealias BandwidthFormatter = top.xing2387.mihotier.core.model.BandwidthFormatter

object AppSettingsRepository {
    private const val PREFS_NAME = "clash_app_settings"
    private const val KEY_SHOW_SPEED_NOTIFICATION = "show_speed_notification"
    private const val KEY_EXCLUDE_FROM_RECENTS = "exclude_from_recents"

    private fun getStore(context: Context? = null): KeyValueStore {
        if (context != null && !PlatformStorage.isInitialized()) {
            PlatformStorage.init(AndroidStorageProvider(context))
        }
        return PlatformStorage.getStore(PREFS_NAME)
    }

    fun isShowSpeedNotification(context: Context? = null): Boolean {
        return getStore(context).getBoolean(KEY_SHOW_SPEED_NOTIFICATION, true)
    }

    fun setShowSpeedNotification(context: Context? = null, show: Boolean) {
        getStore(context).putBoolean(KEY_SHOW_SPEED_NOTIFICATION, show)
    }

    fun isExcludeFromRecents(context: Context? = null): Boolean {
        return getStore(context).getBoolean(KEY_EXCLUDE_FROM_RECENTS, false)
    }

    fun setExcludeFromRecents(context: Context? = null, exclude: Boolean) {
        getStore(context).putBoolean(KEY_EXCLUDE_FROM_RECENTS, exclude)
        if (context != null) {
            applyExcludeFromRecents(context, exclude)
        }
    }

    fun applyExcludeFromRecents(context: Context, exclude: Boolean = isExcludeFromRecents(context)) {
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.appTasks?.forEach { task ->
                task.setExcludeFromRecents(exclude)
            }
        } catch (_: Exception) {}
    }
}
