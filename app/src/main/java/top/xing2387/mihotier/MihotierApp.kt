package top.xing2387.mihotier

import android.app.Application
import top.xing2387.mihotier.core.storage.AndroidStorageProvider
import top.xing2387.mihotier.core.storage.PlatformStorage

class MihotierApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PlatformStorage.init(AndroidStorageProvider(this))
    }
}
