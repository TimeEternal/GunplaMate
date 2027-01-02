import { AppState, MotionTokens, Radius, Spacing, TypeScale } from '../theme/GunplaTheme';
import { HapticHelper } from '../services/harmony/HapticsAndWindow';
import { translateSectionName } from '../utils/SectionLabels';
import {
  KitDetail,
  KitManualPage,
  KitManualStep,
  KitRunner,
  KitSection,
  KitSectionPart,
  KitStructure,
  NavKitParam,
  RunnerStats,
  SectionStats,
  WorkbenchRouteParam
} from '../model/VedaModels';
import { MediaUrlResolver, VedaApiService } from '../services/network/VedaApiService';
import { BuildProgressStore } from '../services/storage/BuildProgressStore';
import { KitStructureResolver } from '../services/build/KitStructureResolver';
import { RunnerLocatorSheet } from '../components/RunnerLocatorSheet';

@Builder
export function KitDetailPageBuilder() {
  KitDetailPage()
}

@ComponentV2
struct KitDetailPage {
  private pageStack: NavPathStack = new NavPathStack();
  private appState: AppState = AppState.instance;
  private store: BuildProgressStore = BuildProgressStore.instance;

  @Local param: NavKitParam = { kitId: '', kitName: '', lineShortName: '', coverUrl: '' };
  @Local detail: KitDetail | null = null;
  @Local structure: KitStructure | null = null;
  @Local steps: KitManualStep[] = [];
  @Local pages: KitManualPage[] = [];
  @Local isLoading: boolean = true;
  @Local errorMessage: string = '';

  @Local showRunnerSheet: boolean = false;
  @Local selectedRunner: KitRunner | null = null;
  @Local selectedRunnerParts: KitSectionPart[] = [];

  private async loadData(): Promise<void> {
    if (this.param.kitId.length === 0) {
      return;
    }
    this.isLoading = true;
    this.errorMessage = '';
    const kitId: string = this.param.kitId;
    try {
      const baseResults = await Promise.all([
        VedaApiService.instance.getKitDetail(kitId, true),
        VedaApiService.instance.getKitManualPages(kitId, true)
      ]);
      this.detail = baseResults[0];
      this.pages = baseResults[1];
    } catch (err) {
      const e: Error = err as Error;
      this.errorMessage = e.message && e.message.length > 0 ? e.message : '加载套件详情失败';
      this.isLoading = false;
      return;
    }

    try {
      await VedaApiService.instance.ensureAnonymousSession(false);
    } catch (authErr) {
      const ae: Error = authErr as Error;
      this.errorMessage = `板件数据认证失败：${ae.message}`;
    }

    try {
      this.structure = await VedaApiService.instance.getKitStructure(kitId, true);
    } catch (structErr) {
      const se: Error = structErr as Error;
      if (this.errorMessage.length === 0) {
        this.errorMessage = `板件结构加载失败：${se.message}`;
      }
    }

    try {
      this.steps = await VedaApiService.instance.getKitManualSteps(kitId, true);
    } catch (stepErr) {
      const ste: Error = stepErr as Error;
      if (this.errorMessage.length === 0) {
        this.errorMessage = `分步指引加载失败：${ste.message}`;
      }
    }

    const coverUrl: string = this.getHeroImageUrl();
    const lineShort: string = this.getLineLabel();
    this.store.ensureKitRecord(
      kitId,
      this.detail ? this.detail.name : this.param.kitName,
      lineShort,
      coverUrl,
      this.getTotalPartsCount(),
      this.steps.length,
      this.pages.length
    );
    this.isLoading = false;
  }

  private getLineLabel(): string {
    if (this.detail && this.detail.product_line) {
      return this.detail.product_line.short_name ? this.detail.product_line.short_name : this.detail.product_line.name;
    }
    return this.param.lineShortName;
  }

  private getHeroImageUrl(): string {
    if (this.detail) {
      const resolved: string = MediaUrlResolver.defaultResolver.resolveKitHeroUrl(
        this.detail.box_art_url,
        this.detail.cover_image_url
      );
      if (resolved.length > 0) {
        return resolved;
      }
    }
    return this.param.coverUrl;
  }

  private getTotalPartsCount(): number {
    const total: number = KitStructureResolver.getTotalPartsCount(this.structure);
    if (total > 0) {
      return total;
    }
    return this.detail ? this.detail.total_parts_count : 0;
  }

  private getSavedCutCount(): number {
    const _v: number = this.store.version;
    if (_v < 0) {
      return 0;
    }
    return this.store.getCutCount(this.param.kitId);
  }

  private getRunnerStats(runnerId: string): RunnerStats {
    const _v: number = this.store.version;
    if (_v < 0) {
      return { runnerId: runnerId, total: 0, cut: 0, remaining: 0 };
    }
    return this.store.getRunnerStats(this.param.kitId, this.structure, runnerId);
  }

  private getSectionStats(sec: KitSection): SectionStats {
    const _v: number = this.store.version;
    if (_v < 0) {
      return { sectionId: sec.id, total: sec.parts.length, cut: 0, remaining: sec.parts.length };
    }
    return this.store.getSectionStats(this.param.kitId, sec);
  }

  private openRunnerPreview(runner: KitRunner): void {
    if (!this.structure) {
      return;
    }
    HapticHelper.lightTap();
    this.selectedRunner = runner;
    this.selectedRunnerParts = KitStructureResolver.getPartsOnRunner(this.structure, runner.id);
    this.showRunnerSheet = true;
  }

  private enterWorkbench(initialSectionId: string = '', initialMode: string = ''): void {
    HapticHelper.softTick();
    const routeParam: WorkbenchRouteParam = {
      kitId: this.param.kitId,
      kitName: this.detail ? this.detail.name : this.param.kitName,
      lineShortName: this.getLineLabel(),
      coverUrl: this.getHeroImageUrl(),
      initialSectionId: initialSectionId,
      initialMode: initialMode
    };
    this.pageStack.pushPathByName('BuildWorkbenchPage', routeParam);
  }

  @Builder
  private buildRunnerSheet() {
    if (this.selectedRunner) {
      RunnerLocatorSheet({
        kitId: this.param.kitId,
        runner: this.selectedRunner,
        allPartsOnRunner: this.selectedRunnerParts,
        contextPartIds: [],
        initialFocusPartId: this.selectedRunnerParts.length > 0 ? this.selectedRunnerParts[0].id : '',
        structure: this.structure,
        onClose: () => {
          this.showRunnerSheet = false;
        }
      })
    }
  }

  build() {
    NavDestination() {
      Column() {
        Scroll() {
          Column({ space: Spacing.lg }) {
            // Hero Banner with Floating Safe-Area Back Button
            Stack({ alignContent: Alignment.TopStart }) {
              if (this.getHeroImageUrl().length > 0) {
                Image(this.getHeroImageUrl())
                  .width('100%')
                  .aspectRatio(1.35)
                  .objectFit(ImageFit.Cover)
                  .backgroundColor(this.appState.surfaceSubtle())
              } else {
                Column()
                  .width('100%')
                  .aspectRatio(1.35)
                  .backgroundColor(this.appState.navy())
              }

              // Subtle top scrim so back button has crisp contrast
              Row()
                .width('100%')
                .height(this.appState.safeTopVp + 68)
                .linearGradient({
                  direction: GradientDirection.Bottom,
                  colors: [['rgba(9,13,18,0.55)', 0.0], ['rgba(9,13,18,0.0)', 1.0]]
                })

              Button({ type: ButtonType.Circle }) {
                Image($r('app.media.ic_back'))
                  .width(22)
                  .height(22)
                  .fillColor('#FFFFFF')
              }
              .width(Spacing.touchMin)
              .height(Spacing.touchMin)
              .backgroundColor('rgba(15, 23, 42, 0.56)')
              .margin({ left: Spacing.lg, top: this.appState.safeTopVp + Spacing.sm })
              .accessibilityText('返回首页')
              .onClick(() => {
                this.pageStack.pop();
              })
            }
            .width('100%')

            // Kit Identity & Stats
            Column({ space: Spacing.md }) {
              Row({ space: Spacing.sm }) {
                if (this.getLineLabel().length > 0) {
                  Text(this.getLineLabel())
                    .fontSize(TypeScale.caption)
                    .fontWeight(FontWeight.Bold)
                    .fontColor('#FFFFFF')
                    .padding({ left: 8, right: 8, top: 3, bottom: 3 })
                    .borderRadius(Radius.sm)
                    .backgroundColor(this.appState.navy())
                }
                if (this.detail && this.detail.product_line && this.detail.product_line.scale) {
                  Text(this.detail.product_line.scale)
                    .fontSize(TypeScale.caption)
                    .fontWeight(FontWeight.Medium)
                    .fontColor(this.appState.steel())
                    .padding({ left: 8, right: 8, top: 3, bottom: 3 })
                    .borderRadius(Radius.sm)
                    .backgroundColor(this.appState.steelSoft())
                }
                if (!this.isLoading) {
                  Row({ space: 4 }) {
                    Image(this.steps.length > 0 ? $r('app.media.ic_steps') : $r('app.media.ic_book'))
                      .width(13)
                      .height(13)
                      .fillColor(this.steps.length > 0 ? this.appState.emeraldText() : this.appState.steel())
                    Text(this.steps.length > 0
                      ? `单步精拼 · ${this.steps.length}步`
                      : (this.getTotalPartsCount() > 0 ? '说明书 + 部位找件' : '仅含说明书扫描页'))
                      .fontSize(TypeScale.caption)
                      .fontWeight(FontWeight.Medium)
                      .fontColor(this.steps.length > 0 ? this.appState.emeraldText() : this.appState.steel())
                      .fontFeature("'tnum' 1")
                  }
                  .padding({ left: 8, right: 8, top: 3, bottom: 3 })
                  .borderRadius(Radius.pill)
                  .backgroundColor(this.steps.length > 0 ? this.appState.emeraldSoft() : this.appState.steelSoft())
                }
              }

              Text(this.detail ? this.detail.name : this.param.kitName)
                .fontSize(TypeScale.title + 2)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.appState.textPrimary())

              if (this.detail && this.detail.series) {
                Text(this.detail.series.name)
                  .fontSize(TypeScale.label)
                  .fontColor(this.appState.textSecondary())
              }

              // 4-Column Stat Strip (inline for guaranteed ArkUI V2 reactivity)
              Row({ space: Spacing.sm }) {
                Column({ space: 2 }) {
                  Text(`${this.getTotalPartsCount()}`)
                    .fontSize(TypeScale.title - 1)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(this.appState.textPrimary())
                    .fontFeature("'tnum' 1")
                  Text('零件数')
                    .fontSize(TypeScale.caption)
                    .fontColor(this.appState.textSecondary())
                }
                .layoutWeight(1)
                .padding({ top: Spacing.md, bottom: Spacing.md })
                .borderRadius(Radius.md)
                .backgroundColor(this.appState.surfaceSubtle())

                Column({ space: 2 }) {
                  Text(`${this.structure ? this.structure.runners.length : (this.detail ? this.detail.runner_count : 0)}`)
                    .fontSize(TypeScale.title - 1)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(this.appState.textPrimary())
                    .fontFeature("'tnum' 1")
                  Text('板件')
                    .fontSize(TypeScale.caption)
                    .fontColor(this.appState.textSecondary())
                }
                .layoutWeight(1)
                .padding({ top: Spacing.md, bottom: Spacing.md })
                .borderRadius(Radius.md)
                .backgroundColor(this.appState.surfaceSubtle())

                Column({ space: 2 }) {
                  Text(`${this.structure ? this.structure.sections.length : (this.detail ? this.detail.section_count : 0)}`)
                    .fontSize(TypeScale.title - 1)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(this.appState.textPrimary())
                    .fontFeature("'tnum' 1")
                  Text('部位')
                    .fontSize(TypeScale.caption)
                    .fontColor(this.appState.textSecondary())
                }
                .layoutWeight(1)
                .padding({ top: Spacing.md, bottom: Spacing.md })
                .borderRadius(Radius.md)
                .backgroundColor(this.appState.surfaceSubtle())

                Column({ space: 2 }) {
                  Text(`${this.pages.length}`)
                    .fontSize(TypeScale.title - 1)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(this.appState.textPrimary())
                    .fontFeature("'tnum' 1")
                  Text('说明书页')
                    .fontSize(TypeScale.caption)
                    .fontColor(this.appState.textSecondary())
                }
                .layoutWeight(1)
                .padding({ top: Spacing.md, bottom: Spacing.md })
                .borderRadius(Radius.md)
                .backgroundColor(this.appState.surfaceSubtle())
              }
              .width('100%')

              // Error Recovery
              if (this.errorMessage.length > 0) {
                Column({ space: Spacing.sm }) {
                  Text(this.errorMessage)
                    .fontSize(TypeScale.label)
                    .fontColor(this.appState.accentHighlight())
                  Button({ type: ButtonType.Capsule }) {
                    Row({ space: 4 }) {
                      Image($r('app.media.ic_refresh'))
                        .width(14)
                        .height(14)
                        .fillColor('#FFFFFF')
                      Text('重新加载')
                        .fontSize(TypeScale.label)
                        .fontColor('#FFFFFF')
                    }
                    .padding({ left: 14, right: 16 })
                  }
                  .height(38)
                  .backgroundColor(this.appState.accent())
                  .onClick(() => {
                    this.loadData();
                  })
                }
                .width('100%')
                .padding(Spacing.lg)
                .borderRadius(Radius.md)
                .backgroundColor(this.appState.accentSoft())
              }

              if (this.isLoading) {
                Row({ space: Spacing.sm }) {
                  LoadingProgress()
                    .width(22)
                    .height(22)
                    .color(this.appState.accentHighlight())
                  Text('正在同步板件与说明书数据...')
                    .fontSize(TypeScale.label)
                    .fontColor(this.appState.textSecondary())
                }
                .width('100%')
                .padding({ top: Spacing.md, bottom: Spacing.md })
              }

              // Runner Overview Strip
              if (this.structure && this.structure.runners.length > 0) {
                Column({ space: Spacing.sm }) {
                  Row() {
                    Row({ space: 6 }) {
                      Image($r('app.media.ic_layers'))
                        .width(16)
                        .height(16)
                        .fillColor(this.appState.textPrimary())
                      Text('板件速览（点击查看红框分布）')
                        .fontSize(TypeScale.section)
                        .fontWeight(FontWeight.Bold)
                        .fontColor(this.appState.textPrimary())
                    }
                  }
                  .width('100%')

                  Scroll() {
                    Row({ space: Spacing.sm }) {
                      ForEach(this.structure.runners, (runner: KitRunner) => {
                        Column({ space: 6 }) {
                          Stack({ alignContent: Alignment.TopEnd }) {
                            if (MediaUrlResolver.defaultResolver.resolveRunnerImageUrl(runner.image_path, runner.full_image_path).length > 0) {
                              Image(MediaUrlResolver.defaultResolver.resolveRunnerImageUrl(runner.image_path, runner.full_image_path))
                                .width(84)
                                .height(104)
                                .objectFit(ImageFit.Cover)
                                .borderRadius(Radius.sm)
                                .backgroundColor(this.appState.surfaceSubtle())
                            } else {
                              Column()
                                .width(84)
                                .height(104)
                                .borderRadius(Radius.sm)
                                .backgroundColor(this.appState.surfaceSubtle())
                            }

                            if (this.getRunnerStats(runner.id).total > 0 && this.getRunnerStats(runner.id).remaining === 0) {
                              Stack({ alignContent: Alignment.Center }) {
                                Image($r('app.media.ic_check'))
                                  .width(12)
                                  .height(12)
                                  .fillColor('#FFFFFF')
                              }
                              .width(20)
                              .height(20)
                              .borderRadius(Radius.pill)
                              .backgroundColor(this.appState.emerald())
                              .margin(4)
                            }
                          }

                          Text(`板件 ${runner.label}`)
                            .fontSize(TypeScale.label)
                            .fontWeight(FontWeight.Bold)
                            .fontColor(this.appState.textPrimary())
                          Text(this.getRunnerStats(runner.id).remaining === 0 && this.getRunnerStats(runner.id).total > 0
                            ? '已清空'
                            : `剩 ${this.getRunnerStats(runner.id).remaining}/${this.getRunnerStats(runner.id).total}`)
                            .fontSize(11)
                            .fontColor(this.getRunnerStats(runner.id).remaining === 0 && this.getRunnerStats(runner.id).total > 0
                              ? this.appState.emeraldText()
                              : this.appState.textSecondary())
                            .fontFeature("'tnum' 1")
                        }
                        .width(96)
                        .padding(6)
                        .borderRadius(Radius.md)
                        .backgroundColor(this.appState.card())
                        .border({ width: 1, color: this.appState.border() })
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
                          this.openRunnerPreview(runner);
                        })
                      }, (r: KitRunner) => `${r.id}_${this.store.version}`)
                    }
                  }
                  .scrollable(ScrollDirection.Horizontal)
                  .scrollBar(BarState.Off)
                  .width('100%')
                }
                .width('100%')
                .margin({ top: Spacing.xs })
              }

              // Section List
              if (this.structure && this.structure.sections.length > 0) {
                Column({ space: Spacing.sm }) {
                  Row({ space: 6 }) {
                    Image($r('app.media.ic_grid'))
                      .width(16)
                      .height(16)
                      .fillColor(this.appState.textPrimary())
                    Text('部位清单')
                      .fontSize(TypeScale.section)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(this.appState.textPrimary())
                  }
                  .width('100%')

                  ForEach(this.structure.sections, (sec: KitSection) => {
                    Row({ space: Spacing.md }) {
                      Column({ space: 6 }) {
                        Row() {
                          Text(translateSectionName(sec.name))
                            .fontSize(TypeScale.body)
                            .fontWeight(FontWeight.Bold)
                            .fontColor(this.appState.textPrimary())
                            .layoutWeight(1)
                            .maxLines(1)
                            .textOverflow({ overflow: TextOverflow.Ellipsis })
                          Text(`${this.getSectionStats(sec).cut} / ${this.getSectionStats(sec).total}`)
                            .fontSize(TypeScale.label)
                            .fontWeight(FontWeight.Medium)
                            .fontColor(this.getSectionStats(sec).remaining === 0 && this.getSectionStats(sec).total > 0
                              ? this.appState.emeraldText()
                              : this.appState.textSecondary())
                            .fontFeature("'tnum' 1")
                        }
                        .width('100%')

                        Progress({
                          value: this.getSectionStats(sec).cut,
                          total: Math.max(1, this.getSectionStats(sec).total),
                          type: ProgressType.Linear
                        })
                          .width('100%')
                          .height(5)
                          .color(this.getSectionStats(sec).remaining === 0 && this.getSectionStats(sec).total > 0
                            ? this.appState.emerald()
                            : this.appState.accentHighlight())
                          .backgroundColor(this.appState.surfaceSubtle())
                      }
                      .layoutWeight(1)

                      Image($r('app.media.ic_chevron_right'))
                        .width(18)
                        .height(18)
                        .fillColor(this.appState.textMuted())
                    }
                    .width('100%')
                    .padding(Spacing.md)
                    .borderRadius(Radius.md)
                    .backgroundColor(this.appState.card())
                    .border({ width: 1, color: this.appState.border() })
                    .stateStyles({
                      normal: {
                        .scale({ x: 1, y: 1 })
                      },
                      pressed: {
                        .scale({ x: 0.98, y: 0.98 })
                      }
                    })
                    .animation({ duration: MotionTokens.fast, curve: Curve.EaseOut })
                    .onClick(() => {
                      this.enterWorkbench(sec.id, 'sections');
                    })
                  }, (sec: KitSection) => `${sec.id}_${this.store.version}`)
                }
                .width('100%')
              }
            }
            .padding({
              left: Spacing.lg,
              right: Spacing.lg,
              bottom: Spacing.xxl
            })
            .width('100%')
          }
          .width('100%')
        }
        .layoutWeight(1)
        .scrollBar(BarState.Off)
        .width('100%')

        // Sticky Bottom Primary CTA Dock
        Row({ space: Spacing.md }) {
          Column({ space: 2 }) {
            Text(this.getTotalPartsCount() === 0 ? '资料模式' : (this.getSavedCutCount() > 0 ? '已剪进度' : '准备就绪'))
              .fontSize(TypeScale.caption)
              .fontColor(this.appState.textSecondary())
            Text(this.getTotalPartsCount() === 0
              ? `说明书 ${this.pages.length} 页`
              : `${this.getSavedCutCount()} / ${this.getTotalPartsCount()} 件`)
              .fontSize(TypeScale.body)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.appState.textPrimary())
              .fontFeature("'tnum' 1")
          }
          .alignItems(HorizontalAlign.Start)

          Button({ type: ButtonType.Capsule }) {
            Row({ space: Spacing.sm }) {
              Text(this.getTotalPartsCount() === 0 ? '查看说明书' : (this.getSavedCutCount() > 0 ? '继续拼装' : '开始拼装'))
                .fontSize(TypeScale.section)
                .fontWeight(FontWeight.Bold)
                .fontColor('#FFFFFF')
              Image($r('app.media.ic_arrow_right'))
                .width(18)
                .height(18)
                .fillColor('#FFFFFF')
            }
          }
          .layoutWeight(1)
          .height(Spacing.dockButtonH)
          .backgroundColor(this.appState.accent())
          .enabled(!this.isLoading)
          .opacity(this.isLoading ? 0.5 : 1.0)
          .onClick(() => {
            const targetMode: string = (this.steps.length === 0 && this.getTotalPartsCount() === 0 && this.pages.length > 0) ? 'pages' : '';
            this.enterWorkbench('', targetMode);
          })
        }
        .width('100%')
        .padding({
          left: Spacing.lg,
          right: Spacing.lg,
          top: Spacing.md,
          bottom: Math.max(Spacing.lg, this.appState.safeBottomVp + Spacing.sm)
        })
        .backgroundColor(this.appState.dockBg())
        .border({ width: { top: 1 }, color: this.appState.border() })
      }
      .width('100%')
      .height('100%')
      .backgroundColor(this.appState.bg())
      .bindSheet(this.showRunnerSheet, this.buildRunnerSheet(), {
        height: '88%',
        dragBar: true,
        showClose: false,
        backgroundColor: this.appState.card(),
        shouldDismiss: (sheetDismiss: SheetDismiss) => {
          this.showRunnerSheet = false;
          sheetDismiss.dismiss();
        },
        onDisappear: () => {
          this.showRunnerSheet = false;
        }
      })
    }
    .hideTitleBar(true)
    .onReady((ctx: NavDestinationContext) => {
      this.pageStack = ctx.pathStack;
      const incoming: NavKitParam = ctx.pathInfo.param as NavKitParam;
      if (incoming && incoming.kitId) {
        this.param = incoming;
        this.loadData();
      }
    })
  }
}
