package com.serato.mobile.state

import androidx.compose.runtime.mutableStateListOf

object DiagnosticLog {
    val entries = mutableStateListOf<DiagnosticEvent>()

    fun log(source: String, message: String, isError: Boolean = false) {
        entries.add(
            0,
            DiagnosticEvent(
                timestampMs = System.currentTimeMillis(),
                source = source,
                message = message,
                isError = isError
            )
        )
        if (entries.size > 120) {
            entries.removeRange(120, entries.size)
        }
    }

    fun clear() {
        entries.clear()
    }
}
