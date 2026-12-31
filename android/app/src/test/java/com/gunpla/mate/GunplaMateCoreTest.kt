package com.gunpla.mate

import com.gunpla.mate.model.KitManualPartRef
import com.gunpla.mate.model.KitManualStep
import com.gunpla.mate.model.KitRunner
import com.gunpla.mate.model.KitSection
import com.gunpla.mate.model.KitSectionPart
import com.gunpla.mate.model.KitStructure
import com.gunpla.mate.services.build.KitStructureResolver
import com.gunpla.mate.services.network.normalizeMediaUrl
import com.gunpla.mate.utils.Formatters
import com.gunpla.mate.utils.SectionLabels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GunplaMateCoreTest {

    private val sampleStructure = KitStructure(
        runners = listOf(
            KitRunner(id = "rA", label = "A"),
            KitRunner(id = "rB", label = "B")
        ),
        sections = listOf(
            KitSection(
                id = "secHead",
                name = "Head",
                parts = listOf(
                    KitSectionPart(id = "p1", label = "1", quantity = 1, runnerId = "rA", sectionId = "secHead"),
                    KitSectionPart(id = "p2", label = "17", quantity = 2, runnerId = "rA", sectionId = "secHead"),
                    KitSectionPart(id = "p3", label = "1", quantity = 1, runnerId = "rB", sectionId = "secHead")
                )
            )
        )
    )

    @Test
    fun normalizeMediaUrl_rewritesWorkersDevToSupabase() {
        val old = "https://veda-media.steepappowner.workers.dev/storage/v1/object/public/kit-images/a.jpg"
        val expected = "https://wiqnzhocfdprwppkbxws.supabase.co/storage/v1/object/public/kit-images/a.jpg"
        assertEquals(expected, normalizeMediaUrl(old))
        assertEquals(expected, normalizeMediaUrl(expected))
    }

    @Test
    fun sectionLabels_translatesExactAndComposite() {
        assertEquals("头部 · Head", SectionLabels.translate("Head"))
        assertEquals("头部", SectionLabels.shortZh("Head"))
        assertEquals("武装 · Beam Rifle", SectionLabels.translate("Beam Rifle"))
    }

    @Test
    fun formatters_formatsDurationsAndProgress() {
        assertEquals("00:05", Formatters.formatDurationCompact(5))
        assertEquals("02:03", Formatters.formatDurationCompact(123))
        assertEquals("1:01:01", Formatters.formatDurationCompact(3661))
        assertEquals("说明书浏览 · 第 2/10 页", Formatters.formatCutProgressText(0, 0, 0, 0, 1, 10))
        assertEquals("已剪 1/146 件 · 第 2/90 步", Formatters.formatCutProgressText(1, 146, 1, 90, 0, 10))
    }

    @Test
    fun resolver_resolvesStepPartsAndShortcuts() {
        val step = KitManualStep(
            id = "s1",
            stepNumber = 1,
            manualParts = listOf(
                KitManualPartRef(id = "mp1", number = "A-1", quantity = 1, runnerId = "rA", kitPartId = "p1"),
                KitManualPartRef(id = "mp2", number = "A-17", quantity = 2, runnerId = "rA", kitPartId = "p2")
            ),
            partIds = listOf("p1", "p2", "p3")
        )
        val items = KitStructureResolver.resolveStepParts(sampleStructure, step)
        assertEquals(3, items.size)
        assertEquals("A-1", items[0].displayCode)
        assertEquals("B-1", items[2].displayCode)

        val shortcuts = KitStructureResolver.buildRunnerShortcuts(setOf("p1"), items)
        assertEquals(2, shortcuts.size)
        assertEquals("A", shortcuts[0].runnerLabel)
        assertEquals(2, shortcuts[0].count)
        assertEquals(1, shortcuts[0].uncutCount)
        assertFalse(KitStructureResolver.allPartsCut(setOf("p1"), items))
        assertTrue(KitStructureResolver.allPartsCut(setOf("p1", "p2", "p3"), items))
    }
}
