package top.xing2387.mihotier.core.storage

import android.content.Context
import android.content.SharedPreferences
import java.io.File

class AndroidSharedPreferencesStore(private val prefs: SharedPreferences) : KeyValueStore {
    override fun getBoolean(key: String, defValue: Boolean): Boolean = prefs.getBoolean(key, defValue)

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    override fun getString(key: String, defValue: String?): String? = prefs.getString(key, defValue)

    override fun putString(key: String, value: String?) {
        prefs.edit().putString(key, value).apply()
    }

    override fun getLong(key: String, defValue: Long): Long = prefs.getLong(key, defValue)

    override fun putLong(key: String, value: Long) {
        prefs.edit().putLong(key, value).apply()
    }

    override fun getInt(key: String, defValue: Int): Int = prefs.getInt(key, defValue)

    override fun putInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    override fun getStringSet(key: String, defValues: Set<String>): Set<String> {
        return prefs.getStringSet(key, defValues)?.toSet() ?: defValues
    }

    override fun putStringSet(key: String, values: Set<String>) {
        prefs.edit().putStringSet(key, values).apply()
    }
}

class AndroidStorageProvider(context: Context) : StorageProvider {
    private val appContext = context.applicationContext

    override fun getStore(name: String): KeyValueStore {
        val prefs = appContext.getSharedPreferences(name, Context.MODE_PRIVATE)
        return AndroidSharedPreferencesStore(prefs)
    }

    override fun getFilesDir(): File = appContext.filesDir
}
