package com.gunpla.mate.services.network

import com.gunpla.mate.model.AnonymousAuthSession
import com.gunpla.mate.model.DiscoverKitsResponse
import com.gunpla.mate.model.KitDetail
import com.gunpla.mate.model.KitManualPage
import com.gunpla.mate.model.KitManualStep
import com.gunpla.mate.model.KitSourceAsset
import com.gunpla.mate.model.KitStructure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

const val DEFAULT_VEDA_API_URL = "https://wiqnzhocfdprwppkbxws.supabase.co"
const val DEFAULT_VEDA_API_KEY = "sb_publishable_XSxPM2w11Lm1sUwoSGcvHw_fEjWwte7"
const val DEFAULT_VEDA_MEDIA_URL = "https://wiqnzhocfdprwppkbxws.supabase.co/storage/v1/object/public"

/**
 * Thread-safe bounded LRU cache preventing unbounded growth of kit structures,
 * manual pages, and catalog query snapshots in long assembly sessions.
 */
class BoundedLruCache<K : Any, V : Any>(val maxEntries: Int) {
    init {
        require(maxEntries > 0) { "maxEntries must be positive" }
    }

    private val map = object : LinkedHashMap<K, V>(maxEntries + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean {
            return size > maxEntries
        }
    }

    @get:Synchronized
    val size: Int
        get() = map.size

    @Synchronized
    operator fun get(key: K): V? = map[key]

    @Synchronized
    fun put(key: K, value: V) {
        map[key] = value
    }

    @Synchronized
    operator fun set(key: K, value: V) {
        map[key] = value
    }

    @Synchronized
    fun remove(key: K): V? = map.remove(key)

    @Synchronized
    fun clear() {
        map.clear()
    }
}

/**
 * Declarative CDN / storage origin rewrite rule.
 */
data class MediaMirrorRule(
    val sourcePrefix: String,
    val targetPrefix: String
)

/**
 * Central resolver for Gunpla media assets (box art, runner photos, part crops, manual scans)
 * supporting declarative CDN mirror rules and resized WebP path derivation.
 */
class MediaUrlResolver(
    val mediaBaseUrl: String = DEFAULT_VEDA_MEDIA_URL,
    val mirrorRules: List<MediaMirrorRule> = DEFAULT_MIRROR_RULES
) {
    companion object {
        const val DEFAULT_BUCKET = "kit-images"
        const val COVER_THUMB_WIDTH = 600
        const val MANUAL_THUMB_WIDTH = 600
        const val ORIGINAL_WIDTH = 0

        private const val BLOCKED_WORKERS_MEDIA_ORIGIN = "https://veda-media.steepappowner.workers.dev/"
        private const val DIRECT_SUPABASE_ORIGIN = "https://wiqnzhocfdprwppkbxws.supabase.co/"

        val DEFAULT_MIRROR_RULES = listOf(
            MediaMirrorRule(
                sourcePrefix = BLOCKED_WORKERS_MEDIA_ORIGIN,
                targetPrefix = DIRECT_SUPABASE_ORIGIN
            )
        )

        val default = MediaUrlResolver()
    }

    private val trimmedBaseUrl: String = mediaBaseUrl.trimEnd('/')

    fun withAdditionalMirrors(vararg rules: MediaMirrorRule): MediaUrlResolver {
        return MediaUrlResolver(
            mediaBaseUrl = trimmedBaseUrl,
            mirrorRules = rules.toList() + mirrorRules
        )
    }

    fun normalizeUrl(url: String): String {
        if (url.isEmpty()) return ""
        for (rule in mirrorRules) {
            if (rule.sourcePrefix.isNotEmpty() && url.startsWith(rule.sourcePrefix)) {
                return rule.targetPrefix + url.removePrefix(rule.sourcePrefix)
            }
        }
        return url
    }

    fun resolveStorageUrl(
        path: String?,
        bucket: String = DEFAULT_BUCKET,
        width: Int = ORIGINAL_WIDTH
    ): String {
        if (path.isNullOrBlank()) return ""
        if (path.startsWith("http://") || path.startsWith("https://")) {
            return normalizeUrl(path)
        }
        val cleaned = path.trimStart('/')
        if (cleaned.isEmpty()) return ""
        val resolved = if (width > 0) {
            val slashIdx = cleaned.lastIndexOf('/')
            if (slashIdx == -1) "_w$width/$cleaned.webp"
            else "${cleaned.substring(0, slashIdx)}/_w$width/${cleaned.substring(slashIdx + 1)}.webp"
        } else {
            cleaned
        }
        val encodedPath = encodeStorageSegments(resolved)
        val encodedBucket = encodeUrlSegment(bucket)
        return "$trimmedBaseUrl/$encodedBucket/$encodedPath"
    }

    fun resolveKitCoverUrl(
        coverImageUrl: String?,
        boxArtUrl: String?,
        width: Int = COVER_THUMB_WIDTH
    ): String {
        val primary = if (!coverImageUrl.isNullOrBlank()) coverImageUrl else boxArtUrl
        return resolveStorageUrl(primary, DEFAULT_BUCKET, width)
    }

    fun resolveKitHeroUrl(
        boxArtUrl: String?,
        coverImageUrl: String?,
        width: Int = COVER_THUMB_WIDTH
    ): String {
        val primary = if (!boxArtUrl.isNullOrBlank()) boxArtUrl else coverImageUrl
        return resolveStorageUrl(primary, DEFAULT_BUCKET, width)
    }

    fun resolveRunnerImageUrl(imagePath: String?, fullImagePath: String? = null): String {
        val primary = if (!imagePath.isNullOrBlank()) imagePath else fullImagePath
        return resolveStorageUrl(primary, DEFAULT_BUCKET, ORIGINAL_WIDTH)
    }

    fun resolvePartPreviewUrl(previewImagePath: String?): String {
        return resolveStorageUrl(previewImagePath, DEFAULT_BUCKET, ORIGINAL_WIDTH)
    }

    private fun encodeStorageSegments(path: String): String {
        if ('/' !in path) return encodeUrlSegment(path)
        val parts = path.split('/')
        val sb = StringBuilder(path.length + 16)
        for (i in parts.indices) {
            if (i > 0) sb.append('/')
            sb.append(encodeUrlSegment(parts[i]))
        }
        return sb.toString()
    }

    private fun encodeUrlSegment(segment: String): String {
        return URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
    }
}

fun normalizeMediaUrl(url: String): String = MediaUrlResolver.default.normalizeUrl(url)

/**
 * Multi-dimensional catalog query contract matching Supabase `get_discover_kits` RPC.
 */
data class CatalogQuery(
    val search: String = "",
    val brands: List<String>? = null,
    val lines: List<String>? = null,
    val scales: List<String>? = null,
    val series: List<String>? = null,
    val releaseYears: List<Int>? = null,
    val categories: List<String>? = null,
    val exclusivity: List<String>? = null,
    val sort: String = "likes-desc",
    val limit: Int = 16,
    val offset: Int = 0
) {
    fun cacheKey(): String {
        val normalizedSearch = search.trim { it.isWhitespace() || it == '\u3000' || it == '\u00A0' }.lowercase()
        return buildString(96) {
            append(normalizedSearch)
            append('|').append(brands?.joinToString(",").orEmpty())
            append('|').append(lines?.joinToString(",").orEmpty())
            append('|').append(scales?.joinToString(",").orEmpty())
            append('|').append(series?.joinToString(",").orEmpty())
            append('|').append(releaseYears?.joinToString(",").orEmpty())
            append('|').append(categories?.joinToString(",").orEmpty())
            append('|').append(exclusivity?.joinToString(",").orEmpty())
            append('|').append(sort)
            append('|').append(limit)
            append('|').append(offset)
        }
    }
}

/**
 * Seam decoupling catalog/workbench repositories from raw HTTP transport for testing and mirror swapping.
 */
interface KitRemoteDataSource {
    suspend fun listKits(query: CatalogQuery): DiscoverKitsResponse
    suspend fun getKitDetail(kitId: String, useCache: Boolean = true): KitDetail
    suspend fun getKitManualPages(kitId: String, useCache: Boolean = true): List<KitManualPage>
    suspend fun getKitStructure(kitId: String, useCache: Boolean = true): KitStructure
    suspend fun getKitManualSteps(kitId: String, useCache: Boolean = true): List<KitManualStep>
}

private val KIT_DETAIL_SELECT = listOf(
    "id", "name", "slug", "release_date", "cover_image_url", "box_art_url",
    "total_parts_count", "total_pieces_count", "runner_count", "section_count",
    "product_line:product_lines(id,name,scale,short_name,brand:brands(id,name))",
    "series:series(name)"
).joinToString(",")

private val KIT_SOURCE_ASSETS_SELECT = listOf(
    "id", "kit_id", "asset_kind", "bucket", "path", "width", "height", "page_number", "display_order"
).joinToString(",")

private val KIT_MANUAL_STEPS_SELECT = listOf(
    "id", "kit_id", "step_number", "section_id", "manual_section_name",
    "page_number", "region", "image_url", "source_image_url", "part_ids", "manual_parts", "note"
).joinToString(",")

class VedaApiException(val statusCode: Int, message: String) : IOException(message)

class VedaApiService private constructor(
    val baseUrl: String = DEFAULT_VEDA_API_URL,
    val apiKey: String = DEFAULT_VEDA_API_KEY,
    val mediaResolver: MediaUrlResolver = MediaUrlResolver.default
) : KitRemoteDataSource {

    companion object {
        const val MAX_CACHED_KITS = 24
        const val HTTP_DISK_CACHE_BYTES = 32L * 1024L * 1024L

        val instance: VedaApiService by lazy { VedaApiService() }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    @Volatile
    var okHttpClient: OkHttpClient = buildHttpClient(cache = null)
        private set

    private var diskCacheConfigured = false

    private val authMutex = Mutex()
    @Volatile
    private var accessToken: String = ""
    @Volatile
    private var anonUserId: String = ""

    private val detailCache = BoundedLruCache<String, KitDetail>(MAX_CACHED_KITS)
    private val structureCache = BoundedLruCache<String, KitStructure>(MAX_CACHED_KITS)
    private val stepsCache = BoundedLruCache<String, List<KitManualStep>>(MAX_CACHED_KITS)
    private val pagesCache = BoundedLruCache<String, List<KitManualPage>>(MAX_CACHED_KITS)

    @Synchronized
    fun configureDiskCache(baseCacheDir: File) {
        if (diskCacheConfigured) return
        val httpCacheDir = File(baseCacheDir, "veda_http_cache")
        okHttpClient = buildHttpClient(Cache(httpCacheDir, HTTP_DISK_CACHE_BYTES))
        diskCacheConfigured = true
    }

    private fun buildHttpClient(cache: Cache?): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .apply {
                if (cache != null) {
                    cache(cache)
                }
            }
            .build()
    }

    fun getMediaUrl(
        path: String?,
        bucket: String = MediaUrlResolver.DEFAULT_BUCKET,
        width: Int = MediaUrlResolver.ORIGINAL_WIDTH
    ): String {
        return mediaResolver.resolveStorageUrl(path, bucket, width)
    }

    fun clearKitCache(kitId: String) {
        detailCache.remove(kitId)
        structureCache.remove(kitId)
        stepsCache.remove(kitId)
        pagesCache.remove(kitId)
    }

    suspend fun ensureAnonymousSession(forceRefresh: Boolean = false): String {
        if (!forceRefresh && accessToken.isNotEmpty()) return accessToken
        return authMutex.withLock {
            if (!forceRefresh && accessToken.isNotEmpty()) return@withLock accessToken
            val body = """{"data":{},"gotrue_meta_security":{}}"""
            val request = Request.Builder()
                .url("$baseUrl/auth/v1/signup")
                .post(body.toRequestBody(jsonMediaType))
                .header("apikey", apiKey)
                .header("authorization", "Bearer $apiKey")
                .build()
            val text = execute(request)
            val session = json.decodeFromString<AnonymousAuthSession>(text)
            if (session.accessToken.isBlank()) {
                throw VedaApiException(500, "匿名认证未返回 access_token")
            }
            accessToken = session.accessToken
            anonUserId = session.user?.id.orEmpty()
            accessToken
        }
    }

    suspend fun listKits(
        search: String = "",
        line: String? = null,
        sort: String = "likes-desc",
        limit: Int = 16,
        offset: Int = 0
    ): DiscoverKitsResponse {
        return listKits(
            CatalogQuery(
                search = search,
                lines = if (!line.isNullOrBlank()) listOf(line) else null,
                sort = sort,
                limit = limit,
                offset = offset
            )
        )
    }

    override suspend fun listKits(query: CatalogQuery): DiscoverKitsResponse {
        val payload = buildJsonObject {
            put("p_search", JsonPrimitive(query.search))
            put("p_brands", query.brands.toJsonArrayOrNull())
            put("p_lines", query.lines.toJsonArrayOrNull())
            put("p_scales", query.scales.toJsonArrayOrNull())
            put("p_series", query.series.toJsonArrayOrNull())
            put("p_release_years", query.releaseYears.toIntJsonArrayOrNull())
            put("p_categories", query.categories.toJsonArrayOrNull())
            put("p_exclusivity", query.exclusivity.toJsonArrayOrNull())
            put("p_sort", JsonPrimitive(query.sort))
            put("p_limit", JsonPrimitive(query.limit))
            put("p_offset", JsonPrimitive(query.offset))
            if (anonUserId.isNotEmpty()) {
                put("p_user_id", JsonPrimitive(anonUserId))
            }
        }
        val text = rpcRaw("get_discover_kits", payload.toString(), "", useAuth = false)
        return json.decodeFromString(text)
    }

    override suspend fun getKitDetail(kitId: String, useCache: Boolean): KitDetail {
        if (useCache) detailCache[kitId]?.let { return it }
        val qs = "select=${encodeParam(KIT_DETAIL_SELECT)}&id=eq.${encodeParam(kitId)}"
        val request = Request.Builder()
            .url("$baseUrl/rest/v1/kits?$qs")
            .get()
            .header("apikey", apiKey)
            .header("accept", "application/vnd.pgrst.object+json")
            .header("accept-profile", "public")
            .build()
        val detail = json.decodeFromString<KitDetail>(execute(request))
        detailCache[kitId] = detail
        return detail
    }

    override suspend fun getKitManualPages(kitId: String, useCache: Boolean): List<KitManualPage> {
        if (useCache) pagesCache[kitId]?.let { return it }
        val qs = "select=${encodeParam(KIT_SOURCE_ASSETS_SELECT)}&kit_id=eq.${encodeParam(kitId)}&order=asset_kind.asc,display_order.asc"
        val request = Request.Builder()
            .url("$baseUrl/rest/v1/kit_source_assets?$qs")
            .get()
            .header("apikey", apiKey)
            .header("accept-profile", "public")
            .build()
        val assets = json.decodeFromString<List<KitSourceAsset>>(execute(request))
        val pages = assets
            .asSequence()
            .filter { it.assetKind == "manual_page_image" }
            .sortedBy { it.pageNumber ?: it.displayOrder }
            .map { asset ->
                KitManualPage(
                    id = asset.id,
                    kitId = asset.kitId,
                    bucket = asset.bucket,
                    path = asset.path,
                    width = asset.width,
                    height = asset.height,
                    pageNumber = asset.pageNumber,
                    displayOrder = asset.displayOrder,
                    url = getMediaUrl(asset.path, asset.bucket, MediaUrlResolver.ORIGINAL_WIDTH),
                    thumbnailUrl = getMediaUrl(asset.path, asset.bucket, MediaUrlResolver.MANUAL_THUMB_WIDTH)
                )
            }
            .toList()
        pagesCache[kitId] = pages
        return pages
    }

    override suspend fun getKitStructure(kitId: String, useCache: Boolean): KitStructure {
        if (useCache) structureCache[kitId]?.let { return it }
        val body = buildJsonObject { put("p_kit_id", JsonPrimitive(kitId)) }.toString()
        val text = rpcWithAnonRetry("get_kit_structure", body, "")
        val structure = json.decodeFromString<KitStructure>(text)
        structureCache[kitId] = structure
        return structure
    }

    override suspend fun getKitManualSteps(kitId: String, useCache: Boolean): List<KitManualStep> {
        if (useCache) stepsCache[kitId]?.let { return it }
        val body = buildJsonObject { put("p_kit_id", JsonPrimitive(kitId)) }.toString()
        val qs = "select=${encodeParam(KIT_MANUAL_STEPS_SELECT)}"
        val text = rpcWithAnonRetry("get_kit_manual_steps", body, qs)
        val steps = json.decodeFromString<List<KitManualStep>>(text)
            .sortedBy { it.stepNumber ?: Int.MAX_VALUE }
        stepsCache[kitId] = steps
        return steps
    }

    private suspend fun rpcWithAnonRetry(fnName: String, bodyJson: String, queryString: String): String {
        ensureAnonymousSession(forceRefresh = false)
        return try {
            rpcRaw(fnName, bodyJson, queryString, useAuth = true)
        } catch (e: VedaApiException) {
            if (e.statusCode == 401) {
                ensureAnonymousSession(forceRefresh = true)
                rpcRaw(fnName, bodyJson, queryString, useAuth = true)
            } else {
                throw e
            }
        }
    }

    private suspend fun rpcRaw(
        fnName: String,
        bodyJson: String,
        queryString: String,
        useAuth: Boolean
    ): String {
        val suffix = if (queryString.isNotEmpty()) "?$queryString" else ""
        val builder = Request.Builder()
            .url("$baseUrl/rest/v1/rpc/$fnName$suffix")
            .post(bodyJson.toRequestBody(jsonMediaType))
            .header("apikey", apiKey)
            .header("content-profile", "public")
        if (useAuth && accessToken.isNotEmpty()) {
            builder.header("authorization", "Bearer $accessToken")
        }
        return execute(builder.build())
    }

    private suspend fun execute(request: Request): String = withContext(Dispatchers.IO) {
        okHttpClient.newCall(request).execute().use { response ->
            val bodyText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw VedaApiException(response.code, "请求失败 (${response.code})")
            }
            bodyText
        }
    }

    private fun encodeParam(value: String): String {
        return URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }

    private fun List<String>?.toJsonArrayOrNull(): JsonElement {
        if (this.isNullOrEmpty()) return JsonNull
        return JsonArray(this.map { JsonPrimitive(it) })
    }

    private fun List<Int>?.toIntJsonArrayOrNull(): JsonElement {
        if (this.isNullOrEmpty()) return JsonNull
        return JsonArray(this.map { JsonPrimitive(it) })
    }
}
