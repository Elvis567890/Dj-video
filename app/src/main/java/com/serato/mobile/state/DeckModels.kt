package com.serato.mobile.state

enum class PadMode(val label: String) {
    HOT_CUE("HOT CUE"),
    AUTO_LOOP("LOOP"),
    BEAT_JUMP("JUMP"),
    CUE_BANK_B("CUES 5-8")
}

enum class FxTarget(val label: String) {
    DECK_1("D1"),
    DECK_2("D2"),
    BOTH("MASTER")
}

enum class VideoFxMode(val label: String) {
    NONE("VFX OFF"),
    STROBE("STROBE"),
    MIRROR("MIRROR"),
    ZOOM_PULSE("ZOOM")
}

data class DiagnosticEvent(
    val timestampMs: Long,
    val source: String,
    val message: String,
    val isError: Boolean = false
)
