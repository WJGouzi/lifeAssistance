package com.lifeassistance.feature.dailybriefing

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

internal val briefingZone: ZoneId = ZoneId.of("Asia/Shanghai")
internal const val firstCheckMs = 3 * 60_000L
internal const val checkWindowMs = 45 * 60_000L
internal val archiveName = Regex("""\d{4}-\d\d-\d\d_(?:[01]\d|2[0-3])[0-5]\d\.html""")
internal val testDirectory = Regex("test-[0-9a-f]{32}")

internal data class BriefingSlot(val edition: BriefingEdition, val start: Long) {
    val date: LocalDate get() = Instant.ofEpochMilli(start).atZone(briefingZone).toLocalDate()
    val key: String get() = edition.name.lowercase()
    fun expired(now: Long) = now >= start + checkWindowMs
    fun tomorrow() = copy(start = Instant.ofEpochMilli(start).atZone(briefingZone).plusDays(1).toInstant().toEpochMilli())
}

internal fun briefingSlots(settings: String, now: Long): List<BriefingSlot> {
    val times = Json.parseToJsonElement(settings).jsonObject.getValue("times").jsonArray
    require(times.size == 2)
    val date = Instant.ofEpochMilli(now).atZone(briefingZone).toLocalDate()
    return BriefingEdition.entries.mapIndexed { i, edition ->
        val time = LocalTime.parse(times[i].jsonPrimitive.content)
        require(time.second == 0 && time.nano == 0 && edition.validationError(time) == null)
        val slot = BriefingSlot(edition, date.atTime(time).atZone(briefingZone).toInstant().toEpochMilli())
        val yesterday = slot.copy(start = date.minusDays(1).atTime(time).atZone(briefingZone).toInstant().toEpochMilli())
        when {
            !yesterday.expired(now) -> yesterday
            slot.expired(now) -> slot.tomorrow()
            else -> slot
        }
    }
}

internal sealed interface Publication {
    data object Pending : Publication
    data object Skipped : Publication
    data class Ready(val issue: Int, val file: String, val assembled: Long, val published: Long) : Publication
}

// 只接受当前计划的已验证归档。服务端不提供任意跳转网址。
internal fun BriefingSlot.publication(body: String, now: Long): Publication {
    if (expired(now) || now < start) return Publication.Skipped
    val record = Json.parseToJsonElement(body).jsonObject[key] as? JsonObject ?: return Publication.Pending
    if (record["date"]?.jsonPrimitive?.content != date.toString() ||
        record["scheduledAt"]?.jsonPrimitive?.longOrNull != start) return Publication.Pending
    if (record["skipped"]?.jsonPrimitive?.booleanOrNull == true) return Publication.Skipped
    val issue = record["issue"]?.jsonPrimitive?.intOrNull ?: return Publication.Pending
    val file = record["file"]?.jsonPrimitive?.content ?: return Publication.Pending
    val assembled = record["assembledAt"]?.jsonPrimitive?.longOrNull ?: return Publication.Pending
    val published = record["publishedAt"]?.jsonPrimitive?.longOrNull ?: return Publication.Pending
    if (issue <= 0 || !archiveName.matches(file) || !file.startsWith(date.toString() + "_") ||
        assembled < start || published < assembled || published > now + 60_000) return Publication.Pending
    return Publication.Ready(issue, file, assembled, published)
}
