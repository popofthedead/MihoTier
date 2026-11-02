package top.xing2387.mihotier.core.storage

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Properties

class FileKeyValueStore(private val file: File) : KeyValueStore {
    private val props = Properties()
    private val lock = Any()

    init {
        load()
    }

    private fun load() {
        synchronized(lock) {
            if (file.exists()) {
                try {
                    FileInputStream(file).use { props.load(it) }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private fun persist() {
        synchronized(lock) {
            try {
                file.parentFile?.mkdirs()
                FileOutputStream(file).use { props.store(it, null) }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun getBoolean(key: String, defValue: Boolean): Boolean {
        synchronized(lock) {
            return props.getProperty(key)?.toBooleanStrictOrNull() ?: defValue
        }
    }

    override fun putBoolean(key: String, value: Boolean) {
        synchronized(lock) {
            props.setProperty(key, value.toString())
            persist()
        }
    }

    override fun getString(key: String, defValue: String?): String? {
        synchronized(lock) {
            return props.getProperty(key) ?: defValue
        }
    }

    override fun putString(key: String, value: String?) {
        synchronized(lock) {
            if (value == null) {
                props.remove(key)
            } else {
                props.setProperty(key, value)
            }
            persist()
        }
    }

    override fun getLong(key: String, defValue: Long): Long {
        synchronized(lock) {
            return props.getProperty(key)?.toLongOrNull() ?: defValue
        }
    }

    override fun putLong(key: String, value: Long) {
        synchronized(lock) {
            props.setProperty(key, value.toString())
            persist()
        }
    }

    override fun getInt(key: String, defValue: Int): Int {
        synchronized(lock) {
            return props.getProperty(key)?.toIntOrNull() ?: defValue
        }
    }

    override fun putInt(key: String, value: Int) {
        synchronized(lock) {
            props.setProperty(key, value.toString())
            persist()
        }
    }

    override fun getStringSet(key: String, defValues: Set<String>): Set<String> {
        synchronized(lock) {
            val raw = props.getProperty(key) ?: return defValues
            if (raw.isEmpty()) return emptySet()
            return raw.split("\u001f").toSet()
        }
    }

    override fun putStringSet(key: String, values: Set<String>) {
        synchronized(lock) {
            props.setProperty(key, values.joinToString("\u001f"))
            persist()
        }
    }
}

class DesktopStorageProvider(private val baseDir: File = File(System.getProperty("user.home"), ".mihotier")) : StorageProvider {
    override fun getStore(name: String): KeyValueStore {
        val file = File(baseDir, "preferences/$name.properties")
        return FileKeyValueStore(file)
    }

    override fun getFilesDir(): File {
        val dir = File(baseDir, "data")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }
}
