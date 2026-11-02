package top.xing2387.mihotier.core.storage

/**
 * Key-value storage abstraction replacing direct SharedPreferences dependency.
 */
interface KeyValueStore {
    fun getBoolean(key: String, defValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getString(key: String, defValue: String?): String?
    fun putString(key: String, value: String?)
    fun getLong(key: String, defValue: Long): Long
    fun putLong(key: String, value: Long)
    fun getInt(key: String, defValue: Int): Int
    fun putInt(key: String, value: Int)
    fun getStringSet(key: String, defValues: Set<String>): Set<String>
    fun putStringSet(key: String, values: Set<String>)
}
