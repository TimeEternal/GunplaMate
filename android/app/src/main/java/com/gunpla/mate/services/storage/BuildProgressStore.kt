package com.gunpla.mate.services.storage

import android.content.Context
import android.content.SharedPreferences
import com.gunpla.mate.model.AppSettings
import com.gunpla.mate.model.KitBuildRecord
import com.gunpla.mate.model.KitSection
import com.gunpla.mate.model.KitStructure
import com.gunpla.mate.model.RunnerStats
import com.gunpla.mate.model.SectionStats
import com.gunpla.mate.services.network.normalizeMediaUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class ProgressSnapshot(
    val records: List<KitBuildRecord> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val version: Long = 0L
) {
    fun getRecord(kitId: String): KitBuildRecord? = records.firstOrNull { it.kitId == kitId }

    fun getRecentRecords(): List<KitBuildRecord> = records.sortedByDescending { it.lastOpenedAt }

    fun isPartCut(kitId: String, partId: String): Boolean {
        return getRecord(kitId)?.cutPartIds?.contains(partId) == true
    }

    fun getCutCount(kitId: String): Int = getRecord(kitId)?.cutPartIds?.size ?: 0

    fun getRunnerStats(kitId: String, structure: KitStructure?, runnerId: String): RunnerStats {
        if (structure == null) return RunnerStats(runnerId, 0, 0, 0)
        val cutSet = getRecord(kitId)?.cutPartIds?.toSet() ?: emptySet()
        var total = 0
        var cut = 0
        for (sec in structure.sections) {
            for (part in sec.parts) {
                if (part.runnerId == runnerId) {
                    total++
                    if (part.id in cutSet) cut++
                }
            }
        }
        return RunnerStats(runnerId, total, cut, total - cut)
    }

    fun getSectionStats(kitId: String, section: KitSection): SectionStats {
        val cutSet = getRecord(kitId)?.cutPartIds?.toSet() ?: emptySet()
        val total = section.parts.size
        val cut = section.parts.count { it.id in cutSet }
        return SectionStats(section.id, total, cut, total - cut)
    }
}

class BuildProgressStore private constructor() {
    companion object {
        private const val PREFS_NAME = "gunpla_mate_store"
        private const val KEY_RECORDS = "kit_build_records_v1"
        private const val KEY_SETTINGS = "app_settings_v1"

        val instance: BuildProgressStore by lazy { BuildProgressStore() }
    }

    private val json = Json { ignoreUnknownKeys = true }
    private var prefs: SharedPreferences? = null

    private val _state = MutableStateFlow(ProgressSnapshot())
    val state: StateFlow<ProgressSnapshot> = _state.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        val records = runCatching {
            val raw = sp.getString(KEY_RECORDS, "[]") ?: "[]"
            json.decodeFromString<List<KitBuildRecord>>(raw).map {
                it.copy(coverUrl = if (it.coverUrl.isNotEmpty()) normalizeMediaUrl(it.coverUrl) else "")
            }
        }.getOrDefault(emptyList())
        val settings = runCatching {
            val raw = sp.getString(KEY_SETTINGS, "") ?: ""
            if (raw.isEmpty()) AppSettings() else json.decodeFromString<AppSettings>(raw)
        }.getOrDefault(AppSettings())
        _state.value = ProgressSnapshot(records = records, settings = settings, version = 1L)
    }

    @Synchronized
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = _state.value
        val next = transform(current.settings)
        _state.value = current.copy(settings = next, version = current.version + 1L)
        prefs?.edit()?.putString(KEY_SETTINGS, json.encodeToString(next))?.apply()
    }

    @Synchronized
    fun ensureKitRecord(
        kitId: String,
        kitName: String,
        lineShortName: String,
        coverUrl: String,
        totalParts: Int,
        totalSteps: Int,
        totalPages: Int
    ): KitBuildRecord {
        val current = _state.value
        val now = System.currentTimeMillis()
        val existing = current.getRecord(kitId)
        val updated = if (existing != null) {
            existing.copy(
                kitName = kitName.ifEmpty { existing.kitName },
                lineShortName = lineShortName.ifEmpty { existing.lineShortName },
                coverUrl = coverUrl.ifEmpty { existing.coverUrl },
                totalParts = if (totalParts > 0) totalParts else existing.totalParts,
                totalSteps = if (totalSteps > 0) totalSteps else existing.totalSteps,
                totalPages = if (totalPages > 0) totalPages else existing.totalPages,
                lastOpenedAt = now
            )
        } else {
            KitBuildRecord(
                kitId = kitId,
                kitName = kitName,
                lineShortName = lineShortName,
                coverUrl = coverUrl,
                totalParts = totalParts,
                totalSteps = totalSteps,
                totalPages = totalPages,
                lastOpenedAt = now
            )
        }
        val nextList = current.records.filterNot { it.kitId == kitId } + updated
        commitRecords(nextList)
        return updated
    }

    @Synchronized
    fun togglePartCut(kitId: String, partId: String): Boolean {
        val current = _state.value
        val existing = current.getRecord(kitId) ?: ensureKitRecord(kitId, "", "", "", 0, 0, 0)
        val nowCut: Boolean
        val nextIds = if (partId in existing.cutPartIds) {
            nowCut = false
            existing.cutPartIds.filterNot { it == partId }
        } else {
            nowCut = true
            existing.cutPartIds + partId
        }
        val updated = existing.copy(cutPartIds = nextIds, lastOpenedAt = System.currentTimeMillis())
        val nextList = _state.value.records.filterNot { it.kitId == kitId } + updated
        commitRecords(nextList)
        return nowCut
    }

    @Synchronized
    fun updatePosition(kitId: String, stepIdx: Int, pageIdx: Int, sectionId: String) {
        val existing = _state.value.getRecord(kitId) ?: return
        val updated = existing.copy(
            currentStepIndex = maxOf(0, stepIdx),
            currentPageIndex = maxOf(0, pageIdx),
            currentSectionId = sectionId,
            lastOpenedAt = System.currentTimeMillis()
        )
        val nextList = _state.value.records.filterNot { it.kitId == kitId } + updated
        commitRecords(nextList)
    }

    @Synchronized
    fun addElapsedSeconds(kitId: String, delta: Int) {
        if (delta <= 0) return
        val existing = _state.value.getRecord(kitId) ?: return
        val updated = existing.copy(
            elapsedSeconds = existing.elapsedSeconds + delta,
            lastOpenedAt = System.currentTimeMillis()
        )
        val nextList = _state.value.records.filterNot { it.kitId == kitId } + updated
        commitRecords(nextList)
    }

    private fun commitRecords(nextList: List<KitBuildRecord>) {
        val current = _state.value
        _state.value = current.copy(records = nextList, version = current.version + 1L)
        prefs?.edit()?.putString(KEY_RECORDS, json.encodeToString(nextList))?.apply()
    }
}
