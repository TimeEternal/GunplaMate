package com.gunpla.mate.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.gunpla.mate.model.KitDetail
import com.gunpla.mate.model.KitManualPage
import com.gunpla.mate.model.KitManualStep
import com.gunpla.mate.model.KitRunner
import com.gunpla.mate.model.KitStructure
import com.gunpla.mate.services.build.KitStructureResolver
import com.gunpla.mate.services.network.MediaUrlResolver
import com.gunpla.mate.services.network.VedaApiService
import com.gunpla.mate.services.storage.BuildProgressStore
import com.gunpla.mate.services.storage.ProgressSnapshot
import com.gunpla.mate.theme.GunplaRadius
import com.gunpla.mate.theme.GunplaSpacing
import com.gunpla.mate.theme.LocalGunplaPalette
import com.gunpla.mate.ui.components.RunnerLocatorSheet
import com.gunpla.mate.utils.SectionLabels
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KitDetailScreen(
    kitId: String,
    initialName: String,
    initialLine: String,
    initialCoverUrl: String,
    snapshot: ProgressSnapshot,
    onBack: () -> Unit,
    onOpenWorkbench: (kitId: String, kitName: String, lineShort: String, coverUrl: String, sectionId: String, mode: String) -> Unit
) {
    val p = LocalGunplaPalette.current
    val scope = rememberCoroutineScope()

    var detail by remember(kitId) { mutableStateOf<KitDetail?>(null) }
    var structure by remember(kitId) { mutableStateOf<KitStructure?>(null) }
    var steps by remember(kitId) { mutableStateOf<List<KitManualStep>>(emptyList()) }
    var pages by remember(kitId) { mutableStateOf<List<KitManualPage>>(emptyList()) }
    var isLoading by remember(kitId) { mutableStateOf(true) }
    var errorMessage by remember(kitId) { mutableStateOf("") }
    var selectedRunner by remember { mutableStateOf<KitRunner?>(null) }

    val mediaResolver = MediaUrlResolver.default
    val lineLabel = detail?.productLine?.shortName ?: detail?.productLine?.name ?: initialLine
    val heroUrl = detail?.let {
        mediaResolver.resolveKitHeroUrl(it.boxArtUrl, it.coverImageUrl)
    } ?: initialCoverUrl
    val totalParts = KitStructureResolver.getTotalPartsCount(structure).takeIf { it > 0 } ?: (detail?.totalPartsCount ?: 0)
    val savedCutCount = snapshot.getCutCount(kitId)

    fun loadAll() {
        scope.launch {
            isLoading = true
            errorMessage = ""
            runCatching {
                coroutineScope {
                    val d = async { VedaApiService.instance.getKitDetail(kitId, true) }
                    val pg = async { VedaApiService.instance.getKitManualPages(kitId, true) }
                    d.await() to pg.await()
                }
            }.onSuccess { (det, pgs) ->
                detail = det
                pages = pgs
            }.onFailure { err ->
                if (err is CancellationException) throw err
                errorMessage = err.message ?: "加载套件详情失败"
                isLoading = false
                return@launch
            }

            runCatching { VedaApiService.instance.ensureAnonymousSession(false) }
                .onFailure {
                    if (it is CancellationException) throw it
                    errorMessage = "板件数据认证失败：${it.message}"
                }

            runCatching { VedaApiService.instance.getKitStructure(kitId, true) }
                .onSuccess { structure = it }
                .onFailure {
                    if (it is CancellationException) throw it
                    if (errorMessage.isEmpty()) errorMessage = "板件结构加载失败：${it.message}"
                }

            runCatching { VedaApiService.instance.getKitManualSteps(kitId, true) }
                .onSuccess { steps = it }
                .onFailure {
                    if (it is CancellationException) throw it
                    if (errorMessage.isEmpty()) errorMessage = "分步指引加载失败：${it.message}"
                }

            val computedLine = detail?.productLine?.shortName ?: detail?.productLine?.name ?: initialLine
            val computedHero = detail?.let {
                mediaResolver.resolveKitHeroUrl(it.boxArtUrl, it.coverImageUrl)
            } ?: initialCoverUrl
            val computedTotal = KitStructureResolver.getTotalPartsCount(structure).takeIf { it > 0 } ?: (detail?.totalPartsCount ?: 0)
            BuildProgressStore.instance.ensureKitRecord(
                kitId = kitId,
                kitName = detail?.name ?: initialName,
                lineShortName = computedLine,
                coverUrl = computedHero,
                totalParts = computedTotal,
                totalSteps = steps.size,
                totalPages = pages.size
            )
            isLoading = false
        }
    }

    LaunchedEffect(kitId) { loadAll() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            // Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.35f)
                    .background(p.navy)
            ) {
                if (heroUrl.isNotEmpty()) {
                    AsyncImage(
                        model = heroUrl,
                        contentDescription = detail?.name ?: initialName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .background(
                            Brush.verticalGradient(listOf(Color(0x8C090D12), Color.Transparent))
                        )
                )
                Box(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(start = GunplaSpacing.lg, top = GunplaSpacing.sm)
                        .size(GunplaSpacing.touchMin)
                        .clip(CircleShape)
                        .background(Color(0x8F0F172A))
                        .semantics { contentDescription = "返回首页" }
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GunplaSpacing.lg, vertical = GunplaSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(GunplaSpacing.md)
            ) {
                // Badges
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
                ) {
                    if (lineLabel.isNotEmpty()) {
                        Text(
                            text = lineLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(GunplaRadius.sm))
                                .background(p.navy)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    detail?.productLine?.scale?.takeIf { it.isNotEmpty() }?.let { scale ->
                        Text(
                            text = scale,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = p.steel,
                            modifier = Modifier
                                .clip(RoundedCornerShape(GunplaRadius.sm))
                                .background(p.steelSoft)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (!isLoading) {
                        val isStep = steps.isNotEmpty()
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isStep) p.emeraldSoft else p.steelSoft)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isStep) Icons.Rounded.FormatListNumbered else Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = if (isStep) p.emeraldText else p.steel,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = when {
                                    isStep -> "单步精拼 · ${steps.size}步"
                                    totalParts > 0 -> "说明书 + 部位找件"
                                    else -> "仅含说明书扫描页"
                                },
                                style = TextStyle(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isStep) p.emeraldText else p.steel,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }

                Text(
                    text = detail?.name ?: initialName,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.textPrimary
                )
                detail?.series?.name?.takeIf { it.isNotEmpty() }?.let { series ->
                    Text(series, fontSize = 13.sp, color = p.textSecondary)
                }

                // 4-Column Stat Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
                ) {
                    StatTile("$totalParts", "零件数", Modifier.weight(1f))
                    StatTile("${structure?.runners?.size ?: detail?.runnerCount ?: 0}", "板件", Modifier.weight(1f))
                    StatTile("${structure?.sections?.size ?: detail?.sectionCount ?: 0}", "部位", Modifier.weight(1f))
                    StatTile("${pages.size}", "说明书页", Modifier.weight(1f))
                }

                if (errorMessage.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(GunplaRadius.md))
                            .background(p.accentSoft)
                            .padding(GunplaSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
                    ) {
                        Text(errorMessage, fontSize = 13.sp, color = p.accentHighlight)
                        Row(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(p.accent)
                                .clickable { loadAll() }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("重新加载", fontSize = 13.sp, color = Color.White)
                        }
                    }
                }

                if (isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm),
                        modifier = Modifier.padding(vertical = GunplaSpacing.md)
                    ) {
                        CircularProgressIndicator(color = p.accentHighlight, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("正在同步板件与说明书数据...", fontSize = 13.sp, color = p.textSecondary)
                    }
                }

                // Runner Strip (uses RAW image URL!)
                val runners = structure?.runners.orEmpty()
                if (runners.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Layers, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(17.dp))
                            Text("板件速览（点击查看红框分布）", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
                        ) {
                            runners.forEach { runner ->
                                val st = snapshot.getRunnerStats(kitId, structure, runner.id)
                                val done = st.total > 0 && st.remaining == 0
                                val rawRunnerUrl = mediaResolver.resolveRunnerImageUrl(runner.imagePath, runner.fullImagePath)
                                Column(
                                    modifier = Modifier
                                        .width(96.dp)
                                        .clip(RoundedCornerShape(GunplaRadius.md))
                                        .background(p.card)
                                        .border(1.dp, p.border, RoundedCornerShape(GunplaRadius.md))
                                        .clickable { selectedRunner = runner }
                                        .padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(84.dp)
                                            .height(104.dp)
                                            .clip(RoundedCornerShape(GunplaRadius.sm))
                                            .background(p.surfaceSubtle)
                                    ) {
                                        if (rawRunnerUrl.isNotEmpty()) {
                                            AsyncImage(
                                                model = rawRunnerUrl,
                                                contentDescription = "板件 ${runner.label}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        if (done) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(p.emerald),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                            }
                                        }
                                    }
                                    Text("板件 ${runner.label}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, maxLines = 1)
                                    Text(
                                        text = if (done) "已清空" else "剩 ${st.remaining}/${st.total}",
                                        style = TextStyle(
                                            fontSize = 11.sp,
                                            color = if (done) p.emeraldText else p.textSecondary,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Section Progress List
                val sections = structure?.sections.orEmpty()
                if (sections.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.GridView, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(17.dp))
                            Text("部位清单", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                        }
                        sections.forEach { sec ->
                            val st = snapshot.getSectionStats(kitId, sec)
                            val done = st.total > 0 && st.remaining == 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(GunplaRadius.md))
                                    .background(p.card)
                                    .border(1.dp, p.border, RoundedCornerShape(GunplaRadius.md))
                                    .clickable {
                                        onOpenWorkbench(kitId, detail?.name ?: initialName, lineLabel, heroUrl, sec.id, "sections")
                                    }
                                    .padding(GunplaSpacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.md)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = SectionLabels.translate(sec.name),
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = p.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${st.cut} / ${st.total}",
                                            style = TextStyle(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (done) p.emeraldText else p.textSecondary,
                                                fontFeatureSettings = "tnum"
                                            )
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { if (st.total > 0) st.cut.toFloat() / st.total.toFloat() else 0f },
                                        color = if (done) p.emerald else p.accentHighlight,
                                        trackColor = p.surfaceSubtle,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape)
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Sticky Bottom CTA Dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.dockBg)
                .border(1.dp, p.border, RoundedCornerShape(0.dp))
                .navigationBarsPadding()
                .padding(horizontal = GunplaSpacing.lg, vertical = GunplaSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.md)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = when {
                        totalParts == 0 -> "资料模式"
                        savedCutCount > 0 -> "已剪进度"
                        else -> "准备就绪"
                    },
                    fontSize = 12.sp,
                    color = p.textSecondary
                )
                Text(
                    text = if (totalParts == 0) "说明书 ${pages.size} 页" else "$savedCutCount / $totalParts 件",
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, fontFeatureSettings = "tnum")
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(GunplaSpacing.dockButtonH)
                    .alpha(if (isLoading) 0.5f else 1f)
                    .clip(CircleShape)
                    .background(p.accent)
                    .clickable(enabled = !isLoading) {
                        val mode = if (steps.isEmpty() && totalParts == 0 && pages.isNotEmpty()) "pages" else ""
                        onOpenWorkbench(kitId, detail?.name ?: initialName, lineLabel, heroUrl, "", mode)
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        totalParts == 0 -> "查看说明书"
                        savedCutCount > 0 -> "继续拼装"
                        else -> "开始拼装"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }

    val runnerForSheet = selectedRunner
    if (runnerForSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedRunner = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.card,
            dragHandle = null
        ) {
            val runnerParts = remember(structure, runnerForSheet.id) {
                KitStructureResolver.getPartsOnRunner(structure, runnerForSheet.id)
            }
            RunnerLocatorSheet(
                kitId = kitId,
                runner = runnerForSheet,
                allPartsOnRunner = runnerParts,
                contextPartIds = emptyList(),
                initialFocusPartId = runnerParts.firstOrNull()?.id.orEmpty(),
                structure = structure,
                snapshot = snapshot,
                hapticsEnabled = snapshot.settings.hapticsEnabled,
                onTogglePartCut = { partId -> BuildProgressStore.instance.togglePartCut(kitId, partId) },
                onClose = { selectedRunner = null }
            )
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    val p = LocalGunplaPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(GunplaRadius.md))
            .background(p.surfaceSubtle)
            .padding(vertical = GunplaSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, fontFeatureSettings = "tnum")
        )
        Text(label, fontSize = 12.sp, color = p.textSecondary)
    }
}
