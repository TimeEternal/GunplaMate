package com.gunpla.mate

import com.gunpla.mate.model.DiscoverBrandRef
import com.gunpla.mate.model.DiscoverKitSummary
import com.gunpla.mate.model.DiscoverKitsResponse
import com.gunpla.mate.model.DiscoverProductLineRef
import com.gunpla.mate.model.DiscoverSeriesRef
import com.gunpla.mate.model.KitBuildRecord
import com.gunpla.mate.model.KitDetail
import com.gunpla.mate.model.KitManualPage
import com.gunpla.mate.model.KitManualPartRef
import com.gunpla.mate.model.KitManualStep
import com.gunpla.mate.model.KitRunner
import com.gunpla.mate.model.KitSection
import com.gunpla.mate.model.KitSectionPart
import com.gunpla.mate.model.KitStructure
import com.gunpla.mate.services.build.KitStructureResolver
import com.gunpla.mate.services.catalog.CatalogSearchEngine
import com.gunpla.mate.services.catalog.GunplaCatalogRepository
import com.gunpla.mate.services.network.BoundedLruCache
import com.gunpla.mate.services.network.CatalogQuery
import com.gunpla.mate.services.network.KitRemoteDataSource
import com.gunpla.mate.services.network.MediaMirrorRule
import com.gunpla.mate.services.network.MediaUrlResolver
import com.gunpla.mate.services.network.normalizeMediaUrl
import com.gunpla.mate.services.storage.BuildProgressStore
import com.gunpla.mate.services.storage.ProgressSnapshot
import com.gunpla.mate.utils.Formatters
import com.gunpla.mate.utils.OverlayBounds
import com.gunpla.mate.utils.SectionLabels
import com.gunpla.mate.utils.ViewportGeometry
import com.gunpla.mate.utils.ZoomSpec
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
            ),
            KitSection(
                id = "secTorso",
                name = "Torso",
                parts = listOf(
                    KitSectionPart(id = "p4", label = "5", quantity = 1, runnerId = "rB", sectionId = "secTorso")
                )
            )
        )
    )

    private val sampleCatalogKits = listOf(
        DiscoverKitSummary(
            id = "kit-rx78",
            name = "RX-78-2 Gundam Revive",
            series = DiscoverSeriesRef("Mobile Suit Gundam"),
            barcode = "4573102578426",
            coverImageUrl = "/kits/rx78/cover image.jpg",
            totalPartsCount = 132,
            productLine = DiscoverProductLineRef(
                id = "line-hg",
                name = "High Grade",
                scale = "1/144",
                shortName = "HGUC",
                brand = DiscoverBrandRef(name = "Bandai")
            )
        ),
        DiscoverKitSummary(
            id = "kit-aerial",
            name = "风灵高达 Rebuild",
            series = DiscoverSeriesRef("水星的魔女"),
            pBandai = true,
            boxArtUrl = "https://veda-media.steepappowner.workers.dev/storage/v1/object/public/kit-images/aerial/box.jpg",
            totalPartsCount = 188,
            productLine = DiscoverProductLineRef(
                id = "line-hg",
                name = "High Grade",
                scale = "1/144",
                shortName = "HG"
            )
        ),
        DiscoverKitSummary(
            id = "kit-barbatos-mgsd",
            name = "Gundam Barbatos",
            series = DiscoverSeriesRef("Iron-Blooded Orphans"),
            gundamBase = true,
            coverImageUrl = "mgsd/barbatos.png",
            totalPartsCount = 245,
            productLine = DiscoverProductLineRef(
                id = "line-mgsd",
                name = "MGSD",
                scale = "SD",
                shortName = "MGSD"
            )
        )
    )

    @Test
    fun normalizeMediaUrl_rewritesWorkersDevToSupabaseAndSupportsCustomMirrors() {
        val old = "https://veda-media.steepappowner.workers.dev/storage/v1/object/public/kit-images/a.jpg"
        val expected = "https://wiqnzhocfdprwppkbxws.supabase.co/storage/v1/object/public/kit-images/a.jpg"
        assertEquals(expected, normalizeMediaUrl(old))
        assertEquals(expected, normalizeMediaUrl(expected))

        val customResolver = MediaUrlResolver.default.withAdditionalMirrors(
            MediaMirrorRule(
                sourcePrefix = "https://legacy-cdn.example.com/gunpla/",
                targetPrefix = "https://mirror-cn.example.com/assets/"
            )
        )
        assertEquals(
            "https://mirror-cn.example.com/assets/runners/A1.webp",
            customResolver.normalizeUrl("https://legacy-cdn.example.com/gunpla/runners/A1.webp")
        )
        assertEquals(
            "https://wiqnzhocfdprwppkbxws.supabase.co/storage/v1/object/public/kit-images/kits/rx78/_w600/cover%20image.jpg.webp",
            customResolver.resolveKitCoverUrl("/kits/rx78/cover image.jpg", null)
        )
        assertEquals(
            "https://wiqnzhocfdprwppkbxws.supabase.co/storage/v1/object/public/kit-images/kits/rx78/_w600/box.jpg.webp",
            customResolver.resolveKitHeroUrl("/kits/rx78/box.jpg", "/kits/rx78/cover.jpg")
        )
        assertEquals(
            "https://wiqnzhocfdprwppkbxws.supabase.co/storage/v1/object/public/kit-images/runners/full_A.jpg",
            customResolver.resolveRunnerImageUrl(null, "/runners/full_A.jpg")
        )
        assertEquals(
            "https://wiqnzhocfdprwppkbxws.supabase.co/storage/v1/object/public/kit-images/parts/A17.png",
            customResolver.resolvePartPreviewUrl("/parts/A17.png")
        )
    }

    @Test
    fun boundedLruCache_evictsLeastRecentlyUsedEntries() {
        val cache = BoundedLruCache<String, Int>(maxEntries = 3)
        cache["a"] = 1
        cache["b"] = 2
        cache["c"] = 3
        assertEquals(3, cache.size)

        // Touch "a" so "b" becomes least-recently-used
        assertEquals(1, cache["a"])
        cache["d"] = 4

        assertEquals(3, cache.size)
        assertNull(cache["b"])
        assertEquals(1, cache["a"])
        assertEquals(3, cache["c"])
        assertEquals(4, cache["d"])
    }

    @Test
    fun catalogSearchEngine_matchesHyphenCollapsedFullwidthAndExclusivityTokens() {
        val indexed = sampleCatalogKits.map { CatalogSearchEngine.indexKit(it) }

        // Collapsed model code ("rx782") & fullwidth uppercase ("ＲＸ－７８") match "RX-78-2"
        val byCompact = CatalogSearchEngine.filterIndexedKits(indexed, "rx782")
        assertEquals(listOf("kit-rx78"), byCompact.map { it.kit.id })

        val byFullwidth = CatalogSearchEngine.filterIndexedKits(indexed, "ＲＸ－７８ revive")
        assertEquals(listOf("kit-rx78"), byFullwidth.map { it.kit.id })

        // Multi-token grade + CJK + exclusivity alias ("hg 风灵 pb") & CJK fullwidth space U+3000
        val byMultiToken = CatalogSearchEngine.filterIndexedKits(indexed, "hg 风灵 pb")
        assertEquals(listOf("kit-aerial"), byMultiToken.map { it.kit.id })

        val byFullwidthSpaces = CatalogSearchEngine.filterIndexedKits(indexed, "ＨＧ\u3000风灵\u3000ＰＢ")
        assertEquals(listOf("kit-aerial"), byFullwidthSpaces.map { it.kit.id })

        // Gundam Base alias ("高达基地")
        val byGundamBase = CatalogSearchEngine.filterIndexedKits(indexed, "高达基地")
        assertEquals(listOf("kit-barbatos-mgsd"), byGundamBase.map { it.kit.id })

        // Pre-resolved cover URL rewrote blocked workers.dev origin at index time
        assertTrue(indexed[1].coverThumbUrl.startsWith("https://wiqnzhocfdprwppkbxws.supabase.co/"))
    }

    @Test
    fun catalogRepository_cachesQueriesPromotesGradeAliasesAndDeduplicatesPages() = runBlocking {
        var networkCalls = 0
        val recordedQueries = mutableListOf<CatalogQuery>()
        val fakeRemote = object : KitRemoteDataSource {
            override suspend fun listKits(query: CatalogQuery): DiscoverKitsResponse {
                networkCalls++
                recordedQueries.add(query)
                return DiscoverKitsResponse(items = sampleCatalogKits, totalCount = 3)
            }

            override suspend fun getKitDetail(kitId: String, useCache: Boolean): KitDetail =
                error("not used")

            override suspend fun getKitManualPages(kitId: String, useCache: Boolean): List<KitManualPage> =
                emptyList()

            override suspend fun getKitStructure(kitId: String, useCache: Boolean): KitStructure =
                sampleStructure

            override suspend fun getKitManualSteps(kitId: String, useCache: Boolean): List<KitManualStep> =
                emptyList()
        }

        val repo = GunplaCatalogRepository(remoteDataSource = fakeRemote, maxCachedPages = 4)

        // Single grade alias query ("mgsd" or fullwidth-space padded "\u3000mgsd\u3000") promotes to product_line filter
        val promotedQuery = repo.buildQuery(chipId = "trending", rawSearch = "\u3000mgsd\u3000")
        assertEquals("", promotedQuery.search)
        assertEquals(listOf("MGSD"), promotedQuery.lines)

        // Multi-token query separated by U+3000 fullwidth space or tab must NOT collapse into single-grade empty search
        val fullwidthMultiWord = repo.buildQuery(chipId = "trending", rawSearch = "hg\u3000风灵")
        assertEquals("hg\u3000风灵", fullwidthMultiWord.search)
        assertNull(fullwidthMultiWord.lines)

        val tabMultiWord = repo.buildQuery(chipId = "trending", rawSearch = "hg\t风灵")
        assertEquals("hg\t风灵", tabMultiWord.search)
        assertNull(tabMultiWord.lines)

        val first = repo.fetchCatalogPage(chipId = "hg", rawSearch = "aerial")
        val second = repo.fetchCatalogPage(chipId = "hg", rawSearch = "aerial")
        assertEquals(1, networkCalls)
        assertEquals(first.items.size, second.items.size)
        assertEquals(listOf("High Grade"), recordedQueries.single().lines)

        // Force refresh bypasses LRU cache
        repo.fetchCatalogPage(chipId = "hg", rawSearch = "aerial", forceRefresh = true)
        assertEquals(2, networkCalls)

        // Pagination merge deduplicates overlapping kit IDs cleanly
        val page1 = first.items.take(2)
        val page2 = first.items.drop(1)
        val merged = repo.mergePages(page1, page2)
        assertEquals(listOf("kit-rx78", "kit-aerial", "kit-barbatos-mgsd"), merged.map { it.kit.id })
    }

    @Test
    fun viewportGeometry_projectsFocusesAndHitTestsInverseTransforms() {
        // 1000x1000 viewport fitting 2000x1000 landscape runner photo -> letterboxed 1000x500 at y=250
        val fit = ViewportGeometry.computeFitRect(
            viewportW = 1000f,
            viewportH = 1000f,
            naturalW = 2000f,
            naturalH = 1000f
        )
        assertEquals(0f, fit.x, 0.01f)
        assertEquals(250f, fit.y, 0.01f)
        assertEquals(1000f, fit.width, 0.01f)
        assertEquals(500f, fit.height, 0.01f)

        // At 1.0x scale, pan is locked to (0, 0)
        val lockedPan = ViewportGeometry.clampPan(150f, -90f, 1.0f, fit, 1000f, 1000f, ZoomSpec.RUNNER)
        assertEquals(0f, lockedPan.x, 0.01f)
        assertEquals(0f, lockedPan.y, 0.01f)

        // Focus transform on normalized region centered at (0.25, 0.50) -> content point (250, 500)
        val focus = ViewportGeometry.computeFocusTransform(
            normX = 0.20f,
            normY = 0.40f,
            normW = 0.10f,
            normH = 0.20f,
            viewportW = 1000f,
            viewportH = 1000f,
            naturalW = 2000f,
            naturalH = 1000f,
            spec = ZoomSpec.RUNNER
        )
        assertEquals(ZoomSpec.RUNNER.focusScale, focus.scale, 0.001f)

        // Tapping the exact center of the viewport (500, 500) after focusing maps back to (250, 500)
        val contentPt = ViewportGeometry.viewportToContentPoint(
            tapX = 500f,
            tapY = 500f,
            viewportW = 1000f,
            viewportH = 1000f,
            scale = focus.scale,
            panX = focus.panX,
            panY = focus.panY
        )
        assertEquals(250f, contentPt.x, 0.05f)
        assertEquals(500f, contentPt.y, 0.05f)

        // Hit-testing selects smaller nested box over outer enclosing region
        val projectedTarget = ViewportGeometry.projectNormalizedRect(0.20f, 0.40f, 0.10f, 0.20f, fit, 28f)
        val overlays = listOf(
            OverlayBounds(x = 150f, y = 400f, width = 300f, height = 200f, isFocused = false),
            OverlayBounds(
                x = projectedTarget.x,
                y = projectedTarget.y,
                width = projectedTarget.width,
                height = projectedTarget.height,
                isFocused = true
            )
        )
        val hitIdx = ViewportGeometry.hitTestOverlay(
            tapX = 500f,
            tapY = 500f,
            viewportW = 1000f,
            viewportH = 1000f,
            scale = focus.scale,
            panX = focus.panX,
            panY = focus.panY,
            overlays = overlays
        )
        assertEquals(1, hitIdx)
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
    fun resolverAndProgressSnapshot_indexLookupsAndComputeAllRunnerStats() {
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

        val cutSet = setOf("p1", "p4")
        val shortcuts = KitStructureResolver.buildRunnerShortcuts(cutSet, items)
        assertEquals(2, shortcuts.size)
        assertEquals("A", shortcuts[0].runnerLabel)
        assertEquals(2, shortcuts[0].count)
        assertEquals(1, shortcuts[0].uncutCount)
        assertFalse(KitStructureResolver.allPartsCut(cutSet, items))
        assertTrue(KitStructureResolver.allPartsCut(setOf("p1", "p2", "p3"), items))

        val allStats = KitStructureResolver.computeAllRunnerStats(sampleStructure, cutSet)
        assertEquals(1, allStats.getValue("rA").remaining)
        assertEquals(1, allStats.getValue("rB").remaining)
        assertEquals(4, KitStructureResolver.getTotalPartsCount(sampleStructure))

        val snapshot = ProgressSnapshot(
            records = listOf(
                KitBuildRecord(kitId = "k1", cutPartIds = listOf("p1", "p4"), lastOpenedAt = 100L),
                KitBuildRecord(kitId = "k2", cutPartIds = listOf("p2"), lastOpenedAt = 300L)
            )
        )
        assertEquals("k2", snapshot.getRecentRecords().first().kitId)
        assertTrue(snapshot.isPartCut("k1", "p4"))
        assertFalse(snapshot.isPartCut("k1", "p2"))
        assertEquals(1, snapshot.getRunnerStats("k1", sampleStructure, "rB").remaining)

        val capped = BuildProgressStore.enforceRecordsCap(
            records = (1..10).map { idx -> KitBuildRecord(kitId = "kit-$idx", lastOpenedAt = idx.toLong()) },
            maxRecords = 4
        )
        assertEquals(listOf("kit-10", "kit-9", "kit-8", "kit-7"), capped.map { it.kitId })
    }
}
