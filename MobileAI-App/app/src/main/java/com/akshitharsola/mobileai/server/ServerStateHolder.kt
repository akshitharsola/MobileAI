package com.akshitharsola.mobileai.server

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ServerStateHolder {
    private const val MAX_LOG_LINES = 500

    private val logLock = Any()
    private val ringBuffer = ArrayDeque<String>(MAX_LOG_LINES)

    private val _status = MutableStateFlow(ServerStatus.STOPPED)
    val status: StateFlow<ServerStatus> = _status.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _activeConfig = MutableStateFlow<ServerConfig?>(null)
    val activeConfig: StateFlow<ServerConfig?> = _activeConfig.asStateFlow()

    fun appendLog(line: String) {
        synchronized(logLock) {
            if (ringBuffer.size >= MAX_LOG_LINES) {
                ringBuffer.removeFirst()
            }
            ringBuffer.addLast(line)
            _logs.value = ringBuffer.toList()
        }
    }

    fun clearLogs() {
        synchronized(logLock) {
            ringBuffer.clear()
            _logs.value = emptyList()
        }
    }

    fun setStatus(newStatus: ServerStatus, error: String? = null) {
        _status.value = newStatus
        _errorMessage.value = error
    }

    fun setActiveConfig(config: ServerConfig?) {
        _activeConfig.value = config
    }
}
