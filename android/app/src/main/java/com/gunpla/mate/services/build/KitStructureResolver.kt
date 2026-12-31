package com.gunpla.mate.services.build

import com.gunpla.mate.model.KitManualStep
import com.gunpla.mate.model.KitRunner
import com.gunpla.mate.model.KitSection
import com.gunpla.mate.model.KitSectionPart
import com.gunpla.mate.model.KitStructure
import com.gunpla.mate.model.ResolvedPartItem
import com.gunpla.mate.model.RunnerShortcutChip

object KitStructureResolver {
    fun findRunnerById(structure: KitStructure?, runnerId: String?): KitRunner? {
        if (structure == null || runnerId.isNullOrEmpty()) return null
        return structure.runners.firstOrNull { it.id == runnerId }
    }

    fun findPartById(structure: KitStructure?, partId: String): KitSectionPart? {
        if (structure == null) return null
        for (sec in structure.sections) {
            sec.parts.firstOrNull { it.id == partId }?.let { return it }
        }
        return null
    }

    fun findSectionById(structure: KitStructure?, sectionId: String?): KitSection? {
        if (structure == null || sectionId.isNullOrEmpty()) return null
        return structure.sections.firstOrNull { it.id == sectionId }
    }

    fun getPartsOnRunner(structure: KitStructure?, runnerId: String): List<KitSectionPart> {
        if (structure == null) return emptyList()
        return structure.sections.flatMap { sec -> sec.parts.filter { it.runnerId == runnerId } }
    }

    fun getTotalPartsCount(structure: KitStructure?): Int {
        return structure?.sections?.sumOf { it.parts.size } ?: 0
    }

    fun resolveStepParts(structure: KitStructure?, step: KitManualStep?): List<ResolvedPartItem> {
        if (step == null) return emptyList()
        val out = mutableListOf<ResolvedPartItem>()
        val seen = mutableSetOf<String>()

        step.manualParts?.forEach { ref ->
            val lookupId = ref.kitPartId ?: ref.id
            if (lookupId in seen) return@forEach
            val structPart = ref.kitPartId?.let { findPartById(structure, it) }
            if (structPart != null) {
                seen.add(structPart.id)
                val runnerLabel = findRunnerById(structure, structPart.runnerId)?.label.orEmpty()
                val secName = findSectionById(structure, structPart.sectionId)?.name.orEmpty()
                val fallbackCode = if (runnerLabel.isNotEmpty()) "$runnerLabel-${structPart.label}" else structPart.label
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
                val runnerLabel = findRunnerById(structure, ref.runnerId)?.label.orEmpty()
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
            val structPart = findPartById(structure, pid) ?: return@forEach
            seen.add(structPart.id)
            val runnerLabel = findRunnerById(structure, structPart.runnerId)?.label.orEmpty()
            val secName = findSectionById(structure, structPart.sectionId)?.name.orEmpty()
            out.add(
                ResolvedPartItem(
                    part = structPart,
                    runnerLabel = runnerLabel,
                    displayCode = if (runnerLabel.isNotEmpty()) "$runnerLabel-${structPart.label}" else structPart.label,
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
        return section.parts
            .filter { filterRunnerId.isEmpty() || it.runnerId == filterRunnerId }
            .map { part ->
                val runnerLabel = findRunnerById(structure, part.runnerId)?.label.orEmpty()
                ResolvedPartItem(
                    part = part,
                    runnerLabel = runnerLabel,
                    displayCode = if (runnerLabel.isNotEmpty()) "$runnerLabel-${part.label}" else part.label,
                    quantity = part.quantity,
                    sectionName = section.name
                )
            }
    }

    fun buildRunnerShortcuts(
        cutPartIds: Set<String>,
        items: List<ResolvedPartItem>
    ): List<RunnerShortcutChip> {
        val grouped = linkedMapOf<String, Triple<String, Int, Int>>()
        for (item in items) {
            val rid = item.part.runnerId
            if (rid.isNullOrEmpty()) continue
            val prev = grouped[rid] ?: Triple(item.runnerLabel.ifEmpty { "?" }, 0, 0)
            val uncutDelta = if (item.part.id in cutPartIds) 0 else 1
            grouped[rid] = Triple(prev.first, prev.second + 1, prev.third + uncutDelta)
        }
        return grouped.entries.map { (rid, triple) ->
            RunnerShortcutChip(
                runnerId = rid,
                runnerLabel = triple.first,
                count = triple.second,
                uncutCount = triple.third
            )
        }
    }

    fun countCutInList(cutPartIds: Set<String>, items: List<ResolvedPartItem>): Int {
        return items.count { it.part.id in cutPartIds }
    }

    fun allPartsCut(cutPartIds: Set<String>, items: List<ResolvedPartItem>): Boolean {
        return items.isEmpty() || countCutInList(cutPartIds, items) == items.size
    }
}
