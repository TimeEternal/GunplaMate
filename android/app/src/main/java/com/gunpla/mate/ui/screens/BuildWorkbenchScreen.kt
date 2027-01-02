package com.gunpla.mate.ui.screens

import android.app.Activity
import android.view.WindowManager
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gunpla.mate.model.KitManualPage
import com.gunpla.mate.model.KitManualStep
import com.gunpla.mate.model.KitRunner
import com.gunpla.mate.model.KitStructure
import com.gunpla.mate.model.ManualStepRegion
import com.gunpla.mate.model.ResolvedPartItem
import com.gunpla.mate.services.build.KitStructureResolver
import com.gunpla.mate.services.network.VedaApiService
import com.gunpla.mate.services.storage.BuildProgressStore
import com.gunpla.mate.services.storage.ProgressSnapshot
import com.gunpla.mate.theme.GunplaRadius
import com.gunpla.mate.theme.GunplaSpacing
import com.gunpla.mate.theme.LocalGunplaPalette
import com.gunpla.mate.ui.components.ManualPageSheet
import com.gunpla.mate.ui.components.PartCard
import com.gunpla.mate.ui.components.RunnerLocatorSheet
import com.gunpla.mate.ui.components.StepPickerSheet
import com.gunpla.mate.ui.components.WorkbenchSkeleton
import com.gunpla.mate.ui.components.ZoomableManualView
import com.gunpla.mate.utils.Formatters
import com.gunpla.mate.utils.SectionLabels
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object WorkbenchMode {
    const val STEPS = "steps"
    const val SECTIONS = "sections"
    const val PAGES = "pages"
}

private const val TIMER_PERSIST_INTERVAL_SEC = 10
private const val TOAST_DISMISS_MS = 1600L

private val SECTION_TAG_SCRIM = Color(0xE01E3A5F)
private val FLOATING_ACTION_SCRIM = Color(0xC70F172A)
private val TOAST_SCRIM = Color(0xE00F172A)

private sealed interface ActiveSheet {
    data class Runner(
        val runner: KitRunner,
        val contextPartIds: List<String>,
        val initialFocusPartId: String
    ) : ActiveSheet

    data object Picker : ActiveSheet

    data class ManualPage(
        val title: String,
        val imageUrl: String,
        val region: ManualStepRegion?
    ) : ActiveSheet
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuildWorkbenchScreen(
    kitId: String,
    kitName: String,
    lineShortName: String,
    coverUrl: String,
    initialSectionId: String,
    initialMode: String,
    snapshot: ProgressSnapshot,
    onBack: () -> Unit
) {
    val p = LocalGunplaPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val store = BuildProgressStore.instance
    val settings = snapshot.settings

    var structure by remember(kitId) { mutableStateOf<KitStructure?>(null) }
    var steps by remember(kitId) { mutableStateOf<List<KitManualStep>>(emptyList()) }
    var pages by remember(kitId) { mutableStateOf<List<KitManualPage>>(emptyList()) }
    var isLoading by remember(kitId) { mutableStateOf(true) }
    var errorMessage by remember(kitId) { mutableStateOf("") }

    var activeMode by remember(kitId) { mutableStateOf(WorkbenchMode.STEPS) }
    var currentStepIndex by remember(kitId) { mutableIntStateOf(0) }
    var currentPageIndex by remember(kitId) { mutableIntStateOf(0) }
    var activeSectionId by remember(kitId) { mutableStateOf("") }
    var elapsedSeconds by remember(kitId) { mutableIntStateOf(0) }
    var quickToast by remember { mutableStateOf("") }
    var activeSheet by remember { mutableStateOf<ActiveSheet?>(null) }

    // Keep screen on management
    DisposableEffect(settings.autoKeepScreenOn) {
        val window = (context as? Activity)?.window
        if (settings.autoKeepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Live 1s timer persisted every 10s
    LaunchedEffect(kitId, isLoading) {
        if (isLoading) return@LaunchedEffect
        var unsaved = 0
        while (true) {
            delay(1000L)
            elapsedSeconds++
            unsaved++
            if (unsaved >= TIMER_PERSIST_INTERVAL_SEC) {
                store.addElapsedSeconds(kitId, unsaved)
                unsaved = 0
            }
        }
    }

    // Clear toast automatically
    LaunchedEffect(quickToast) {
        if (quickToast.isNotEmpty()) {
            delay(TOAST_DISMISS_MS)
            quickToast = ""
        }
    }

    fun loadData() {
        scope.launch {
            isLoading = true
            errorMessage = ""
            runCatching {
                coroutineScope {
                    val s = async { VedaApiService.instance.getKitStructure(kitId, true) }
                    val st = async { VedaApiService.instance.getKitManualSteps(kitId, true) }
                    val pg = async { VedaApiService.instance.getKitManualPages(kitId, true) }
                    Triple(s.await(), st.await(), pg.await())
                }
            }.onSuccess { (struct, stps, pgs) ->
                structure = struct
                steps = stps
                pages = pgs
                val totalParts = KitStructureResolver.getTotalPartsCount(struct)
                val rec = store.ensureKitRecord(
                    kitId = kitId,
                    kitName = kitName,
                    lineShortName = lineShortName,
                    coverUrl = coverUrl,
                    totalParts = totalParts,
                    totalSteps = stps.size,
                    totalPages = pgs.size
                )
                elapsedSeconds = rec.elapsedSeconds
                activeMode = when {
                    initialMode.isNotEmpty() -> initialMode
                    stps.isNotEmpty() -> WorkbenchMode.STEPS
                    totalParts > 0 -> WorkbenchMode.SECTIONS
                    else -> WorkbenchMode.PAGES
                }
                currentStepIndex = rec.currentStepIndex.coerceIn(0, maxOf(0, stps.size - 1))
                currentPageIndex = rec.currentPageIndex.coerceIn(0, maxOf(0, pgs.size - 1))
                activeSectionId = when {
                    initialSectionId.isNotEmpty() -> initialSectionId
                    rec.currentSectionId.isNotEmpty() -> rec.currentSectionId
                    struct.sections.isNotEmpty() -> struct.sections.first().id
                    else -> ""
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                errorMessage = err.message ?: "加载拼装工作台失败"
            }
            isLoading = false
        }
    }

    LaunchedEffect(kitId) { loadData() }

    val currentStep = steps.getOrNull(currentStepIndex.coerceIn(0, maxOf(0, steps.size - 1)))
    val currentPage = pages.getOrNull(currentPageIndex.coerceIn(0, maxOf(0, pages.size - 1)))
    val activeSection = KitStructureResolver.findSectionById(structure, activeSectionId)
        ?: structure?.sections?.firstOrNull()
    val cutSet = snapshot.getCutSet(kitId)

    val activeItems = remember(activeMode, structure, currentStep, activeSection) {
        if (activeMode == WorkbenchMode.STEPS) KitStructureResolver.resolveStepParts(structure, currentStep)
        else KitStructureResolver.resolveSectionParts(structure, activeSection)
    }

    fun openRunnerFor(runnerId: String, contextItems: List<ResolvedPartItem>, focusId: String) {
        val runner = KitStructureResolver.findRunnerById(structure, runnerId) ?: return
        val ctxIds = contextItems.filter { it.part.runnerId == runnerId }.map { it.part.id }
        val resolvedFocus = focusId.ifEmpty {
            ctxIds.firstOrNull { it !in cutSet } ?: ctxIds.firstOrNull().orEmpty()
        }
        activeSheet = ActiveSheet.Runner(runner, ctxIds, resolvedFocus)
    }

    fun stepPrev() {
        if (activeMode == WorkbenchMode.STEPS && currentStepIndex > 0) {
            currentStepIndex--
            store.updatePosition(kitId, currentStepIndex, currentPageIndex, activeSectionId)
        } else if (activeMode != WorkbenchMode.STEPS && currentPageIndex > 0) {
            currentPageIndex--
            store.updatePosition(kitId, currentStepIndex, currentPageIndex, activeSectionId)
        }
    }

    fun stepNext() {
        if (activeMode == WorkbenchMode.STEPS && currentStepIndex < steps.size - 1) {
            currentStepIndex++
            store.updatePosition(kitId, currentStepIndex, currentPageIndex, activeSectionId)
        } else if (activeMode != WorkbenchMode.STEPS && currentPageIndex < pages.size - 1) {
            currentPageIndex++
            store.updatePosition(kitId, currentStepIndex, currentPageIndex, activeSectionId)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(p.bg)
        ) {
            // Top Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.dockBg)
                    .border(1.dp, p.border, RoundedCornerShape(0.dp))
                    .statusBarsPadding()
                    .padding(horizontal = GunplaSpacing.md, vertical = GunplaSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(p.surfaceSubtle)
                        .semantics { contentDescription = "返回详情页" }
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(20.dp))
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(kitName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = p.textSecondary, modifier = Modifier.size(12.dp))
                        Text(
                            text = Formatters.formatDurationCompact(elapsedSeconds),
                            style = TextStyle(fontSize = 11.sp, color = p.textSecondary, fontFeatureSettings = "tnum")
                        )
                    }
                }

                ToolbarToggle(
                    active = settings.autoKeepScreenOn,
                    activeBg = p.emeraldSoft,
                    activeTint = p.emeraldText,
                    desc = if (settings.autoKeepScreenOn) "已开启屏幕常亮" else "开启屏幕常亮",
                    icon = Icons.Rounded.StayCurrentPortrait,
                    onClick = {
                        val next = !settings.autoKeepScreenOn
                        store.updateSettings { it.copy(autoKeepScreenOn = next) }
                        quickToast = if (next) "已开启屏幕常亮" else "已关闭屏幕常亮"
                    }
                )
                ToolbarToggle(
                    active = settings.isLeftHanded,
                    activeBg = p.steelSoft,
                    activeTint = p.steel,
                    desc = if (settings.isLeftHanded) "切换右手模式" else "切换左手模式",
                    icon = Icons.Rounded.BackHand,
                    onClick = {
                        val next = !settings.isLeftHanded
                        store.updateSettings { it.copy(isLeftHanded = next) }
                        quickToast = if (next) "已切换为左手操作布局" else "已切换为右手操作布局"
                    }
                )
                ToolbarToggle(
                    active = false,
                    activeBg = p.surfaceSubtle,
                    activeTint = p.textPrimary,
                    desc = if (p.isDark) "切换亮色主题" else "切换暗光切割垫主题",
                    icon = if (p.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    onClick = {
                        val next = !settings.isDarkMode
                        store.updateSettings { it.copy(isDarkMode = next) }
                        quickToast = if (next) "已切换为暗光切割垫主题" else "已切换为亮色工作台主题"
                    }
                )
            }

            if (isLoading) {
                WorkbenchSkeleton(modifier = Modifier.weight(1f))
            } else if (errorMessage.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(GunplaSpacing.xxl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = p.accentHighlight, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(GunplaSpacing.md))
                    Text(errorMessage, fontSize = 14.sp, color = p.textSecondary)
                    Spacer(modifier = Modifier.height(GunplaSpacing.md))
                    Box(
                        modifier = Modifier
                            .height(GunplaSpacing.touchMin)
                            .clip(CircleShape)
                            .background(p.accent)
                            .clickable { loadData() }
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("重新加载", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            } else {
                // Mode Segment Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = GunplaSpacing.lg, vertical = GunplaSpacing.sm)
                        .clip(CircleShape)
                        .background(p.surfaceSubtle)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (steps.isNotEmpty()) {
                        ModeSegment("单步精拼", activeMode == WorkbenchMode.STEPS, Modifier.weight(1f)) { activeMode = WorkbenchMode.STEPS }
                    }
                    ModeSegment("部位板件", activeMode == WorkbenchMode.SECTIONS, Modifier.weight(1f)) { activeMode = WorkbenchMode.SECTIONS }
                    ModeSegment("整本说明书", activeMode == WorkbenchMode.PAGES, Modifier.weight(1f)) { activeMode = WorkbenchMode.PAGES }
                }

                when (activeMode) {
                    WorkbenchMode.STEPS -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.44f)
                                .border(1.dp, p.border, RoundedCornerShape(0.dp))
                        ) {
                            val stepImg = currentStep?.imageUrl?.takeIf { it.isNotEmpty() }
                                ?: currentStep?.sourceImageUrl.orEmpty()
                            ZoomableManualView(
                                imageUrl = stepImg,
                                highlightRegion = if (currentStep?.imageUrl.isNullOrEmpty()) currentStep?.region else null,
                                showHint = false
                            )
                            val sec = KitStructureResolver.findSectionById(structure, currentStep?.sectionId)
                            if (sec != null) {
                                Text(
                                    text = SectionLabels.translate(sec.name),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(GunplaSpacing.md)
                                        .clip(CircleShape)
                                        .background(SECTION_TAG_SCRIM)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (currentStep != null && (currentStep.pageNumber != null || !currentStep.sourceImageUrl.isNullOrEmpty())) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(GunplaSpacing.md)
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .background(FLOATING_ACTION_SCRIM)
                                        .clickable {
                                            val pageUrl = currentStep.sourceImageUrl?.takeIf { it.isNotEmpty() }
                                                ?: pages.firstOrNull { it.pageNumber == currentStep.pageNumber }?.url
                                                ?: currentStep.imageUrl.orEmpty()
                                            val title = if (currentStep.pageNumber != null) {
                                                "说明书第 ${currentStep.pageNumber} 页 · 原页位置"
                                            } else "说明书原页"
                                            activeSheet = ActiveSheet.ManualPage(title, pageUrl, currentStep.region)
                                        }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = if (currentStep.pageNumber != null) "第 ${currentStep.pageNumber} 页 · 原页" else "查看原页",
                                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color.White, fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                        }

                        PartsPanel(
                            label = "本步零件",
                            items = activeItems,
                            emptyText = "本步为部件组合/组装步骤，无需新剪零件，可直接对照图纸拼装。",
                            structure = structure,
                            snapshot = snapshot,
                            cutSet = cutSet,
                            onLocateRunner = { rid, focus -> openRunnerFor(rid, activeItems, focus) },
                            onToggleCut = { item ->
                                val nowCut = store.togglePartCut(kitId, item.part.id)
                                if (nowCut && settings.hapticsEnabled &&
                                    KitStructureResolver.allPartsCut(cutSet + item.part.id, activeItems)
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            },
                            modifier = Modifier.weight(0.56f)
                        )
                    }

                    WorkbenchMode.SECTIONS -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.40f)
                                .border(1.dp, p.border, RoundedCornerShape(0.dp))
                        ) {
                            ZoomableManualView(imageUrl = currentPage?.url.orEmpty(), showHint = false)
                            if (currentPage != null) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(GunplaSpacing.md)
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .background(FLOATING_ACTION_SCRIM)
                                        .clickable {
                                            activeSheet = ActiveSheet.ManualPage(
                                                "说明书第 ${currentPageIndex + 1} / ${pages.size} 页",
                                                currentPage.url,
                                                null
                                            )
                                        }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = "全屏 · ${currentPageIndex + 1}/${pages.size}",
                                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color.White, fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                        }

                        val secs = structure?.sections.orEmpty()
                        if (secs.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = GunplaSpacing.lg, vertical = GunplaSpacing.sm),
                                horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
                            ) {
                                secs.forEach { sec ->
                                    val st = snapshot.getSectionStats(kitId, sec)
                                    val active = sec.id == activeSection?.id
                                    val done = st.total > 0 && st.remaining == 0
                                    Row(
                                        modifier = Modifier
                                            .height(36.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    active -> p.navy
                                                    done -> p.emeraldSoft
                                                    else -> p.card
                                                }
                                            )
                                            .border(1.dp, if (active) p.navy else p.border, CircleShape)
                                            .clickable {
                                                activeSectionId = sec.id
                                                store.updatePosition(kitId, currentStepIndex, currentPageIndex, sec.id)
                                            }
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (done) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = if (active) Color.White else p.emeraldText,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                        Text(
                                            text = "${SectionLabels.shortZh(sec.name)} ${st.cut}/${st.total}",
                                            style = TextStyle(
                                                fontSize = 12.sp,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                color = when {
                                                    active -> Color.White
                                                    done -> p.emeraldText
                                                    else -> p.textSecondary
                                                },
                                                fontFeatureSettings = "tnum"
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        PartsPanel(
                            label = "本部位零件",
                            items = activeItems,
                            emptyText = "该部位暂无零件记录，可切换其他部位或直接翻阅说明书。",
                            structure = structure,
                            snapshot = snapshot,
                            cutSet = cutSet,
                            onLocateRunner = { rid, focus -> openRunnerFor(rid, activeItems, focus) },
                            onToggleCut = { item -> store.togglePartCut(kitId, item.part.id) },
                            modifier = Modifier.weight(0.60f)
                        )
                    }

                    else -> {
                        ZoomableManualView(
                            imageUrl = currentPage?.url.orEmpty(),
                            hintText = "双指缩放 / 双击放大说明书",
                            showHint = true,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }

                // Bottom Thumb Dock (supports left/right mirroring)
                val isSteps = activeMode == WorkbenchMode.STEPS
                val prevEnabled = if (isSteps) currentStepIndex > 0 else currentPageIndex > 0
                val nextEnabled = if (isSteps) currentStepIndex < steps.size - 1 else currentPageIndex < pages.size - 1

                val prevBtn: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier
                            .height(GunplaSpacing.dockButtonH)
                            .alpha(if (prevEnabled) 1f else 0.4f)
                            .clip(CircleShape)
                            .background(p.surfaceSubtle)
                            .border(1.dp, p.border, CircleShape)
                            .clickable(enabled = prevEnabled) { stepPrev() }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(18.dp))
                        Text(if (isSteps) "上一步" else "上一页", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
                    }
                }

                val pickerBtn: @Composable (Modifier) -> Unit = { mod ->
                    Row(
                        modifier = mod
                            .height(GunplaSpacing.dockButtonH)
                            .clip(CircleShape)
                            .background(p.card)
                            .border(1.dp, p.border, CircleShape)
                            .clickable { activeSheet = ActiveSheet.Picker },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isSteps) {
                                "第 ${currentStepIndex + 1} / ${maxOf(1, steps.size)} 步"
                            } else {
                                "第 ${currentPageIndex + 1} / ${maxOf(1, pages.size)} 页"
                            },
                            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, fontFeatureSettings = "tnum")
                        )
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
                    }
                }

                val nextBtn: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier
                            .height(GunplaSpacing.dockButtonH)
                            .alpha(if (nextEnabled) 1f else 0.4f)
                            .clip(CircleShape)
                            .background(p.accent)
                            .clickable(enabled = nextEnabled) { stepNext() }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(if (isSteps) "下一步" else "下一页", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.dockBg)
                        .border(1.dp, p.border, RoundedCornerShape(0.dp))
                        .navigationBarsPadding()
                        .padding(horizontal = GunplaSpacing.lg, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (settings.isLeftHanded) {
                        nextBtn()
                        pickerBtn(Modifier.weight(1f))
                        prevBtn()
                    } else {
                        prevBtn()
                        pickerBtn(Modifier.weight(1f))
                        nextBtn()
                    }
                }
            }
        }

        // Non-blocking toast
        if (quickToast.isNotEmpty()) {
            Text(
                text = quickToast,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 60.dp)
                    .clip(CircleShape)
                    .background(TOAST_SCRIM)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
    }

    // Single unified ModalBottomSheet
    val currentSheet = activeSheet
    if (currentSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.card,
            dragHandle = null
        ) {
            when (currentSheet) {
                is ActiveSheet.Runner -> {
                    val runnerParts = remember(structure, currentSheet.runner.id) {
                        KitStructureResolver.getPartsOnRunner(structure, currentSheet.runner.id)
                    }
                    RunnerLocatorSheet(
                        kitId = kitId,
                        runner = currentSheet.runner,
                        allPartsOnRunner = runnerParts,
                        contextPartIds = currentSheet.contextPartIds,
                        initialFocusPartId = currentSheet.initialFocusPartId,
                        structure = structure,
                        snapshot = snapshot,
                        hapticsEnabled = settings.hapticsEnabled,
                        onTogglePartCut = { partId -> store.togglePartCut(kitId, partId) },
                        onClose = { activeSheet = null }
                    )
                }

                is ActiveSheet.Picker -> {
                    StepPickerSheet(
                        isStepMode = activeMode == WorkbenchMode.STEPS,
                        steps = steps,
                        pages = pages,
                        currentStepIndex = currentStepIndex,
                        currentPageIndex = currentPageIndex,
                        onSelectStep = { idx ->
                            currentStepIndex = idx
                            store.updatePosition(kitId, idx, currentPageIndex, activeSectionId)
                            activeSheet = null
                        },
                        onSelectPage = { idx ->
                            currentPageIndex = idx
                            store.updatePosition(kitId, currentStepIndex, idx, activeSectionId)
                            activeSheet = null
                        },
                        onClose = { activeSheet = null }
                    )
                }

                is ActiveSheet.ManualPage -> {
                    ManualPageSheet(
                        title = currentSheet.title,
                        imageUrl = currentSheet.imageUrl,
                        highlightRegion = currentSheet.region,
                        onClose = { activeSheet = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolbarToggle(
    active: Boolean,
    activeBg: Color,
    activeTint: Color,
    desc: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val p = LocalGunplaPalette.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (active) activeBg else p.surfaceSubtle)
            .semantics { contentDescription = desc }
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) activeTint else p.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ModeSegment(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalGunplaPalette.current
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(if (active) p.navy else Color.Transparent)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) Color.White else p.textSecondary
        )
    }
}

@Composable
private fun PartsPanel(
    label: String,
    items: List<ResolvedPartItem>,
    emptyText: String,
    structure: KitStructure?,
    snapshot: ProgressSnapshot,
    cutSet: Set<String>,
    onLocateRunner: (runnerId: String, focusPartId: String) -> Unit,
    onToggleCut: (ResolvedPartItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalGunplaPalette.current
    val cutCount = remember(cutSet, items) { KitStructureResolver.countCutInList(cutSet, items) }
    val allCut = items.isEmpty() || cutCount == items.size
    val shortcuts = remember(cutSet, items) { KitStructureResolver.buildRunnerShortcuts(cutSet, items) }
    // Single-pass runner stats map eliminates O(visibleRows * totalParts) scans
    val runnerStatsById = remember(structure, cutSet) {
        KitStructureResolver.computeAllRunnerStats(structure, cutSet)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = GunplaSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GunplaSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
        ) {
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
            if (items.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (allCut) p.emeraldSoft else p.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (allCut) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = p.emeraldText, modifier = Modifier.size(12.dp))
                    }
                    Text(
                        text = "$cutCount / ${items.size}",
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (allCut) p.emeraldText else p.accentHighlight,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
        }

        if (shortcuts.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = GunplaSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
            ) {
                shortcuts.forEach { rc ->
                    val done = rc.uncutCount == 0
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(if (done) p.emeraldSoft else p.steelSoft)
                            .clickable { onLocateRunner(rc.runnerId, "") }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (done) Icons.Rounded.Check else Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = if (done) p.emeraldText else p.steel,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "板件 ${rc.runnerLabel} · ${rc.count}件",
                            style = TextStyle(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (done) p.emeraldText else p.steel,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = GunplaSpacing.lg, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
        ) {
            if (items.isEmpty()) {
                item(key = "empty_parts") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(GunplaRadius.lg))
                            .background(p.card)
                            .border(1.dp, p.border, RoundedCornerShape(GunplaRadius.lg))
                            .padding(GunplaSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.md)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = p.steel, modifier = Modifier.size(24.dp))
                        Text(emptyText, fontSize = 13.sp, color = p.textSecondary)
                    }
                }
            } else {
                items(items, key = { it.part.id }) { item ->
                    val remaining = item.part.runnerId?.let { rid ->
                        runnerStatsById[rid]?.remaining
                    } ?: -1
                    PartCard(
                        item = item,
                        isCut = item.part.id in cutSet,
                        isLeftHanded = snapshot.settings.isLeftHanded,
                        hapticsEnabled = snapshot.settings.hapticsEnabled,
                        runnerRemaining = remaining,
                        onLocate = { target ->
                            target.part.runnerId?.let { rid -> onLocateRunner(rid, target.part.id) }
                        },
                        onToggleCut = onToggleCut
                    )
                }
            }
        }
    }
}
