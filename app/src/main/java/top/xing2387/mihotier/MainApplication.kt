package top.xing2387.mihotier

import android.app.Application
import top.xing2387.mihotier.core.Diagnostics

/** Application entry: installs diagnostic-only crash collection. */
class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Diagnostics.recordCrash(throwable, "thread=${thread.name}")
            // Preserve default behaviour (system crash dialog / process death).
            previous?.uncaughtException(thread, throwable)
        }
        Diagnostics.log("APP", "Application created; crash handler installed")
    }
}
