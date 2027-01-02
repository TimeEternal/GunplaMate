package com.gunpla.mate.services.build

import com.gunpla.mate.model.KitManualStep
import com.gunpla.mate.model.KitRunner
import com.gunpla.mate.model.KitSection
import com.gunpla.mate.model.KitSectionPart
import com.gunpla.mate.model.KitStructure
import com.gunpla.mate.model.ResolvedPartItem
import com.gunpla.mate.model.RunnerShortcutChip
import com.gunpla.mate.model.RunnerStats
import java.util.WeakHashMap

/**
 * Immutable O(1) lookup index built once per [KitStructure] instance.
 */
private class KitStructureIndex(structure: KitStructure) {
    val runnersById: Map<String, KitRunner>
    val sectionsById: Map<String, KitSection>
    val partsById: Map<String, KitSectionPart>
    val sectionNameByPartId: Map<String, String>
    val partsByRunnerId: Map<String, List<KitSectionPart>>
    val totalPartsCount: Int

    init {
        val rMap = HashMap<String, KitRunner>(structure.runners.size * 2 + 1)
        for (runner in structure.runners) {
            rMap[runner.id] = runner
        }
        runnersById = rMap

        val sMap = HashMap<String, KitSection>(structure.sections.size * 2 + 1)
        var partCount = 0
        for (section in structure.sections) {
            sMap[section.id] = section
            partCount += section.parts.size
        }
        sectionsById = sMap
        totalPartsCount = partCount

        val pMap = HashMap<String, KitSectionPart>(partCount * 2 + 1)
        val secNameMap = HashMap<String, String>(partCount * 2 + 1)
        val byRunner = HashMap<String, ArrayList<KitSectionPart>>(structure.runners.size * 2 + 1)

        for (section in structure.sections) {
            for (part in section.parts) {
                pMap[part.id] = part
                secNameMap[part.id] = section.name
                val rid = part.runnerId
                if (!rid.isNullOrEmpty()) {
                    byRunner.getOrPut(rid) { ArrayList() }.add(part)
                }
            }
        }
        partsById = pMap
        sectionNameByPartId = secNameMap
        partsByRunnerId = byRunner
    }
}

object KitStructureResolver {
    private val indexCache = WeakHashMap<KitStructure, KitStructureIndex>()

    private fun indexFor(structure: KitStructure?): KitStructureIndex? {
        if (structure == null) return null
        synchronized(indexCache) {
            return indexCache.getOrPut(structure) { KitStructureIndex(structure) }
        }
    }

    fun formatPartCode(runnerLabel: String, partLabel: String): String {
        return if (runnerLabel.isNotEmpty()) "$runnerLabel-$partLabel" else partLabel
    }

    fun findRunnerById(structure: KitStructure?, runnerId: String?): KitRunner? {
        if (structure == null || runnerId.isNullOrEmpty()) return null
        return indexFor(structure)?.runnersById?.get(runnerId)
    }

    fun findPartById(structure: KitStructure?, partId: String): KitSectionPart? {
        if (structure == null || partId.isEmpty()) return null
        return indexFor(structure)?.partsById?.get(partId)
    }

    fun findSectionById(structure: KitStructure?, sectionId: String?): KitSection? {
        if (structure == null || sectionId.isNullOrEmpty()) return null
        return indexFor(structure)?.sectionsById?.get(sectionId)
    }

    fun getPartsOnRunner(structure: KitStructure?, runnerId: String): List<KitSectionPart> {
        if (structure == null || runnerId.isEmpty()) return emptyList()
        return indexFor(structure)?.partsByRunnerId?.get(runnerId).orEmpty()
    }

    fun getTotalPartsCount(structure: KitStructure?): Int {
        return indexFor(structure)?.totalPartsCount ?: 0
    }

    fun computeRunnerStats(
        structure: KitStructure?,
        runnerId: String,
        cutPartIds: Set<String>
    ): RunnerStats {
        if (structure == null || runnerId.isEmpty()) return RunnerStats(runnerId, 0, 0, 0)
        val parts = getPartsOnRunner(structure, runnerId)
        val total = parts.size
        if (total == 0) return RunnerStats(runnerId, 0, 0, 0)
        var cut = 0
        for (i in parts.indices) {
            if (parts[i].id in cutPartIds) cut++
        }
        return RunnerStats(runnerId, total, cut, total - cut)
    }

    /**
     * Computes [RunnerStats] for every runner in [structure] in a single O(totalParts) pass,
     * eliminating O(visibleRows * totalParts) scans when rendering part lists.
     */
    fun computeAllRunnerStats(
        structure: KitStructure?,
        cutPartIds: Set<String>
    ): Map<String, RunnerStats> {
        val idx = indexFor(structure) ?: return emptyMap()
        val result = HashMap<String, RunnerStats>(structure!!.runners.size * 2 + 1)
        for (runner in structure.runners) {
            val parts = idx.partsByRunnerId[runner.id].orEmpty()
            var cut = 0
            for (i in parts.indices) {
                if (parts[i].id in cutPartIds) cut++
            }
            val total = parts.size
            result[runner.id] = RunnerStats(runner.id, total, cut, total - cut)
        }
        for ((rid, parts) in idx.partsByRunnerId) {
            if (rid !in result) {
                var cut = 0
                for (i in parts.indices) {
                    if (parts[i].id in cutPartIds) cut++
                }
                val total = parts.size
                result[rid] = RunnerStats(rid, total, cut, total - cut)
            }
        }
        return result
    }

    fun resolveStepParts(structure: KitStructure?, step: KitManualStep?): List<ResolvedPartItem> {
        if (step == null) return emptyList()
        val idx = indexFor(structure)
        val out = ArrayList<ResolvedPartItem>((step.manualParts?.size ?: 0) + (step.partIds?.size ?: 0))
        val seen = HashSet<String>()

        step.manualParts?.forEach { ref ->
            val lookupId = ref.kitPartId ?: ref.id
            if (lookupId in seen) return@forEach
            val structPart = ref.kitPartId?.let { idx?.partsById?.get(it) }
            if (structPart != null) {
                seen.add(structPart.id)
                val runnerLabel = structPart.runnerId?.let { idx?.runnersById?.get(it)?.label }.orEmpty()
                val secName = idx?.sectionNameByPartId?.get(structPart.id)
                    ?: idx?.sectionsById?.get(structPart.sectionId)?.name.orEmpty()
                val fallbackCode = formatPartCode(runnerLabel, structPart.label)
                out.add(
                    ResolvedPartItem(
                        part = structPart,
                        runnerLabel = runnerLabel,
                        displayCode = ref.number.ifEmpty { fallbackCode },
                        quantity = if (ref.quantity > 0) ref.quantity else structPart.quantity,
                        sectionName = secName
                    )
                )
            } else {
                seen.add(ref.id)
                val runnerLabel = ref.runnerId?.let { idx?.runnersById?.get(it)?.label }.orEmpty()
                val synth = KitSectionPart(
                    id = ref.id,
                    label = ref.number,
                    source = "manual_step",
                    quantity = maxOf(1, ref.quantity),
                    runnerId = ref.runnerId,
                    sectionId = step.sectionId.orEmpty()
                )
                out.add(
                    ResolvedPartItem(
                        part = synth,
                        runnerLabel = runnerLabel,
                        displayCode = ref.number,
                        quantity = synth.quantity,
                        sectionName = step.manualSectionName.orEmpty()
                    )
                )
            }
        }

        step.partIds?.forEach { pid ->
            if (pid in seen) return@forEach
            val structPart = idx?.partsById?.get(pid) ?: return@forEach
            seen.add(structPart.id)
            val runnerLabel = structPart.runnerId?.let { idx.runnersById[it]?.label }.orEmpty()
            val secName = idx.sectionNameByPartId[structPart.id]
                ?: idx.sectionsById[structPart.sectionId]?.name.orEmpty()
            out.add(
                ResolvedPartItem(
                    part = structPart,
                    runnerLabel = runnerLabel,
                    displayCode = formatPartCode(runnerLabel, structPart.label),
                    quantity = structPart.quantity,
                    sectionName = secName
                )
            )
        }
        return out
    }

    fun resolveSectionParts(
        structure: KitStructure?,
        section: KitSection?,
        filterRunnerId: String = ""
    ): List<ResolvedPartItem> {
        if (section == null) return emptyList()
        val idx = indexFor(structure)
        val out = ArrayList<ResolvedPartItem>(section.parts.size)
        for (part in section.parts) {
            if (filterRunnerId.isNotEmpty() && part.runnerId != filterRunnerId) continue
            val runnerLabel = part.runnerId?.let { idx?.runnersById?.get(it)?.label }.orEmpty()
            out.add(
                ResolvedPartItem(
                    part = part,
                    runnerLabel = runnerLabel,
                    displayCode = formatPartCode(runnerLabel, part.label),
                    quantity = part.quantity,
                    sectionName = section.name
                )
            )
        }
        return out
    }

    fun buildRunnerShortcuts(
        cutPartIds: Set<String>,
        items: List<ResolvedPartItem>
    ): List<RunnerShortcutChip> {
        if (items.isEmpty()) return emptyList()
        class MutableRunnerAcc(val label: String, var count: Int = 0, var uncutCount: Int = 0)

        val grouped = LinkedHashMap<String, MutableRunnerAcc>()
        for (item in items) {
            val rid = item.part.runnerId
            if (rid.isNullOrEmpty()) continue
            val acc = grouped.getOrPut(rid) { MutableRunnerAcc(item.runnerLabel.ifEmpty { "?" }) }
            acc.count++
            if (item.part.id !in cutPartIds) {
                acc.uncutCount++
            }
        }
        return grouped.entries.map { (rid, acc) ->
            RunnerShortcutChip(
                runnerId = rid,
                runnerLabel = acc.label,
                count = acc.count,
                uncutCount = acc.uncutCount
            )
        }
    }

    fun countCutInList(cutPartIds: Set<String>, items: List<ResolvedPartItem>): Int {
        var count = 0
        for (i in items.indices) {
            if (items[i].part.id in cutPartIds) count++
        }
        return count
    }

    fun allPartsCut(cutPartIds: Set<String>, items: List<ResolvedPartItem>): Boolean {
        return items.isEmpty() || countCutInList(cutPartIds, items) == items.size
    }
}
