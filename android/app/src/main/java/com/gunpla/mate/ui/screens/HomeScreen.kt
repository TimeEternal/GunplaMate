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
import com.gunpla.mate.model.DiscoverKitSummary
import com.gunpla.mate.model.KitBuildRecord
import com.gunpla.mate.services.network.VedaApiService
import com.gunpla.mate.services.storage.ProgressSnapshot
import com.gunpla.mate.theme.GunplaRadius
import com.gunpla.mate.theme.GunplaSpacing
import com.gunpla.mate.theme.LocalGunplaPalette
import com.gunpla.mate.ui.components.KitCardSkeleton
import com.gunpla.mate.utils.Formatters
import kotlinx.coroutines.launch

private data class FilterChipItem(val id: String, val label: String, val sort: String, val line: String?)
private data class QuickDemoKit(val kitId: String, val shortName: String, val line: String, val modeTag: String)

private val FILTER_CHIPS = listOf(
    FilterChipItem("trending", "热门精选", "likes-desc", null),
    FilterChipItem("hg", "HG", "likes-desc", "High Grade"),
    FilterChipItem("rg", "RG", "likes-desc", "Real Grade"),
    FilterChipItem("mg", "MG", "likes-desc", "Master Grade"),
    FilterChipItem("pg", "PG", "likes-desc", "Perfect Grade"),
    FilterChipItem("parts", "零件最多", "parts-most", null),
    FilterChipItem("newest", "最新发售", "date-newest", null)
)

private val QUICK_DEMO_KITS = listOf(
    QuickDemoKit("adf8d706-6c65-4cf1-8790-44d1279eade2", "异灵高达", "HG", "单步精拼 · 90步"),
    QuickDemoKit("bfc5977c-1632-4626-a5b0-036b6113221a", "风灵高达", "HG", "单步精拼 · 74步"),
    QuickDemoKit("d5fec08e-7c2d-475e-99cf-cabcafb05752", "海牛高达", "RG", "说明书 + 部位"),
    QuickDemoKit("07f9b098-fb6d-4985-ab92-62d49cbbbe72", "元祖 2.0", "RG", "说明书 + 部位")
)

private const val PAGE_SIZE = 16

@Composable
fun HomeScreen(
    snapshot: ProgressSnapshot,
    onToggleTheme: () -> Unit,
    onOpenDetail: (kitId: String, kitName: String, lineShort: String, coverUrl: String) -> Unit,
    onResumeBuild: (record: KitBuildRecord) -> Unit
) {
    val p = LocalGunplaPalette.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var kits by remember { mutableStateOf<List<DiscoverKitSummary>>(emptyList()) }
    var totalCount by remember { mutableIntStateOf(0) }
    var activeChipId by remember { mutableStateOf("trending") }
    var searchText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    fun loadKits(reset: Boolean) {
        scope.launch {
            if (reset) {
                isLoading = true
                errorMessage = ""
            } else {
                if (isLoadingMore || kits.size >= totalCount) return@launch
                isLoadingMore = true
            }
            val chip = FILTER_CHIPS.firstOrNull { it.id == activeChipId } ?: FILTER_CHIPS.first()
            runCatching {
                VedaApiService.instance.listKits(
                    search = searchText.trim(),
                    line = chip.line,
                    sort = chip.sort,
                    limit = PAGE_SIZE,
                    offset = if (reset) 0 else kits.size
                )
            }.onSuccess { res ->
                totalCount = res.totalCount
                kits = if (reset) res.items else kits + res.items
            }.onFailure { err ->
                errorMessage = err.message ?: "加载模型目录失败，请检查网络连接"
            }
            isLoading = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(Unit) {
        loadKits(reset = true)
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
                        .height(46.dp)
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
                            Text("搜索高达型号、HG/RG/MG、货号...", fontSize = 14.sp, color = p.textMuted)
                        }
                        BasicTextField(
                            value = searchText,
                            onValueChange = { searchText = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, color = p.textPrimary),
                            cursorBrush = SolidColor(p.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { loadKits(reset = true) }),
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
                                    loadKits(reset = true)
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
                        QUICK_DEMO_KITS.forEach { demo ->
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

            // Filter Chips
            item(span = { GridItemSpan(2) }, key = "filter_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
                ) {
                    FILTER_CHIPS.forEach { chip ->
                        val active = chip.id == activeChipId
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(if (active) p.navy else p.card)
                                .border(1.dp, if (active) p.navy else p.border, CircleShape)
                                .clickable {
                                    activeChipId = chip.id
                                    loadKits(reset = true)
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
                        text = if (searchText.trim().isNotEmpty()) "搜索结果" else "模型目录",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.textPrimary
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (totalCount > 0 && !isLoading) {
                        Text(
                            text = "共 $totalCount 款",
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
                                .clickable { loadKits(reset = true) }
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
            if (isLoading) {
                items(6, key = { "skel_$it" }) {
                    KitCardSkeleton()
                }
            } else if (kits.isEmpty() && errorMessage.isEmpty()) {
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
                items(kits, key = { it.id }) { kit ->
                    val coverUrl = VedaApiService.instance.getMediaUrl(kit.coverImageUrl ?: kit.boxArtUrl, "kit-images", 600)
                    val lineLabel = kit.productLine?.shortName ?: kit.productLine?.name ?: "KIT"
                    val cutCount = snapshot.getCutCount(kit.id)
                    KitCatalogCard(
                        kit = kit,
                        coverUrl = coverUrl,
                        lineLabel = lineLabel,
                        cutCount = cutCount,
                        onClick = { onOpenDetail(kit.id, kit.name, lineLabel, coverUrl) }
                    )
                }

                if (kits.size < totalCount) {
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
                                    .clickable { loadKits(reset = false) }
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
                            ) {
                                if (isLoadingMore) {
                                    CircularProgressIndicator(color = p.textPrimary, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                }
                                Text(
                                    text = if (isLoadingMore) "正在加载更多..." else "加载更多 (${kits.size}/$totalCount)",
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
                    .background(Color(0x1FFFFFFF)),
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
                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = Color(0xFF93C5FD), modifier = Modifier.size(24.dp))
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
                            .background(Color(0x2EFFFFFF))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                    if (record.lineShortName.isNotEmpty()) {
                        Text(record.lineShortName, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color(0xFFCBD5E1))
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
                    style = TextStyle(fontSize = 12.sp, color = Color(0xFFCBD5E1), fontFeatureSettings = "tnum")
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
                color = Color(0xFF34D399),
                trackColor = Color(0x33FFFFFF),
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
    kit: DiscoverKitSummary,
    coverUrl: String,
    lineLabel: String,
    cutCount: Int,
    onClick: () -> Unit
) {
    val p = LocalGunplaPalette.current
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
                model = coverUrl,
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
                    text = lineLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(GunplaRadius.sm))
                        .background(Color(0xC70F172A))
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
