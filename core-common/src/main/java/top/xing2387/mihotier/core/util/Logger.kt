package top.xing2387.mihotier.core.util

/**
 * Common logging abstraction replacing android.util.Log.
 */
object Logger {
    fun d(tag: String, msg: String) {
        println("DEBUG [$tag] $msg")
    }

    fun i(tag: String, msg: String) {
        println("INFO [$tag] $msg")
    }

    fun w(tag: String, msg: String, tr: Throwable? = null) {
        println("WARN [$tag] $msg")
        tr?.printStackTrace()
    }

    fun e(tag: String, msg: String, tr: Throwable? = null) {
        System.err.println("ERROR [$tag] $msg")
        tr?.printStackTrace()
    }
}
