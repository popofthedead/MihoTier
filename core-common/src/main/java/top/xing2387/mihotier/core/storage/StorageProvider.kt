package top.xing2387.mihotier.core.storage

import java.io.File

/**
 * Storage provider interface supplying KeyValueStore instances and a files directory.
 */
interface StorageProvider {
    fun getStore(name: String): KeyValueStore
    fun getFilesDir(): File
}
