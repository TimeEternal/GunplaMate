package com.gunpla.mate.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.gunpla.mate.model.KitBuildRecord
import com.gunpla.mate.services.catalog.CatalogSearchEngine
import com.gunpla.mate.services.catalog.GunplaCatalogRegistry
import com.gunpla.mate.services.catalog.GunplaCatalogRepository
import com.gunpla.mate.services.catalog.IndexedCatalogKit
import com.gunpla.mate.services.storage.ProgressSnapshot
import com.gunpla.mate.theme.GunplaRadius
import com.gunpla.mate.theme.GunplaSpacing
import com.gunpla.mate.theme.LocalGunplaPalette
import com.gunpla.mate.ui.components.KitCardSkeleton
import com.gunpla.mate.utils.Formatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SEARCH_BAR_HEIGHT_DP = 46
private const val FILTER_CHIP_HEIGHT_DP = 38
private const val SEARCH_DEBOUNCE_MS = 320L
private const val SKELETON_CARD_COUNT = 6

private val BADGE_SCRIM_DARK = Color(0xC70F172A)
private val HERO_THUMB_BG = Color(0x1FFFFFFF)
private val HERO_PILL_BG = Color(0x2EFFFFFF)
private val HERO_TRACK_BG = Color(0x33FFFFFF)
private val HERO_PROGRESS_COLOR = Color(0xFF34D399)
private val HERO_SUBTITLE_COLOR = Color(0xFFCBD5E1)
private val HERO_PLACEHOLDER_TINT = Color(0xFF93C5FD)

private class LoadJobHolder(var job: Job? = null)

@Composable
fun HomeScreen(
    snapshot: ProgressSnapshot,
    onToggleTheme: () -> Unit,
    onOpenDetail: (kitId: String, kitName: String, lineShort: String, coverUrl: String) -> Unit,
    onResumeBuild: (record: KitBuildRecord) -> Unit,
    repository: GunplaCatalogRepository = GunplaCatalogRepository.instance
) {
    val p = LocalGunplaPalette.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val loadJobHolder = remember { LoadJobHolder() }

    var loadedKits by remember { mutableStateOf<List<IndexedCatalogKit>>(emptyList()) }
    var totalCount by remember { mutableIntStateOf(0) }
    var activeChipId by remember { mutableStateOf(GunplaCatalogRegistry.FILTER_CHIPS.first().id) }
    var searchText by remember { mutableStateOf("") }
    var syncedRemoteQuery by remember { mutableStateOf<String?>(null) }
    var requestSeq by remember { mutableLongStateOf(0L) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    fun cancelInFlightLoad(clearLoadingFlags: Boolean) {
        requestSeq++
        loadJobHolder.job?.cancel()
        loadJobHolder.job = null
        if (clearLoadingFlags) {
            isLoading = false
            isLoadingMore = false
            errorMessage = ""
        }
    }

    fun launchLoad(
        reset: Boolean,
        targetSearch: String,
        targetChipId: String,
        forceRefresh: Boolean = false,
        debounceMs: Long = 0L
    ) {
        if (!reset && (isLoadingMore || loadedKits.size >= totalCount)) return
        if (reset) {
            loadJobHolder.job?.cancel()
            isLoadingMore = false
            errorMessage = ""
        }
        val mySeq = ++requestSeq
        val trimmedQuery = CatalogSearchEngine.trimQuery(targetSearch)
        loadJobHolder.job = scope.launch {
            try {
                if (debounceMs > 0L) {
                    delay(debounceMs)
                }
                if (mySeq != requestSeq) return@launch
                if (reset) {
                    isLoading = true
                    errorMessage = ""
                } else {
                    isLoadingMore = true
                }
                val page = repository.fetchCatalogPage(
                    chipId = targetChipId,
                    rawSearch = trimmedQuery,
                    limit = GunplaCatalogRegistry.DEFAULT_PAGE_SIZE,
                    offset = if (reset) 0 else loadedKits.size,
                    forceRefresh = forceRefresh
                )
                if (mySeq != requestSeq) return@launch
                totalCount = page.totalCount
                loadedKits = if (reset) page.items else repository.mergePages(loadedKits, page.items)
                syncedRemoteQuery = "$targetChipId|$trimmedQuery"
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                if (mySeq == requestSeq) {
                    errorMessage = err.message ?: "加载模型目录失败，请检查网络连接"
                }
            } finally {
                if (mySeq == requestSeq) {
                    isLoading = false
                    isLoadingMore = false
                }
            }
        }
    }

    fun triggerImmediateLoad(reset: Boolean, forceRefresh: Boolean = false) {
        launchLoad(
            reset = reset,
            targetSearch = CatalogSearchEngine.trimQuery(searchText),
            targetChipId = activeChipId,
            forceRefresh = forceRefresh,
            debounceMs = 0L
        )
    }

    // Initial load + debounced remote search as user types
    LaunchedEffect(activeChipId, searchText) {
        val trimmed = CatalogSearchEngine.trimQuery(searchText)
        val key = "$activeChipId|$trimmed"
        if (syncedRemoteQuery == key && loadedKits.isNotEmpty()) {
            cancelInFlightLoad(clearLoadingFlags = true)
            return@LaunchedEffect
        }
        val debounce = if (trimmed.isNotEmpty() && syncedRemoteQuery != null) SEARCH_DEBOUNCE_MS else 0L
        launchLoad(
            reset = true,
            targetSearch = trimmed,
            targetChipId = activeChipId,
            forceRefresh = false,
            debounceMs = debounce
        )
    }

    // Zero-allocation instant local filtering over pre-normalized keys while remote debounce is in flight
    val trimmedSearch = CatalogSearchEngine.trimQuery(searchText)
    val isRemoteSyncedForCurrentSearch = syncedRemoteQuery == "$activeChipId|$trimmedSearch"
    val displayedKits = remember(loadedKits, trimmedSearch, isRemoteSyncedForCurrentSearch) {
        if (trimmedSearch.isEmpty() || isRemoteSyncedForCurrentSearch) {
            loadedKits
        } else {
            CatalogSearchEngine.filterIndexedKits(loadedKits, trimmedSearch)
        }
    }

    val recentBuild = snapshot.getRecentRecords().firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = GunplaSpacing.lg, vertical = GunplaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "胶匠",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.textPrimary
                )
                Text(
                    text = "GUNPLA WORKBENCH",
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.6.sp,
                        color = p.textSecondary
                    )
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(GunplaSpacing.touchMin)
                    .clip(CircleShape)
                    .background(p.card)
                    .border(1.dp, p.border, CircleShape)
                    .semantics {
                        contentDescription = if (p.isDark) "切换亮色工作台主题" else "切换暗光切割垫主题"
                    }
                    .clickable {
                        if (snapshot.settings.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleTheme()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (p.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = null,
                    tint = p.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = GunplaSpacing.lg,
                end = GunplaSpacing.lg,
                top = GunplaSpacing.xs,
                bottom = GunplaSpacing.xxl
            ),
            horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(GunplaSpacing.md),
            modifier = Modifier
                .weight(1f)
                .navigationBarsPadding()
        ) {
            // Resume Hero Card
            if (recentBuild != null) {
                item(span = { GridItemSpan(2) }, key = "resume_hero") {
                    ResumeHeroCard(record = recentBuild, onClick = { onResumeBuild(recentBuild) })
                }
            }

            // Search Bar
            item(span = { GridItemSpan(2) }, key = "search_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SEARCH_BAR_HEIGHT_DP.dp)
                        .clip(RoundedCornerShape(GunplaRadius.lg))
                        .background(p.card)
                        .border(1.dp, p.border, RoundedCornerShape(GunplaRadius.lg))
                        .padding(horizontal = GunplaSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(20.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchText.isEmpty()) {
                            Text("搜索高达型号、HG/RG/MG/MGSD、货号...", fontSize = 14.sp, color = p.textMuted)
                        }
                        BasicTextField(
                            value = searchText,
                            onValueChange = { searchText = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, color = p.textPrimary),
                            cursorBrush = SolidColor(p.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { triggerImmediateLoad(reset = true) }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchText.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable {
                                    searchText = ""
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "清除搜索", tint = p.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Quick Demo Strip
            item(span = { GridItemSpan(2) }, key = "quick_demo") {
                Column(verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.FormatListNumbered, contentDescription = null, tint = p.accentHighlight, modifier = Modifier.size(16.dp))
                        Text("快速体验两种拼装模式", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
                    ) {
                        GunplaCatalogRegistry.QUICK_DEMO_KITS.forEach { demo ->
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(GunplaRadius.md))
                                    .background(p.card)
                                    .border(1.dp, p.border, RoundedCornerShape(GunplaRadius.md))
                                    .clickable {
                                        onOpenDetail(demo.kitId, "${demo.line} ${demo.shortName}", demo.line, "")
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = demo.line,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = p.steel,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(GunplaRadius.sm))
                                            .background(p.steelSoft)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                    Text(demo.shortName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                                }
                                Text(
                                    text = demo.modeTag,
                                    style = TextStyle(fontSize = 11.sp, color = p.textSecondary, fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }
            }

            // Declarative Filter Chips
            item(span = { GridItemSpan(2) }, key = "filter_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
                ) {
                    GunplaCatalogRegistry.FILTER_CHIPS.forEach { chip ->
                        val active = chip.id == activeChipId
                        Box(
                            modifier = Modifier
                                .height(FILTER_CHIP_HEIGHT_DP.dp)
                                .clip(CircleShape)
                                .background(if (active) p.navy else p.card)
                                .border(1.dp, if (active) p.navy else p.border, CircleShape)
                                .clickable {
                                    if (activeChipId != chip.id) {
                                        activeChipId = chip.id
                                    }
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chip.label,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else p.textSecondary
                            )
                        }
                    }
                }
            }

            // Section Heading
            item(span = { GridItemSpan(2) }, key = "section_heading") {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (trimmedSearch.isNotEmpty()) "搜索结果" else "模型目录",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.textPrimary
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    val displayCount = if (isRemoteSyncedForCurrentSearch) totalCount else displayedKits.size
                    if (displayCount > 0 && !isLoading) {
                        Text(
                            text = "共 $displayCount 款",
                            style = TextStyle(fontSize = 12.sp, color = p.textSecondary, fontFeatureSettings = "tnum")
                        )
                    }
                }
            }

            // Error Recovery
            if (errorMessage.isNotEmpty() && !isLoading) {
                item(span = { GridItemSpan(2) }, key = "error_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(GunplaRadius.lg))
                            .background(p.card)
                            .border(1.dp, p.border, RoundedCornerShape(GunplaRadius.lg))
                            .padding(GunplaSpacing.xxl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(GunplaSpacing.md)
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = p.accentHighlight, modifier = Modifier.size(32.dp))
                        Text(errorMessage, fontSize = 14.sp, color = p.textSecondary)
                        Row(
                            modifier = Modifier
                                .height(GunplaSpacing.touchMin)
                                .clip(CircleShape)
                                .background(p.accent)
                                .clickable { triggerImmediateLoad(reset = true, forceRefresh = true) }
                                .padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("重新加载", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }

            // Content Grid
            if (isLoading && displayedKits.isEmpty()) {
                items(SKELETON_CARD_COUNT, key = { "skel_$it" }) {
                    KitCardSkeleton()
                }
            } else if (displayedKits.isEmpty() && errorMessage.isEmpty()) {
                item(span = { GridItemSpan(2) }, key = "empty_search") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(GunplaSpacing.xxl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(32.dp))
                        Text("未找到匹配的模型套件", fontSize = 14.sp, color = p.textSecondary)
                    }
                }
            } else {
                items(displayedKits, key = { it.kit.id }) { entry ->
                    val cutCount = snapshot.getCutCount(entry.kit.id)
                    KitCatalogCard(
                        entry = entry,
                        cutCount = cutCount,
                        onClick = {
                            onOpenDetail(entry.kit.id, entry.kit.name, entry.lineLabel, entry.coverThumbUrl)
                        }
                    )
                }

                if (isRemoteSyncedForCurrentSearch && loadedKits.size < totalCount) {
                    item(span = { GridItemSpan(2) }, key = "load_more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = GunplaSpacing.xs),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(GunplaSpacing.touchMin)
                                    .clip(CircleShape)
                                    .background(p.card)
                                    .border(1.dp, p.border, CircleShape)
                                    .clickable(enabled = !isLoadingMore) { triggerImmediateLoad(reset = false) }
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
                            ) {
                                if (isLoadingMore) {
                                    CircularProgressIndicator(color = p.textPrimary, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                }
                                Text(
                                    text = if (isLoadingMore) "正在加载更多..." else "加载更多 (${loadedKits.size}/$totalCount)",
                                    style = TextStyle(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = p.textPrimary,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumeHeroCard(record: KitBuildRecord, onClick: () -> Unit) {
    val p = LocalGunplaPalette.current
    val progress = if (record.totalParts > 0) {
        (record.cutPartIds.size.toFloat() / record.totalParts.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(GunplaRadius.xl))
            .background(p.navy)
            .clickable { onClick() }
            .padding(GunplaSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(GunplaSpacing.md)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(GunplaRadius.md))
                    .background(HERO_THUMB_BG),
                contentAlignment = Alignment.Center
            ) {
                if (record.coverUrl.isNotEmpty()) {
                    AsyncImage(
                        model = record.coverUrl,
                        contentDescription = record.kitName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(68.dp)
                    )
                } else {
                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = HERO_PLACEHOLDER_TINT, modifier = Modifier.size(24.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "继续拼装",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(HERO_PILL_BG)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                    if (record.lineShortName.isNotEmpty()) {
                        Text(record.lineShortName, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = HERO_SUBTITLE_COLOR)
                    }
                }
                Text(
                    text = record.kitName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = Formatters.formatCutProgressText(
                        record.cutPartIds.size,
                        record.totalParts,
                        record.currentStepIndex,
                        record.totalSteps,
                        record.currentPageIndex,
                        record.totalPages
                    ),
                    style = TextStyle(fontSize = 12.sp, color = HERO_SUBTITLE_COLOR, fontFeatureSettings = "tnum")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.md)
        ) {
            LinearProgressIndicator(
                progress = { progress },
                color = HERO_PROGRESS_COLOR,
                trackColor = HERO_TRACK_BG,
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(CircleShape)
            )
            Row(
                modifier = Modifier
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(p.accent)
                    .clickable { onClick() }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("继续", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun KitCatalogCard(
    entry: IndexedCatalogKit,
    cutCount: Int,
    onClick: () -> Unit
) {
    val p = LocalGunplaPalette.current
    val kit = entry.kit
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(GunplaRadius.lg))
            .background(p.card)
            .border(1.dp, p.border, RoundedCornerShape(GunplaRadius.lg))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(p.surfaceSubtle)
        ) {
            AsyncImage(
                model = entry.coverThumbUrl,
                contentDescription = kit.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Row(
                modifier = Modifier.padding(GunplaSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.lineLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(GunplaRadius.sm))
                        .background(BADGE_SCRIM_DARK)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
                if (cutCount > 0) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(GunplaRadius.sm))
                            .background(p.emerald)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                        Text(
                            text = "$cutCount",
                            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GunplaSpacing.md, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = kit.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = p.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 19.sp,
                modifier = Modifier.height(38.dp)
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (kit.totalPartsCount > 0) "${kit.totalPartsCount} 零件" else "仅说明书",
                    style = TextStyle(fontSize = 12.sp, color = p.textSecondary, fontFeatureSettings = "tnum")
                )
                Spacer(modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(15.dp))
            }
        }
    }
}
