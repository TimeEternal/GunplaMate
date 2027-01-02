package com.gunpla.mate.services.catalog

import com.gunpla.mate.model.DiscoverKitSummary
import com.gunpla.mate.services.network.BoundedLruCache
import com.gunpla.mate.services.network.CatalogQuery
import com.gunpla.mate.services.network.KitRemoteDataSource
import com.gunpla.mate.services.network.MediaUrlResolver
import com.gunpla.mate.services.network.VedaApiService

/**
 * Declarative Gunpla grade metadata used for filter chips and search alias expansion.
 */
data class GradeDescriptor(
    val id: String,
    val shortCode: String,
    val canonicalLineName: String,
    val defaultScale: String?,
    val aliases: List<String>
)

/**
 * Declarative catalog filter chip supporting grade lines, series, scales, exclusivity, and sort modes.
 */
data class CatalogFilterChip(
    val id: String,
    val label: String,
    val sort: String = "likes-desc",
    val lines: List<String>? = null,
    val scales: List<String>? = null,
    val series: List<String>? = null,
    val exclusivity: List<String>? = null
)

data class QuickDemoKitSpec(
    val kitId: String,
    val shortName: String,
    val line: String,
    val modeTag: String
)

/**
 * Pre-indexed catalog item with pre-resolved cover URL, grade label, and normalized search keys
 * so grid scrolling and per-keystroke local search perform zero regexes or per-item allocations.
 */
data class IndexedCatalogKit(
    val kit: DiscoverKitSummary,
    val coverThumbUrl: String,
    val lineLabel: String,
    val spacedSearchKey: String,
    val compactSearchKey: String
)

data class ParsedQueryToken(
    val raw: String,
    val compact: String
)

data class CatalogPageResult(
    val items: List<IndexedCatalogKit>,
    val totalCount: Int
)

object GunplaCatalogRegistry {
    const val DEFAULT_PAGE_SIZE = 16

    val GRADE_DESCRIPTORS: List<GradeDescriptor> = listOf(
        GradeDescriptor(
            id = "hg",
            shortCode = "HG",
            canonicalLineName = "High Grade",
            defaultScale = "1/144",
            aliases = listOf("hg", "highgrade", "hguc", "hgce", "hgtwfm", "hgibo", "hgbf", "hgbd", "hggto")
        ),
        GradeDescriptor(
            id = "rg",
            shortCode = "RG",
            canonicalLineName = "Real Grade",
            defaultScale = "1/144",
            aliases = listOf("rg", "realgrade")
        ),
        GradeDescriptor(
            id = "mg",
            shortCode = "MG",
            canonicalLineName = "Master Grade",
            defaultScale = "1/100",
            aliases = listOf("mg", "mastergrade", "mgex", "verka")
        ),
        GradeDescriptor(
            id = "pg",
            shortCode = "PG",
            canonicalLineName = "Perfect Grade",
            defaultScale = "1/60",
            aliases = listOf("pg", "perfectgrade", "pgu")
        ),
        GradeDescriptor(
            id = "mgsd",
            shortCode = "MGSD",
            canonicalLineName = "MGSD",
            defaultScale = "SD",
            aliases = listOf("mgsd")
        ),
        GradeDescriptor(
            id = "fm",
            shortCode = "FM",
            canonicalLineName = "Full Mechanics",
            defaultScale = "1/100",
            aliases = listOf("fm", "fullmechanics", "re100")
        ),
        GradeDescriptor(
            id = "eg",
            shortCode = "EG",
            canonicalLineName = "Entry Grade",
            defaultScale = "1/144",
            aliases = listOf("eg", "entrygrade")
        ),
        GradeDescriptor(
            id = "sd",
            shortCode = "SD",
            canonicalLineName = "SD",
            defaultScale = "SD",
            aliases = listOf("sd", "sdcs", "sdex", "bb战士")
        )
    )

    val FILTER_CHIPS: List<CatalogFilterChip> = listOf(
        CatalogFilterChip(id = "trending", label = "热门精选", sort = "likes-desc"),
        CatalogFilterChip(id = "hg", label = "HG", sort = "likes-desc", lines = listOf("High Grade")),
        CatalogFilterChip(id = "rg", label = "RG", sort = "likes-desc", lines = listOf("Real Grade")),
        CatalogFilterChip(id = "mg", label = "MG", sort = "likes-desc", lines = listOf("Master Grade")),
        CatalogFilterChip(id = "pg", label = "PG", sort = "likes-desc", lines = listOf("Perfect Grade")),
        CatalogFilterChip(id = "mgsd", label = "MGSD", sort = "likes-desc", lines = listOf("MGSD")),
        CatalogFilterChip(id = "fm", label = "FM", sort = "likes-desc", lines = listOf("Full Mechanics")),
        CatalogFilterChip(id = "eg", label = "EG", sort = "likes-desc", lines = listOf("Entry Grade")),
        CatalogFilterChip(id = "parts", label = "零件最多", sort = "parts-most"),
        CatalogFilterChip(id = "newest", label = "最新发售", sort = "date-newest")
    )

    val QUICK_DEMO_KITS: List<QuickDemoKitSpec> = listOf(
        QuickDemoKitSpec("adf8d706-6c65-4cf1-8790-44d1279eade2", "异灵高达", "HG", "单步精拼 · 90步"),
        QuickDemoKitSpec("bfc5977c-1632-4626-a5b0-036b6113221a", "风灵高达", "HG", "单步精拼 · 74步"),
        QuickDemoKitSpec("d5fec08e-7c2d-475e-99cf-cabcafb05752", "海牛高达", "RG", "说明书 + 部位"),
        QuickDemoKitSpec("07f9b098-fb6d-4985-ab92-62d49cbbbe72", "元祖 2.0", "RG", "说明书 + 部位")
    )

    private val chipsById: Map<String, CatalogFilterChip> = FILTER_CHIPS.associateBy { it.id }

    private val gradeByCanonicalLine: Map<String, GradeDescriptor> =
        GRADE_DESCRIPTORS.associateBy { it.canonicalLineName.lowercase() }

    private val gradeByShortCode: Map<String, GradeDescriptor> =
        GRADE_DESCRIPTORS.associateBy { it.shortCode.lowercase() }

    private val gradeByAlias: Map<String, GradeDescriptor> = buildMap {
        for (descriptor in GRADE_DESCRIPTORS) {
            put(descriptor.shortCode.lowercase(), descriptor)
            put(CatalogSearchEngine.normalizeCompact(descriptor.canonicalLineName), descriptor)
            for (alias in descriptor.aliases) {
                put(CatalogSearchEngine.normalizeCompact(alias), descriptor)
            }
        }
    }

    fun findFilterChip(chipId: String): CatalogFilterChip {
        return chipsById[chipId] ?: FILTER_CHIPS.first()
    }

    fun findGradeForKit(kit: DiscoverKitSummary): GradeDescriptor? {
        val lineName = kit.productLine?.name?.trim()?.lowercase().orEmpty()
        if (lineName.isNotEmpty()) {
            gradeByCanonicalLine[lineName]?.let { return it }
        }
        val shortName = kit.productLine?.shortName?.trim()?.lowercase().orEmpty()
        if (shortName.isNotEmpty()) {
            gradeByShortCode[shortName]?.let { return it }
        }
        return null
    }

    fun resolveGradeByAlias(token: String): GradeDescriptor? {
        val compact = CatalogSearchEngine.normalizeCompact(token)
        return if (compact.isEmpty()) null else gradeByAlias[compact]
    }
}

/**
 * Regex-free Gunpla catalog normalizer & token matcher.
 * Folds ASCII/fullwidth case and collapses model-number separators (`RX-78-2` <-> `rx782`) once at index time.
 */
object CatalogSearchEngine {

    fun isQueryWhitespace(ch: Char): Boolean {
        return ch.isWhitespace() || ch == '\u3000' || ch == '\u00A0'
    }

    fun trimQuery(raw: String): String {
        return raw.trim { isQueryWhitespace(it) }
    }

    private fun foldChar(ch: Char): Char {
        val code = ch.code
        // Fold CJK ideographic fullwidth space (U+3000) and NBSP (U+00A0) to ASCII space
        if (code == 0x3000 || code == 0x00A0) return ' '
        // Fullwidth ASCII '！' (0xFF01) .. '～' (0xFF5E) -> halfwidth 0x21..0x7E
        val half = if (code in 0xFF01..0xFF5E) (code - 0xFEE0).toChar() else ch
        return if (half in 'A'..'Z') (half.code + 32).toChar() else half
    }

    private fun isSeparator(ch: Char): Boolean {
        return isQueryWhitespace(ch) ||
            ch == '-' || ch == '_' || ch == '/' || ch == '.' ||
            ch == '·' || ch == ':' || ch == '(' || ch == ')' ||
            ch == '[' || ch == ']' || ch == '【' || ch == '】'
    }

    fun normalizeSpaced(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        var prevSpace = true
        for (i in raw.indices) {
            val c = foldChar(raw[i])
            if (isSeparator(c)) {
                if (!prevSpace) {
                    sb.append(' ')
                    prevSpace = true
                }
            } else {
                sb.append(c)
                prevSpace = false
            }
        }
        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
            sb.setLength(sb.length - 1)
        }
        return sb.toString()
    }

    fun normalizeCompact(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        for (i in raw.indices) {
            val c = foldChar(raw[i])
            if (!isSeparator(c)) {
                sb.append(c)
            }
        }
        return sb.toString()
    }

    fun indexKit(
        kit: DiscoverKitSummary,
        mediaResolver: MediaUrlResolver = MediaUrlResolver.default
    ): IndexedCatalogKit {
        val lineShort = kit.productLine?.shortName?.takeIf { it.isNotBlank() }
        val lineFull = kit.productLine?.name?.takeIf { it.isNotBlank() }
        val lineLabel = lineShort ?: lineFull ?: "KIT"
        val coverThumbUrl = mediaResolver.resolveKitCoverUrl(kit.coverImageUrl, kit.boxArtUrl)

        val gradeDescriptor = GunplaCatalogRegistry.findGradeForKit(kit)
        val rawCombined = buildString(160) {
            append(kit.name)
            if (!lineShort.isNullOrEmpty()) append(' ').append(lineShort)
            if (!lineFull.isNullOrEmpty()) append(' ').append(lineFull)
            val scale = kit.productLine?.scale
            if (!scale.isNullOrBlank()) append(' ').append(scale)
            val brandName = kit.productLine?.brand?.name
            if (!brandName.isNullOrBlank()) append(' ').append(brandName)
            val seriesName = kit.series?.name
            if (!seriesName.isNullOrBlank()) append(' ').append(seriesName)
            if (!kit.barcode.isNullOrBlank()) append(' ').append(kit.barcode)
            if (!kit.releaseDate.isNullOrBlank()) append(' ').append(kit.releaseDate)
            if (gradeDescriptor != null) {
                for (alias in gradeDescriptor.aliases) {
                    append(' ').append(alias)
                }
            }
            if (kit.pBandai) append(" p-bandai pb 限定 网限")
            if (kit.gundamBase) append(" gundam-base gb 高达基地 基地限定")
            if (kit.optionParts) append(" option-parts 配件包 武器包")
        }

        return IndexedCatalogKit(
            kit = kit,
            coverThumbUrl = coverThumbUrl,
            lineLabel = lineLabel,
            spacedSearchKey = normalizeSpaced(rawCombined),
            compactSearchKey = normalizeCompact(rawCombined)
        )
    }

    fun parseQueryTokens(rawQuery: String): List<ParsedQueryToken> {
        if (rawQuery.isEmpty()) return emptyList()
        val tokens = ArrayList<ParsedQueryToken>(4)
        var start = -1
        for (i in rawQuery.indices) {
            if (isQueryWhitespace(rawQuery[i])) {
                if (start != -1) {
                    addTokenIfValid(rawQuery.substring(start, i), tokens)
                    start = -1
                }
            } else if (start == -1) {
                start = i
            }
        }
        if (start != -1) {
            addTokenIfValid(rawQuery.substring(start), tokens)
        }
        return tokens
    }

    private fun addTokenIfValid(segment: String, out: MutableList<ParsedQueryToken>) {
        val spaced = normalizeSpaced(segment)
        val compact = normalizeCompact(segment)
        if (compact.isNotEmpty()) {
            out.add(ParsedQueryToken(raw = spaced, compact = compact))
        }
    }

    /**
     * Filters pre-indexed catalog entries in O(N * T) using pre-normalized keys
     * with zero per-item string allocations or regular expressions.
     */
    fun filterIndexedKits(
        items: List<IndexedCatalogKit>,
        rawQuery: String
    ): List<IndexedCatalogKit> {
        val tokens = parseQueryTokens(rawQuery)
        if (tokens.isEmpty() || items.isEmpty()) return items
        val matched = ArrayList<IndexedCatalogKit>(items.size)
        for (i in items.indices) {
            val entry = items[i]
            if (matchesAllTokens(entry, tokens)) {
                matched.add(entry)
            }
        }
        return matched
    }

    fun matchesAllTokens(entry: IndexedCatalogKit, tokens: List<ParsedQueryToken>): Boolean {
        for (t in tokens.indices) {
            val token = tokens[t]
            val hitSpaced = token.raw.isNotEmpty() && entry.spacedSearchKey.contains(token.raw)
            val hitCompact = !hitSpaced && entry.compactSearchKey.contains(token.compact)
            if (!hitSpaced && !hitCompact) {
                return false
            }
        }
        return true
    }
}

/**
 * Deep catalog repository coordinating filter-chip queries, bounded LRU page caching,
 * pre-normalized search indexing, and pagination deduplication.
 */
class GunplaCatalogRepository(
    private val remoteDataSource: KitRemoteDataSource = VedaApiService.instance,
    private val mediaResolver: MediaUrlResolver = MediaUrlResolver.default,
    maxCachedPages: Int = MAX_CACHED_QUERY_PAGES
) {
    companion object {
        const val MAX_CACHED_QUERY_PAGES = 16

        val instance: GunplaCatalogRepository by lazy { GunplaCatalogRepository() }
    }

    private val pageCache = BoundedLruCache<String, CatalogPageResult>(maxCachedPages)

    fun buildQuery(
        chipId: String,
        rawSearch: String = "",
        limit: Int = GunplaCatalogRegistry.DEFAULT_PAGE_SIZE,
        offset: Int = 0
    ): CatalogQuery {
        val chip = GunplaCatalogRegistry.findFilterChip(chipId)
        val trimmed = CatalogSearchEngine.trimQuery(rawSearch)
        val hasInternalWhitespace = trimmed.any { CatalogSearchEngine.isQueryWhitespace(it) }

        // If no line chip is active and the query is purely a single grade alias (e.g. "MGSD", "EG", "HGUC"),
        // promote it to a canonical product_line filter for exact catalog results.
        val singleGrade = if (chip.lines == null && trimmed.isNotEmpty() && !hasInternalWhitespace) {
            GunplaCatalogRegistry.resolveGradeByAlias(trimmed)
        } else {
            null
        }

        return CatalogQuery(
            search = if (singleGrade != null) "" else trimmed,
            lines = chip.lines ?: singleGrade?.let { listOf(it.canonicalLineName) },
            scales = chip.scales,
            series = chip.series,
            exclusivity = chip.exclusivity,
            sort = chip.sort,
            limit = limit,
            offset = offset
        )
    }

    suspend fun fetchCatalogPage(
        chipId: String,
        rawSearch: String = "",
        limit: Int = GunplaCatalogRegistry.DEFAULT_PAGE_SIZE,
        offset: Int = 0,
        forceRefresh: Boolean = false
    ): CatalogPageResult {
        val query = buildQuery(chipId, rawSearch, limit, offset)
        val key = query.cacheKey()
        if (!forceRefresh) {
            pageCache[key]?.let { return it }
        }
        val response = remoteDataSource.listKits(query)
        val indexed = ArrayList<IndexedCatalogKit>(response.items.size)
        for (item in response.items) {
            indexed.add(CatalogSearchEngine.indexKit(item, mediaResolver))
        }
        val result = CatalogPageResult(items = indexed, totalCount = response.totalCount)
        pageCache[key] = result
        return result
    }

    fun mergePages(
        existing: List<IndexedCatalogKit>,
        incoming: List<IndexedCatalogKit>
    ): List<IndexedCatalogKit> {
        if (existing.isEmpty()) return incoming
        if (incoming.isEmpty()) return existing
        val seen = HashSet<String>(existing.size + incoming.size)
        val merged = ArrayList<IndexedCatalogKit>(existing.size + incoming.size)
        for (entry in existing) {
            if (seen.add(entry.kit.id)) {
                merged.add(entry)
            }
        }
        for (entry in incoming) {
            if (seen.add(entry.kit.id)) {
                merged.add(entry)
            }
        }
        return merged
    }

    fun clearCache() {
        pageCache.clear()
    }
}
