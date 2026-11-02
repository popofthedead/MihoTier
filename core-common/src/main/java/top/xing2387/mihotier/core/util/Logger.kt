package top.xing2387.mihotier.core.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LogLevel {
    DEBUG, INFO, WARN, ERROR
}

data class LogEntry(
    val level: LogLevel,
    val tag: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Common logging abstraction replacing android.util.Log.
 */
object Logger {
    private const val MAX_LOGS = 1000
    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    private fun addLog(level: LogLevel, tag: String, msg: String) {
        val entry = LogEntry(level, tag, msg)
        val current = _logs.value
        if (current.size >= MAX_LOGS) {
            _logs.value = current.drop(current.size - MAX_LOGS + 1) + entry
        } else {
            _logs.value = current + entry
        }
    }

    fun clear() {
        _logs.value = emptyList()
    }

    fun d(tag: String, msg: String) {
        println("DEBUG [$tag] $msg")
        addLog(LogLevel.DEBUG, tag, msg)
    }

    fun i(tag: String, msg: String) {
        println("INFO [$tag] $msg")
        addLog(LogLevel.INFO, tag, msg)
    }

    fun w(tag: String, msg: String, tr: Throwable? = null) {
        println("WARN [$tag] $msg")
        tr?.printStackTrace()
        addLog(LogLevel.WARN, tag, msg)
    }

    fun e(tag: String, msg: String, tr: Throwable? = null) {
        System.err.println("ERROR [$tag] $msg")
        tr?.printStackTrace()
        addLog(LogLevel.ERROR, tag, msg + if (tr != null) " (${tr.message})" else "")
    }
}
