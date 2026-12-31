package com.lifeassistance.feature.dailybriefing

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lifeassistance.core.toolapi.observeLocalDay
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

private val Context.briefingDataStore by preferencesDataStore(name = "daily_briefing")
// 旧版只记录打开日期，无法说明用户读过早报还是晚报。
private val latestKey = stringPreferencesKey("latest_issue")
private val openedKey = stringPreferencesKey("opened_issue")
// 最新一期的计划推送时刻，首页入口用它提示待阅简报。旧版本没有该字段。
private val latestAtKey = longPreferencesKey("latest_scheduled_at")
private val clock = DateTimeFormatter.ofPattern("HH:mm")
private val monthDay = DateTimeFormatter.ofPattern("M月d日")

internal data class BriefingIssue(val date: LocalDate, val edition: BriefingEdition, val issue: Int) :
    Comparable<BriefingIssue> {
    val key get() = "$date#$issue#${edition.name.lowercase()}"

    override fun compareTo(other: BriefingIssue) =
        compareValuesBy(this, other, { it.date }, { it.edition }, { it.issue })

    companion object {
        private val format = Regex("""(\d{4}-\d\d-\d\d)#([1-9]\d*)#(morning|evening)""")

        fun parse(key: String?): BriefingIssue? {
            val (date, number, edition) = format.matchEntire(key ?: return null)?.destructured ?: return null
            val day = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
            return BriefingIssue(day, BriefingEdition.valueOf(edition.uppercase()), number.toIntOrNull() ?: return null)
        }
    }
}

internal data class BriefingReading(
    val latest: BriefingIssue?,
    val opened: BriefingIssue?,
    val latestAt: Long? = null,
) {
    val unread get() = latest != null && latest != opened

    /** 首页入口角标：有未读简报时显示其计划时刻，已读或尚无记录时返回 null 不显示。 */
    fun badge(today: LocalDate): String? {
        val issue = latest?.takeIf { unread } ?: return null
        val time = latestAt?.let { Instant.ofEpochMilli(it).atZone(briefingZone) }
            ?.takeIf { it.toLocalDate() == issue.date }
        val edition = if (issue.edition == BriefingEdition.MORNING) "早报" else "晚报"
        val day = when (issue.date) {
            today -> "今天"
            today.minusDays(1) -> "昨天"
            else -> issue.date.format(monthDay)
        }
        return if (time != null) "$day ${time.format(clock)}" else "$day$edition"
    }

    fun update(issue: BriefingIssue, viewed: Boolean, scheduledAt: Long? = null): BriefingReading {
        // 迟到的早报、旧快照和同版重复通知都不能覆盖较新的阅读状态。
        if (latest != null && issue < latest) return this
        val at = scheduledAt ?: latestAt.takeIf { issue == latest }
        return BriefingReading(issue, if (viewed) issue else opened, at)
    }
}

private fun Preferences.reading() = BriefingReading(
    BriefingIssue.parse(this[latestKey]),
    BriefingIssue.parse(this[openedKey]),
    this[latestAtKey],
)

@Singleton
class BriefingReadingPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val badge: Flow<String?> = context.briefingDataStore.data
        .catch { error ->
            if (error !is IOException) throw error
            emit(emptyPreferences())
        }
        .combine(observeLocalDay(context)) { preferences, today ->
            preferences.reading().badge(today)
        }
        .distinctUntilChanged()

    internal suspend fun update(issue: BriefingIssue, viewed: Boolean, scheduledAt: Long? = null) {
        if (issue.date != LocalDate.now(briefingZone)) return
        try {
            context.briefingDataStore.edit { prefs ->
                val updated = prefs.reading().update(issue, viewed, scheduledAt)
                updated.latest?.let { prefs[latestKey] = it.key }
                updated.opened?.let { prefs[openedKey] = it.key }
                updated.latestAt?.let { prefs[latestAtKey] = it } ?: prefs.remove(latestAtKey)
            }
        } catch (error: IOException) {
            Log.w("DailyBriefing", "保存简报阅读状态失败", error)
        }
    }
}
