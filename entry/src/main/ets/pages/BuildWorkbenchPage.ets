import { common } from '@kit.AbilityKit';
import { AppState, MotionTokens, Radius, Spacing, TypeScale } from '../theme/GunplaTheme';
import { formatDurationCompact } from '../utils/Formatters';
import { HapticHelper, WindowHelper } from '../services/harmony/HapticsAndWindow';
import { shortSectionZh, translateSectionName } from '../utils/SectionLabels';
import { KitStructureResolver } from '../services/build/KitStructureResolver';
import {
  KitManualPage,
  KitManualStep,
  KitRunner,
  KitSection,
  KitSectionPart,
  KitStructure,
  ManualStepRegion,
  ResolvedPartItem,
  RunnerShortcutChip,
  RunnerStats,
  SectionStats,
  WorkbenchRouteParam
} from '../model/VedaModels';
import { VedaApiService } from '../services/network/VedaApiService';
import { BuildProgressStore, KitBuildRecord } from '../services/storage/BuildProgressStore';
import { PartCard } from '../components/PartCard';
import { ZoomableManualView } from '../components/ZoomableManualView';
import { RunnerLocatorSheet } from '../components/RunnerLocatorSheet';
import { ManualPageSheet, StepPickerSheet } from '../components/WorkbenchSheets';
import { WorkbenchSkeleton } from '../components/SkeletonBlocks';

@Builder
export function BuildWorkbenchPageBuilder() {
  BuildWorkbenchPage()
}

@ComponentV2
struct BuildWorkbenchPage {
  private pageStack: NavPathStack = new NavPathStack();
  private appState: AppState = AppState.instance;
  private store: BuildProgressStore = BuildProgressStore.instance;
  private timerId: number = -1;
  private secondsSinceFlush: number = 0;

  @Local param: WorkbenchRouteParam = { kitId: '', kitName: '', lineShortName: '', coverUrl: '' };
  @Local structure: KitStructure | null = null;
  @Local steps: KitManualStep[] = [];
  @Local pages: KitManualPage[] = [];
  @Local isLoading: boolean = true;
  @Local errorMessage: string = '';

  // Active workspace mode: 'steps' | 'sections' | 'pages'
  @Local activeMode: string = 'steps';
  @Local currentStepIndex: number = 0;
  @Local currentPageIndex: number = 0;
  @Local activeSectionId: string = '';
  @Local runnerFilterId: string = '';
  @Local elapsedSeconds: number = 0;

  // Unified sheet state (single bindSheet prevents ArkUI modifier overwrite)
  @Local isSheetOpen: boolean = false;
  @Local activeSheetKind: string = ''; // 'runner' | 'picker' | 'manual' | ''
  @Local sheetHeightStr: string = '88%';
  @Local sheetRunner: KitRunner | null = null;
  @Local sheetAllPartsOnRunner: KitSectionPart[] = [];
  @Local sheetContextPartIds: string[] = [];
  @Local sheetInitialFocusPartId: string = '';

  @Local modalPageUrl: string = '';
  @Local modalPageRegion: ManualStepRegion | null = null;
  @Local modalPageTitle: string = '';

  @Local quickToast: string = '';
  private quickToastTimerId: number = -1;
  private cachedPanelKey: string = '';
  private cachedPanelItems: ResolvedPartItem[] = [];
  private cachedRunnerStatsKey: string = '';
  private cachedRunnerStatsMap: Map<string, RunnerStats> = new Map<string, RunnerStats>();

  private getHostContext(): common.UIAbilityContext | undefined {
    try {
      return this.getUIContext().getHostContext() as common.UIAbilityContext;
    } catch (e) {
      return undefined;
    }
  }

  aboutToAppear(): void {
    if (this.appState.autoKeepScreenOn) {
      WindowHelper.setKeepScreenOn(this.getHostContext(), true);
    }
    this.startTimer();
  }

  aboutToDisappear(): void {
    this.stopTimer();
    if (this.quickToastTimerId !== -1) {
      clearTimeout(this.quickToastTimerId);
      this.quickToastTimerId = -1;
    }
    if (this.secondsSinceFlush > 0) {
      this.store.addElapsedSeconds(this.param.kitId, this.secondsSinceFlush, true);
      this.secondsSinceFlush = 0;
    }
    this.store.updatePosition(this.param.kitId, this.currentStepIndex, this.currentPageIndex, this.activeSectionId);
    WindowHelper.setKeepScreenOn(this.getHostContext(), false);
  }

  private showFeedbackToast(msg: string): void {
    this.quickToast = msg;
    if (this.quickToastTimerId !== -1) {
      clearTimeout(this.quickToastTimerId);
    }
    this.quickToastTimerId = setTimeout(() => {
      this.quickToast = '';
      this.quickToastTimerId = -1;
    }, 1600);
  }

  private openRunnerSheet(): void {
    this.activeSheetKind = 'runner';
    this.sheetHeightStr = '88%';
    this.isSheetOpen = true;
  }

  private openPickerSheet(): void {
    this.activeSheetKind = 'picker';
    this.sheetHeightStr = '75%';
    this.isSheetOpen = true;
  }

  private openManualSheet(): void {
    this.activeSheetKind = 'manual';
    this.sheetHeightStr = '90%';
    this.isSheetOpen = true;
  }

  private closeActiveSheet(): void {
    this.isSheetOpen = false;
    this.activeSheetKind = '';
  }

  private startTimer(): void {
    this.stopTimer();
    this.timerId = setInterval(() => {
      this.elapsedSeconds = this.elapsedSeconds + 1;
      this.secondsSinceFlush = this.secondsSinceFlush + 1;
      if (this.secondsSinceFlush >= 10 && this.param.kitId.length > 0) {
        this.store.addElapsedSeconds(this.param.kitId, this.secondsSinceFlush, true);
        this.secondsSinceFlush = 0;
      }
    }, 1000);
  }

  private stopTimer(): void {
    if (this.timerId !== -1) {
      clearInterval(this.timerId);
      this.timerId = -1;
    }
  }

  private async loadKitData(): Promise<void> {
    if (this.param.kitId.length === 0) {
      return;
    }
    this.isLoading = true;
    this.errorMessage = '';
    try {
      const kitId: string = this.param.kitId;
      const results = await Promise.all([
        VedaApiService.instance.getKitStructure(kitId, true),
        VedaApiService.instance.getKitManualSteps(kitId, true),
        VedaApiService.instance.getKitManualPages(kitId, true)
      ]);
      this.structure = results[0];
      this.steps = results[1];
      this.pages = results[2];

      const totalParts: number = KitStructureResolver.getTotalPartsCount(this.structure);
      const rec: KitBuildRecord = this.store.ensureKitRecord(
        kitId,
        this.param.kitName,
        this.param.lineShortName,
        this.param.coverUrl,
        totalParts,
        this.steps.length,
        this.pages.length
      );
      this.elapsedSeconds = rec.elapsedSeconds;

      if (this.param.initialMode && this.param.initialMode.length > 0) {
        this.activeMode = this.param.initialMode;
      } else if (this.steps.length > 0) {
        this.activeMode = 'steps';
      } else if (totalParts > 0) {
        this.activeMode = 'sections';
      } else {
        this.activeMode = 'pages';
      }

      this.currentStepIndex = Math.max(0, Math.min(rec.currentStepIndex, Math.max(0, this.steps.length - 1)));
      this.currentPageIndex = Math.max(0, Math.min(rec.currentPageIndex, Math.max(0, this.pages.length - 1)));

      if (this.param.initialSectionId && this.param.initialSectionId.length > 0) {
        this.activeSectionId = this.param.initialSectionId;
      } else if (rec.currentSectionId.length > 0) {
        this.activeSectionId = rec.currentSectionId;
      } else if (this.structure.sections.length > 0) {
        this.activeSectionId = this.structure.sections[0].id;
      }
    } catch (err) {
      const e: Error = err as Error;
      this.errorMessage = e.message && e.message.length > 0 ? e.message : '加载拼装工作台失败';
    } finally {
      this.isLoading = false;
    }
  }

  private getCurrentStep(): KitManualStep | null {
    if (this.steps.length === 0) {
      return null;
    }
    const safeIdx: number = Math.max(0, Math.min(this.currentStepIndex, this.steps.length - 1));
    return this.steps[safeIdx];
  }

  private getCurrentPage(): KitManualPage | null {
    if (this.pages.length === 0) {
      return null;
    }
    const safeIdx: number = Math.max(0, Math.min(this.currentPageIndex, this.pages.length - 1));
    return this.pages[safeIdx];
  }

  private getActiveSection(): KitSection | null {
    const found: KitSection | null = KitStructureResolver.findSectionById(this.structure, this.activeSectionId);
    if (found) {
      return found;
    }
    if (this.structure && this.structure.sections.length > 0) {
      return this.structure.sections[0];
    }
    return null;
  }

  private getActivePanelItems(): ResolvedPartItem[] {
    const key: string = `${this.param.kitId}|${this.activeMode}|${this.currentStepIndex}|${this.activeSectionId}|${this.runnerFilterId}|${this.steps.length}|${this.structure ? this.structure.sections.length : 0}`;
    if (key === this.cachedPanelKey) {
      return this.cachedPanelItems;
    }
    const items: ResolvedPartItem[] = this.activeMode === 'steps'
      ? KitStructureResolver.resolveStepParts(this.structure, this.getCurrentStep())
      : KitStructureResolver.resolveSectionParts(this.structure, this.getActiveSection(), this.runnerFilterId);
    this.cachedPanelKey = key;
    this.cachedPanelItems = items;
    return items;
  }

  private getActivePanelEmptyText(): string {
    if (this.activeMode === 'steps') {
      return '本步为部件组合/组装步骤，无需新剪零件，可直接对照图纸拼装。';
    }
    return '该部位暂无零件记录，可切换其他部位或直接翻阅说明书。';
  }

  private getRunnerRemainingForPart(part: KitSectionPart): number {
    const version: number = this.store.version;
    if (version < 0 || !part.runner_id || part.runner_id.length === 0) {
      return -1;
    }
    const statsKey: string = `${this.param.kitId}|${version}|${this.structure ? this.structure.runners.length : 0}`;
    if (statsKey !== this.cachedRunnerStatsKey) {
      this.cachedRunnerStatsMap = KitStructureResolver.computeAllRunnerStats(
        this.structure,
        this.store.getCutSet(this.param.kitId)
      );
      this.cachedRunnerStatsKey = statsKey;
    }
    const cached: RunnerStats | undefined = this.cachedRunnerStatsMap.get(part.runner_id);
    if (cached) {
      return cached.remaining;
    }
    return this.store.getRunnerStats(this.param.kitId, this.structure, part.runner_id).remaining;
  }

  private getSectionStats(sec: KitSection): SectionStats {
    const _v: number = this.store.version;
    if (_v < 0) {
      return { sectionId: sec.id, total: sec.parts.length, cut: 0, remaining: sec.parts.length };
    }
    return this.store.getSectionStats(this.param.kitId, sec);
  }

  private openRunnerLocatorForRunner(runnerId: string, contextItems: ResolvedPartItem[], initialFocusId: string): void {
    const runner: KitRunner | null = KitStructureResolver.findRunnerById(this.structure, runnerId);
    if (!runner || !this.structure) {
      return;
    }
    const ctxIds: string[] = [];
    for (let i: number = 0; i < contextItems.length; i++) {
      if (contextItems[i].part.runner_id === runnerId) {
        ctxIds.push(contextItems[i].part.id);
      }
    }
    let focusId: string = initialFocusId;
    if (focusId.length === 0 && ctxIds.length > 0) {
      for (let i: number = 0; i < ctxIds.length; i++) {
        if (!this.store.isPartCut(this.param.kitId, ctxIds[i])) {
          focusId = ctxIds[i];
          break;
        }
      }
      if (focusId.length === 0) {
        focusId = ctxIds[0];
      }
    }
    this.sheetRunner = runner;
    this.sheetAllPartsOnRunner = KitStructureResolver.getPartsOnRunner(this.structure, runnerId);
    this.sheetContextPartIds = ctxIds;
    this.sheetInitialFocusPartId = focusId;
    this.openRunnerSheet();
  }

  private openStepOriginalPage(step: KitManualStep): void {
    HapticHelper.lightTap();
    let pageUrl: string = step.source_image_url ? step.source_image_url : '';
    if (pageUrl.length === 0 && step.page_number !== null) {
      for (let i: number = 0; i < this.pages.length; i++) {
        if (this.pages[i].page_number === step.page_number) {
          pageUrl = this.pages[i].url;
          break;
        }
      }
    }
    if (pageUrl.length === 0 && step.image_url) {
      pageUrl = step.image_url;
    }
    this.modalPageUrl = pageUrl;
    this.modalPageRegion = step.region;
    this.modalPageTitle = step.page_number !== null ? `说明书第 ${step.page_number} 页 · 原页位置` : '说明书原页';
    this.openManualSheet();
  }

  private stepPrev(): void {
    if (this.activeMode === 'steps') {
      if (this.currentStepIndex > 0) {
        HapticHelper.lightTap();
        this.currentStepIndex = this.currentStepIndex - 1;
        this.store.updatePosition(this.param.kitId, this.currentStepIndex, this.currentPageIndex, this.activeSectionId);
      }
    } else if (this.currentPageIndex > 0) {
      HapticHelper.lightTap();
      this.currentPageIndex = this.currentPageIndex - 1;
      this.store.updatePosition(this.param.kitId, this.currentStepIndex, this.currentPageIndex, this.activeSectionId);
    }
  }

  private stepNext(): void {
    if (this.activeMode === 'steps') {
      if (this.currentStepIndex < this.steps.length - 1) {
        HapticHelper.softTick();
        this.currentStepIndex = this.currentStepIndex + 1;
        this.store.updatePosition(this.param.kitId, this.currentStepIndex, this.currentPageIndex, this.activeSectionId);
      }
    } else if (this.currentPageIndex < this.pages.length - 1) {
      HapticHelper.softTick();
      this.currentPageIndex = this.currentPageIndex + 1;
      this.store.updatePosition(this.param.kitId, this.currentStepIndex, this.currentPageIndex, this.activeSectionId);
    }
  }

  private toggleKeepScreenOn(): void {
    HapticHelper.lightTap();
    this.appState.autoKeepScreenOn = !this.appState.autoKeepScreenOn;
    this.store.saveSettings();
    WindowHelper.setKeepScreenOn(this.getHostContext(), this.appState.autoKeepScreenOn);
    this.showFeedbackToast(this.appState.autoKeepScreenOn ? '已开启屏幕常亮' : '已关闭屏幕常亮');
  }

  private toggleLeftHanded(): void {
    HapticHelper.lightTap();
    this.appState.isLeftHanded = !this.appState.isLeftHanded;
    this.store.saveSettings();
    this.showFeedbackToast(this.appState.isLeftHanded ? '已切换为左手操作布局' : '已切换为右手操作布局');
  }

  private toggleDarkMode(): void {
    HapticHelper.lightTap();
    this.appState.isDarkMode = !this.appState.isDarkMode;
    this.store.saveSettings();
    WindowHelper.setStatusBarContentColor(this.getHostContext(), this.appState.isDarkMode);
    this.showFeedbackToast(this.appState.isDarkMode ? '已切换为暗光切割垫主题' : '已切换为亮色工作台主题');
  }

  @Builder
  private buildActiveSheet() {
    if (this.activeSheetKind === 'runner' && this.sheetRunner) {
      RunnerLocatorSheet({
        kitId: this.param.kitId,
        runner: this.sheetRunner,
        allPartsOnRunner: this.sheetAllPartsOnRunner,
        contextPartIds: this.sheetContextPartIds,
        initialFocusPartId: this.sheetInitialFocusPartId,
        structure: this.structure,
        onClose: () => {
          this.closeActiveSheet();
        }
      })
    } else if (this.activeSheetKind === 'picker') {
      StepPickerSheet({
        isStepMode: this.activeMode === 'steps',
        steps: this.steps,
        pages: this.pages,
        currentStepIndex: this.currentStepIndex,
        currentPageIndex: this.currentPageIndex,
        onSelectStep: (idx: number) => {
          this.currentStepIndex = idx;
          this.store.updatePosition(this.param.kitId, idx, this.currentPageIndex, this.activeSectionId);
          this.closeActiveSheet();
        },
        onSelectPage: (idx: number) => {
          this.currentPageIndex = idx;
          this.store.updatePosition(this.param.kitId, this.currentStepIndex, idx, this.activeSectionId);
          this.closeActiveSheet();
        },
        onClose: () => {
          this.closeActiveSheet();
        }
      })
    } else if (this.activeSheetKind === 'manual') {
      ManualPageSheet({
        title: this.modalPageTitle,
        imageUrl: this.modalPageUrl,
        highlightRegion: this.modalPageRegion,
        onClose: () => {
          this.closeActiveSheet();
        }
      })
    } else {
      Column()
        .width('100%')
        .height('100%')
        .backgroundColor(this.appState.card())
    }
  }

  @Builder
  private buildModeSegment(modeId: string, label: string) {
    Button({ type: ButtonType.Capsule }) {
      Text(label)
        .fontSize(TypeScale.caption)
        .fontWeight(this.activeMode === modeId ? FontWeight.Bold : FontWeight.Medium)
        .fontColor(this.activeMode === modeId ? '#FFFFFF' : this.appState.textSecondary())
    }
    .layoutWeight(1)
    .height(34)
    .backgroundColor(this.activeMode === modeId ? this.appState.navy() : Color.Transparent)
    .onClick(() => {
      HapticHelper.lightTap();
      this.activeMode = modeId;
    })
  }

  @Builder
  private buildPartsPanel() {
    Column({ space: Spacing.sm }) {
      Row({ space: Spacing.sm }) {
        Text(this.activeMode === 'steps' ? '本步零件' : '本部位零件')
          .fontSize(TypeScale.body)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.appState.textPrimary())

        if (this.getActivePanelItems().length > 0) {
          Row({ space: 3 }) {
            if (KitStructureResolver.allPartsCut(this.param.kitId, this.store, this.getActivePanelItems())) {
              Image($r('app.media.ic_check'))
                .width(12)
                .height(12)
                .fillColor(this.appState.emeraldText())
            }
            Text(`${KitStructureResolver.countCutInList(this.param.kitId, this.store, this.getActivePanelItems())} / ${this.getActivePanelItems().length}`)
              .fontSize(TypeScale.label)
              .fontWeight(FontWeight.Bold)
              .fontColor(KitStructureResolver.allPartsCut(this.param.kitId, this.store, this.getActivePanelItems())
                ? this.appState.emeraldText()
                : this.appState.accentHighlight())
              .fontFeature("'tnum' 1")
          }
          .padding({ left: 8, right: 8, top: 2, bottom: 2 })
          .borderRadius(Radius.pill)
          .backgroundColor(KitStructureResolver.allPartsCut(this.param.kitId, this.store, this.getActivePanelItems())
            ? this.appState.emeraldSoft()
            : this.appState.accentSoft())
        }
        Blank()
      }
      .width('100%')
      .padding({ left: Spacing.lg, right: Spacing.lg })

      if (KitStructureResolver.buildRunnerShortcuts(this.param.kitId, this.store, this.getActivePanelItems()).length > 0) {
        Scroll() {
          Row({ space: Spacing.sm }) {
            ForEach(
              KitStructureResolver.buildRunnerShortcuts(this.param.kitId, this.store, this.getActivePanelItems()),
              (rc: RunnerShortcutChip) => {
                Button({ type: ButtonType.Capsule }) {
                  Row({ space: 4 }) {
                    Image(rc.uncutCount === 0 ? $r('app.media.ic_check') : $r('app.media.ic_crosshair'))
                      .width(13)
                      .height(13)
                      .fillColor(rc.uncutCount === 0 ? this.appState.emeraldText() : this.appState.steel())
                    Text(`板件 ${rc.runnerLabel} · ${rc.count}件`)
                      .fontSize(TypeScale.caption)
                      .fontWeight(FontWeight.Medium)
                      .fontColor(rc.uncutCount === 0 ? this.appState.emeraldText() : this.appState.steel())
                      .fontFeature("'tnum' 1")
                  }
                  .padding({ left: 10, right: 12 })
                }
                .height(34)
                .backgroundColor(rc.uncutCount === 0 ? this.appState.emeraldSoft() : this.appState.steelSoft())
                .onClick(() => {
                  HapticHelper.lightTap();
                  this.openRunnerLocatorForRunner(rc.runnerId, this.getActivePanelItems(), '');
                })
              },
              (rc: RunnerShortcutChip) => `${this.activeMode}_${this.currentStepIndex}_${this.activeSectionId}_${rc.runnerId}_${rc.uncutCount}_${rc.count}`
            )
          }
          .padding({ left: Spacing.lg, right: Spacing.lg })
        }
        .scrollable(ScrollDirection.Horizontal)
        .scrollBar(BarState.Off)
        .width('100%')
      }

      Scroll() {
        Column({ space: Spacing.sm }) {
          if (this.getActivePanelItems().length === 0) {
            Row({ space: Spacing.md }) {
              Image($r('app.media.ic_sparkle_done'))
                .width(24)
                .height(24)
                .fillColor(this.appState.steel())
              Text(this.getActivePanelEmptyText())
                .fontSize(TypeScale.label)
                .fontColor(this.appState.textSecondary())
                .layoutWeight(1)
            }
            .width('100%')
            .padding(Spacing.lg)
            .borderRadius(Radius.lg)
            .backgroundColor(this.appState.card())
            .border({ width: 1, color: this.appState.border() })
          } else {
            ForEach(this.getActivePanelItems(), (item: ResolvedPartItem) => {
              PartCard({
                item: item,
                isCut: this.store.version >= 0 && this.store.isPartCut(this.param.kitId, item.part.id),
                runnerRemaining: this.getRunnerRemainingForPart(item.part),
                onLocate: (target: ResolvedPartItem) => {
                  if (target.part.runner_id) {
                    this.openRunnerLocatorForRunner(target.part.runner_id, this.getActivePanelItems(), target.part.id);
                  }
                },
                onToggleCut: (target: ResolvedPartItem) => {
                  const nowCut: boolean = this.store.togglePartCut(this.param.kitId, target.part.id);
                  if (nowCut && KitStructureResolver.allPartsCut(this.param.kitId, this.store, this.getActivePanelItems())) {
                    HapticHelper.successPulse();
                  }
                }
              })
            }, (item: ResolvedPartItem) => `${this.activeMode}_${this.currentStepIndex}_${this.activeSectionId}_${item.part.id}_${this.store.version}_${this.appState.isLeftHanded}`)
          }
        }
        .padding({ left: Spacing.lg, right: Spacing.lg, bottom: Spacing.lg })
        .width('100%')
      }
      .layoutWeight(1)
      .scrollBar(BarState.Off)
      .width('100%')
    }
    .layoutWeight(1)
    .width('100%')
    .padding({ top: Spacing.sm })
  }

  @Builder
  private buildThumbDock() {
    Row({ space: Spacing.sm }) {
      if (this.appState.isLeftHanded) {
        this.buildDockNextButton()
        this.buildDockPickerButton()
        this.buildDockPrevButton()
      } else {
        this.buildDockPrevButton()
        this.buildDockPickerButton()
        this.buildDockNextButton()
      }
    }
    .width('100%')
    .padding({
      left: Spacing.lg,
      right: Spacing.lg,
      top: Spacing.sm + 2,
      bottom: Math.max(Spacing.md, this.appState.safeBottomVp + Spacing.xs)
    })
    .backgroundColor(this.appState.dockBg())
    .border({ width: { top: 1 }, color: this.appState.border() })
  }

  @Builder
  private buildDockPrevButton() {
    Button({ type: ButtonType.Capsule }) {
      Row({ space: 4 }) {
        Image($r('app.media.ic_chevron_left'))
          .width(18)
          .height(18)
          .fillColor(this.appState.textPrimary())
        Text(this.activeMode === 'steps' ? '上一步' : '上一页')
          .fontSize(TypeScale.label)
          .fontWeight(FontWeight.Medium)
          .fontColor(this.appState.textPrimary())
      }
      .padding({ left: 12, right: 14 })
    }
    .height(Spacing.dockButtonH)
    .backgroundColor(this.appState.surfaceSubtle())
    .border({ width: 1, color: this.appState.border() })
    .enabled(this.activeMode === 'steps' ? this.currentStepIndex > 0 : this.currentPageIndex > 0)
    .opacity((this.activeMode === 'steps' ? this.currentStepIndex > 0 : this.currentPageIndex > 0) ? 1.0 : 0.4)
    .onClick(() => {
      this.stepPrev();
    })
  }

  @Builder
  private buildDockPickerButton() {
    Button({ type: ButtonType.Capsule }) {
      Row({ space: 4 }) {
        Text(this.activeMode === 'steps'
          ? `第 ${this.currentStepIndex + 1} / ${Math.max(1, this.steps.length)} 步`
          : `第 ${this.currentPageIndex + 1} / ${Math.max(1, this.pages.length)} 页`)
          .fontSize(TypeScale.label)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.appState.textPrimary())
          .fontFeature("'tnum' 1")
        Image($r('app.media.ic_chevron_down'))
          .width(16)
          .height(16)
          .fillColor(this.appState.textSecondary())
      }
    }
    .layoutWeight(1)
    .height(Spacing.dockButtonH)
    .backgroundColor(this.appState.card())
    .border({ width: 1, color: this.appState.border() })
    .onClick(() => {
      HapticHelper.lightTap();
      this.openPickerSheet();
    })
  }

  @Builder
  private buildDockNextButton() {
    Button({ type: ButtonType.Capsule }) {
      Row({ space: 4 }) {
        Text(this.activeMode === 'steps' ? '下一步' : '下一页')
          .fontSize(TypeScale.label + 1)
          .fontWeight(FontWeight.Bold)
          .fontColor('#FFFFFF')
        Image($r('app.media.ic_chevron_right'))
          .width(18)
          .height(18)
          .fillColor('#FFFFFF')
      }
      .padding({ left: 16, right: 12 })
    }
    .height(Spacing.dockButtonH)
    .backgroundColor(this.appState.accent())
    .enabled(this.activeMode === 'steps'
      ? this.currentStepIndex < this.steps.length - 1
      : this.currentPageIndex < this.pages.length - 1)
    .opacity((this.activeMode === 'steps'
      ? this.currentStepIndex < this.steps.length - 1
      : this.currentPageIndex < this.pages.length - 1) ? 1.0 : 0.4)
    .stateStyles({
      normal: {
        .scale({ x: 1, y: 1 })
      },
      pressed: {
        .scale({ x: 0.96, y: 0.96 })
      }
    })
    .animation({ duration: MotionTokens.fast, curve: Curve.EaseOut })
    .onClick(() => {
      this.stepNext();
    })
  }

  build() {
    NavDestination() {
      Stack({ alignContent: Alignment.Top }) {
        Column() {
          // Ergonomic Top Toolbar
          Row({ space: 6 }) {
            Button({ type: ButtonType.Circle }) {
              Image($r('app.media.ic_back'))
                .width(20)
                .height(20)
                .fillColor(this.appState.textPrimary())
            }
            .width(42)
            .height(42)
            .backgroundColor(this.appState.surfaceSubtle())
            .accessibilityText('返回详情页')
            .onClick(() => {
              this.pageStack.pop();
            })

            Column({ space: 1 }) {
              Text(this.param.kitName)
                .fontSize(TypeScale.label + 1)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.appState.textPrimary())
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
              Row({ space: 4 }) {
                Image($r('app.media.ic_timer'))
                  .width(12)
                  .height(12)
                  .fillColor(this.appState.textSecondary())
                Text(formatDurationCompact(this.elapsedSeconds))
                  .fontSize(11)
                  .fontColor(this.appState.textSecondary())
                  .fontFeature("'tnum' 1")
              }
            }
            .alignItems(HorizontalAlign.Start)
            .layoutWeight(1)

            Button({ type: ButtonType.Circle }) {
              Image($r('app.media.ic_screen_on'))
                .width(18)
                .height(18)
                .fillColor(this.appState.autoKeepScreenOn ? this.appState.emeraldText() : this.appState.textMuted())
            }
            .width(40)
            .height(40)
            .backgroundColor(this.appState.autoKeepScreenOn ? this.appState.emeraldSoft() : this.appState.surfaceSubtle())
            .accessibilityText(this.appState.autoKeepScreenOn ? '已开启屏幕常亮，点击关闭' : '点击开启屏幕常亮')
            .onClick(() => {
              this.toggleKeepScreenOn();
            })

            Button({ type: ButtonType.Circle }) {
              Image($r('app.media.ic_hand'))
                .width(18)
                .height(18)
                .fillColor(this.appState.isLeftHanded ? this.appState.steel() : this.appState.textMuted())
            }
            .width(40)
            .height(40)
            .backgroundColor(this.appState.isLeftHanded ? this.appState.steelSoft() : this.appState.surfaceSubtle())
            .accessibilityText(this.appState.isLeftHanded ? '当前左手模式，点击切换右手' : '当前右手模式，点击切换左手')
            .onClick(() => {
              this.toggleLeftHanded();
            })

            Button({ type: ButtonType.Circle }) {
              Image(this.appState.isDarkMode ? $r('app.media.ic_sun') : $r('app.media.ic_moon'))
                .width(18)
                .height(18)
                .fillColor(this.appState.textPrimary())
            }
            .width(40)
            .height(40)
            .backgroundColor(this.appState.surfaceSubtle())
            .accessibilityText(this.appState.isDarkMode ? '切换亮色主题' : '切换暗光切割垫主题')
            .onClick(() => {
              this.toggleDarkMode();
            })
          }
          .width('100%')
          .padding({
            left: Spacing.md,
            right: Spacing.md,
            top: this.appState.safeTopVp + 4,
            bottom: Spacing.sm
          })
          .backgroundColor(this.appState.dockBg())
          .border({ width: { bottom: 1 }, color: this.appState.border() })

          if (this.isLoading) {
            WorkbenchSkeleton()
          } else if (this.errorMessage.length > 0) {
            Column({ space: Spacing.md }) {
              Image($r('app.media.ic_alert'))
                .width(36)
                .height(36)
                .fillColor(this.appState.accentHighlight())
              Text(this.errorMessage)
                .fontSize(TypeScale.body)
                .fontColor(this.appState.textSecondary())
              Button({ type: ButtonType.Capsule }) {
                Text('重新加载')
                  .fontSize(TypeScale.label)
                  .fontWeight(FontWeight.Bold)
                  .fontColor('#FFFFFF')
                  .padding({ left: 20, right: 20 })
              }
              .height(Spacing.touchMin)
              .backgroundColor(this.appState.accent())
              .onClick(() => {
                this.loadKitData();
              })
            }
            .layoutWeight(1)
            .width('100%')
            .justifyContent(FlexAlign.Center)
          } else {
            Row({ space: 4 }) {
              if (this.steps.length > 0) {
                this.buildModeSegment('steps', '单步精拼')
              }
              this.buildModeSegment('sections', '部位板件')
              this.buildModeSegment('pages', '整本说明书')
            }
            .padding(4)
            .margin({ left: Spacing.lg, right: Spacing.lg, top: Spacing.sm, bottom: Spacing.xs })
            .borderRadius(Radius.pill)
            .backgroundColor(this.appState.surfaceSubtle())
            .width('92%')

            if (this.activeMode === 'steps' && this.getCurrentStep()) {
              Column() {
                Stack({ alignContent: Alignment.BottomEnd }) {
                  ZoomableManualView({
                    imageUrl: this.getCurrentStep()!.image_url
                      ? this.getCurrentStep()!.image_url!
                      : (this.getCurrentStep()!.source_image_url ? this.getCurrentStep()!.source_image_url! : ''),
                    highlightRegion: this.getCurrentStep()!.image_url ? null : this.getCurrentStep()!.region,
                    showHint: false
                  })

                  if (KitStructureResolver.findSectionById(this.structure, this.getCurrentStep()!.section_id)) {
                    Text(translateSectionName(
                      KitStructureResolver.findSectionById(this.structure, this.getCurrentStep()!.section_id)!.name
                    ))
                      .fontSize(TypeScale.caption)
                      .fontWeight(FontWeight.Medium)
                      .fontColor('#FFFFFF')
                      .padding({ left: 10, right: 10, top: 4, bottom: 4 })
                      .borderRadius(Radius.pill)
                      .backgroundColor('rgba(30, 58, 95, 0.88)')
                      .position({ x: Spacing.md, y: Spacing.md })
                  }

                  if (this.getCurrentStep()!.page_number !== null || this.getCurrentStep()!.source_image_url) {
                    Button({ type: ButtonType.Capsule }) {
                      Row({ space: 4 }) {
                        Image($r('app.media.ic_book'))
                          .width(13)
                          .height(13)
                          .fillColor('#FFFFFF')
                        Text(this.getCurrentStep()!.page_number !== null
                          ? `第 ${this.getCurrentStep()!.page_number} 页 · 原页`
                          : '查看原页')
                          .fontSize(TypeScale.caption)
                          .fontWeight(FontWeight.Medium)
                          .fontColor('#FFFFFF')
                          .fontFeature("'tnum' 1")
                      }
                      .padding({ left: 10, right: 12 })
                    }
                    .height(34)
                    .backgroundColor('rgba(15, 23, 42, 0.78)')
                    .margin({ right: Spacing.md, bottom: Spacing.md })
                    .onClick(() => {
                      this.openStepOriginalPage(this.getCurrentStep()!);
                    })
                  }
                }
                .width('100%')
                .height('44%')
                .border({ width: { top: 1, bottom: 1 }, color: this.appState.border() })

                this.buildPartsPanel()
              }
              .layoutWeight(1)
              .width('100%')

              this.buildThumbDock()
            }

            if (this.activeMode === 'sections') {
              Column() {
                Stack({ alignContent: Alignment.BottomEnd }) {
                  ZoomableManualView({
                    imageUrl: this.getCurrentPage() ? this.getCurrentPage()!.url : '',
                    highlightRegion: null,
                    showHint: false
                  })

                  if (this.getCurrentPage()) {
                    Button({ type: ButtonType.Capsule }) {
                      Row({ space: 4 }) {
                        Image($r('app.media.ic_zoom_in'))
                          .width(13)
                          .height(13)
                          .fillColor('#FFFFFF')
                        Text(`全屏 · ${this.currentPageIndex + 1}/${this.pages.length}`)
                          .fontSize(TypeScale.caption)
                          .fontWeight(FontWeight.Medium)
                          .fontColor('#FFFFFF')
                          .fontFeature("'tnum' 1")
                      }
                      .padding({ left: 10, right: 12 })
                    }
                    .height(34)
                    .backgroundColor('rgba(15, 23, 42, 0.78)')
                    .margin({ right: Spacing.md, bottom: Spacing.md })
                    .onClick(() => {
                      this.modalPageUrl = this.getCurrentPage()!.url;
                      this.modalPageRegion = null;
                      this.modalPageTitle = `说明书第 ${this.currentPageIndex + 1} / ${this.pages.length} 页`;
                      this.openManualSheet();
                    })
                  }
                }
                .width('100%')
                .height('40%')
                .border({ width: { top: 1, bottom: 1 }, color: this.appState.border() })

                if (this.structure && this.structure.sections.length > 0) {
                  Scroll() {
                    Row({ space: Spacing.sm }) {
                      ForEach(this.structure.sections, (sec: KitSection) => {
                        Button({ type: ButtonType.Capsule }) {
                          Row({ space: 4 }) {
                            if (this.getSectionStats(sec).remaining === 0 && this.getSectionStats(sec).total > 0) {
                              Image($r('app.media.ic_check'))
                                .width(12)
                                .height(12)
                                .fillColor(this.activeSectionId === sec.id ? '#FFFFFF' : this.appState.emeraldText())
                            }
                            Text(`${shortSectionZh(sec.name)} ${this.getSectionStats(sec).cut}/${this.getSectionStats(sec).total}`)
                              .fontSize(TypeScale.caption)
                              .fontWeight(this.activeSectionId === sec.id ? FontWeight.Bold : FontWeight.Medium)
                              .fontColor(this.activeSectionId === sec.id
                                ? '#FFFFFF'
                                : (this.getSectionStats(sec).remaining === 0 && this.getSectionStats(sec).total > 0
                                  ? this.appState.emeraldText()
                                  : this.appState.textSecondary()))
                              .fontFeature("'tnum' 1")
                          }
                          .padding({ left: 12, right: 12 })
                        }
                        .height(36)
                        .backgroundColor(this.activeSectionId === sec.id
                          ? this.appState.navy()
                          : (this.getSectionStats(sec).remaining === 0 && this.getSectionStats(sec).total > 0
                            ? this.appState.emeraldSoft()
                            : this.appState.card()))
                        .border({
                          width: 1,
                          color: this.activeSectionId === sec.id ? this.appState.navy() : this.appState.border()
                        })
                        .onClick(() => {
                          HapticHelper.lightTap();
                          this.activeSectionId = sec.id;
                          this.runnerFilterId = '';
                          this.store.updatePosition(this.param.kitId, this.currentStepIndex, this.currentPageIndex, sec.id);
                        })
                      }, (sec: KitSection) => `${sec.id}_${this.store.version}`)
                    }
                    .padding({ left: Spacing.lg, right: Spacing.lg, top: Spacing.sm })
                  }
                  .scrollable(ScrollDirection.Horizontal)
                  .scrollBar(BarState.Off)
                  .width('100%')
                }

                this.buildPartsPanel()
              }
              .layoutWeight(1)
              .width('100%')

              this.buildThumbDock()
            }

            if (this.activeMode === 'pages') {
              Column() {
                ZoomableManualView({
                  imageUrl: this.getCurrentPage() ? this.getCurrentPage()!.url : '',
                  highlightRegion: null,
                  hintText: '双指缩放 / 双击放大说明书',
                  showHint: true
                })
              }
              .layoutWeight(1)
              .width('100%')
              .margin({ top: Spacing.xs })

              this.buildThumbDock()
            }
          }
        }
        .width('100%')
        .height('100%')
        .backgroundColor(this.appState.bg())

        if (this.quickToast.length > 0) {
          Text(this.quickToast)
            .fontSize(TypeScale.caption)
            .fontWeight(FontWeight.Medium)
            .fontColor('#FFFFFF')
            .padding({ left: 14, right: 14, top: 7, bottom: 7 })
            .borderRadius(Radius.pill)
            .backgroundColor('rgba(15, 23, 42, 0.88)')
            .margin({ top: this.appState.safeTopVp + 54 })
            .hitTestBehavior(HitTestMode.None)
        }
      }
      .width('100%')
      .height('100%')
      .bindSheet(this.isSheetOpen, this.buildActiveSheet(), {
        height: this.sheetHeightStr,
        dragBar: true,
        showClose: false,
        backgroundColor: this.appState.card(),
        shouldDismiss: (sheetDismiss: SheetDismiss) => {
          this.closeActiveSheet();
          sheetDismiss.dismiss();
        },
        onDisappear: () => {
          this.closeActiveSheet();
        }
      })
    }
    .hideTitleBar(true)
    .onReady((ctx: NavDestinationContext) => {
      this.pageStack = ctx.pathStack;
      const incoming: WorkbenchRouteParam = ctx.pathInfo.param as WorkbenchRouteParam;
      if (incoming && incoming.kitId) {
        this.param = incoming;
        this.loadKitData();
      }
    })
  }
}
