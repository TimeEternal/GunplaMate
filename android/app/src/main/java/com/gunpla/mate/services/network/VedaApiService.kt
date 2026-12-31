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
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

const val DEFAULT_VEDA_API_URL = "https://wiqnzhocfdprwppkbxws.supabase.co"
const val DEFAULT_VEDA_API_KEY = "sb_publishable_XSxPM2w11Lm1sUwoSGcvHw_fEjWwte7"
const val DEFAULT_VEDA_MEDIA_URL = "https://wiqnzhocfdprwppkbxws.supabase.co/storage/v1/object/public"

private const val BLOCKED_WORKERS_MEDIA_ORIGIN = "https://veda-media.steepappowner.workers.dev/"
private const val DIRECT_SUPABASE_ORIGIN = "https://wiqnzhocfdprwppkbxws.supabase.co/"

fun normalizeMediaUrl(url: String): String {
    return if (url.startsWith(BLOCKED_WORKERS_MEDIA_ORIGIN)) {
        DIRECT_SUPABASE_ORIGIN + url.removePrefix(BLOCKED_WORKERS_MEDIA_ORIGIN)
    } else {
        url
    }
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

class VedaApiService private constructor() {
    companion object {
        val instance: VedaApiService by lazy { VedaApiService() }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val authMutex = Mutex()
    @Volatile
    private var accessToken: String = ""
    @Volatile
    private var anonUserId: String = ""

    private val detailCache = ConcurrentHashMap<String, KitDetail>()
    private val structureCache = ConcurrentHashMap<String, KitStructure>()
    private val stepsCache = ConcurrentHashMap<String, List<KitManualStep>>()
    private val pagesCache = ConcurrentHashMap<String, List<KitManualPage>>()

    fun getMediaUrl(path: String?, bucket: String = "kit-images", width: Int = 0): String {
        if (path.isNullOrBlank()) return ""
        if (path.startsWith("http://") || path.startsWith("https://")) {
            return normalizeMediaUrl(path)
        }
        val cleaned = path.trimStart('/')
        val resolved = if (width > 0) {
            val slashIdx = cleaned.lastIndexOf('/')
            if (slashIdx == -1) "_w$width/$cleaned.webp"
            else "${cleaned.substring(0, slashIdx)}/_w$width/${cleaned.substring(slashIdx + 1)}.webp"
        } else {
            cleaned
        }
        val encodedPath = resolved.split("/").joinToString("/") { segment ->
            URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }
        val encodedBucket = URLEncoder.encode(bucket, "UTF-8").replace("+", "%20")
        return "$DEFAULT_VEDA_MEDIA_URL/$encodedBucket/$encodedPath"
    }

    suspend fun ensureAnonymousSession(forceRefresh: Boolean = false): String {
        if (!forceRefresh && accessToken.isNotEmpty()) return accessToken
        return authMutex.withLock {
            if (!forceRefresh && accessToken.isNotEmpty()) return@withLock accessToken
            val body = """{"data":{},"gotrue_meta_security":{}}"""
            val request = Request.Builder()
                .url("$DEFAULT_VEDA_API_URL/auth/v1/signup")
                .post(body.toRequestBody(jsonMediaType))
                .header("apikey", DEFAULT_VEDA_API_KEY)
                .header("authorization", "Bearer $DEFAULT_VEDA_API_KEY")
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
        val payload = buildJsonObject {
            put("p_search", JsonPrimitive(search))
            put("p_brands", JsonNull)
            put("p_lines", if (!line.isNullOrBlank()) JsonArray(listOf(JsonPrimitive(line))) else JsonNull)
            put("p_scales", JsonNull)
            put("p_series", JsonNull)
            put("p_release_years", JsonNull)
            put("p_categories", JsonNull)
            put("p_exclusivity", JsonNull)
            put("p_sort", JsonPrimitive(sort))
            put("p_limit", JsonPrimitive(limit))
            put("p_offset", JsonPrimitive(offset))
            if (anonUserId.isNotEmpty()) {
                put("p_user_id", JsonPrimitive(anonUserId))
            }
        }
        val text = rpcRaw("get_discover_kits", payload.toString(), "", useAuth = false)
        return json.decodeFromString(text)
    }

    suspend fun getKitDetail(kitId: String, useCache: Boolean = true): KitDetail {
        if (useCache) detailCache[kitId]?.let { return it }
        val qs = "select=${encodeParam(KIT_DETAIL_SELECT)}&id=eq.${encodeParam(kitId)}"
        val request = Request.Builder()
            .url("$DEFAULT_VEDA_API_URL/rest/v1/kits?$qs")
            .get()
            .header("apikey", DEFAULT_VEDA_API_KEY)
            .header("accept", "application/vnd.pgrst.object+json")
            .header("accept-profile", "public")
            .build()
        val detail = json.decodeFromString<KitDetail>(execute(request))
        detailCache[kitId] = detail
        return detail
    }

    suspend fun getKitManualPages(kitId: String, useCache: Boolean = true): List<KitManualPage> {
        if (useCache) pagesCache[kitId]?.let { return it }
        val qs = "select=${encodeParam(KIT_SOURCE_ASSETS_SELECT)}&kit_id=eq.${encodeParam(kitId)}&order=asset_kind.asc,display_order.asc"
        val request = Request.Builder()
            .url("$DEFAULT_VEDA_API_URL/rest/v1/kit_source_assets?$qs")
            .get()
            .header("apikey", DEFAULT_VEDA_API_KEY)
            .header("accept-profile", "public")
            .build()
        val assets = json.decodeFromString<List<KitSourceAsset>>(execute(request))
        val pages = assets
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
                    url = getMediaUrl(asset.path, asset.bucket, 0),
                    thumbnailUrl = getMediaUrl(asset.path, asset.bucket, 600)
                )
            }
        pagesCache[kitId] = pages
        return pages
    }

    suspend fun getKitStructure(kitId: String, useCache: Boolean = true): KitStructure {
        if (useCache) structureCache[kitId]?.let { return it }
        val body = buildJsonObject { put("p_kit_id", JsonPrimitive(kitId)) }.toString()
        val text = rpcWithAnonRetry("get_kit_structure", body, "")
        val structure = json.decodeFromString<KitStructure>(text)
        structureCache[kitId] = structure
        return structure
    }

    suspend fun getKitManualSteps(kitId: String, useCache: Boolean = true): List<KitManualStep> {
        if (useCache) stepsCache[kitId]?.let { return it }
        val body = buildJsonObject { put("p_kit_id", JsonPrimitive(kitId)) }.toString()
        val qs = "select=${encodeParam(KIT_MANUAL_STEPS_SELECT)}"
        val text = rpcWithAnonRetry("get_kit_manual_steps", body, qs)
        val steps = json.decodeFromString<List<KitManualStep>>(text)
            .sortedBy { it.stepNumber ?: 999999 }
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
            .url("$DEFAULT_VEDA_API_URL/rest/v1/rpc/$fnName$suffix")
            .post(bodyJson.toRequestBody(jsonMediaType))
            .header("apikey", DEFAULT_VEDA_API_KEY)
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
}
