package com.lifeassistance.feature.dailybriefing

import java.time.LocalTime

internal enum class BriefingEdition(val label: String) {
    MORNING("早报更新时间"),
    EVENING("晚报更新时间");

    // 与 Mac 端调度器使用同一版次分界。
    fun validationError(time: LocalTime): String? = when {
        this == MORNING && time.hour >= 16 -> "早报请选择 00:00–15:59"
        this == EVENING && time.hour < 16 -> "晚报请选择 16:00–23:59"
        else -> null
    }
}

internal fun isBriefingOrigin(url: String): Boolean {
    val uri = webUri(url) ?: return false
    return uri.scheme == "https" && uri.rawAuthority.equals(briefingHost, ignoreCase = true)
}

internal data class BriefingTimeRequest(val edition: BriefingEdition, val initialTime: LocalTime)

private val clockTime = Regex("""(?:[01]\d|2[0-3]):[0-5]\d""")

internal fun briefingTimeRequest(message: String, value: String?): BriefingTimeRequest? {
    val edition = when (message) {
        "briefing:pushTime1" -> BriefingEdition.MORNING
        "briefing:pushTime2" -> BriefingEdition.EVENING
        else -> return null
    }
    if (value == null || !clockTime.matches(value)) return null
    return BriefingTimeRequest(edition, LocalTime.parse(value))
}
