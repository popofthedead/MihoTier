package top.xing2387.mihotier.core.storage

import java.io.File

/**
 * Global singleton entry for storage access across Android and Desktop platforms.
 */
object PlatformStorage {
    @Volatile
    private var provider: StorageProvider? = null

    fun init(storageProvider: StorageProvider) {
        provider = storageProvider
    }

    fun isInitialized(): Boolean = provider != null

    fun getStore(name: String): KeyValueStore {
        return provider?.getStore(name)
            ?: throw IllegalStateException("PlatformStorage has not been initialized. Please call PlatformStorage.init(...) on startup.")
    }

    fun getFilesDir(): File {
        return provider?.getFilesDir()
            ?: throw IllegalStateException("PlatformStorage has not been initialized. Please call PlatformStorage.init(...) on startup.")
    }
}
