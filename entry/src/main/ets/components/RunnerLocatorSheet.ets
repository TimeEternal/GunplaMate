import { AppState, MotionTokens, Radius, Spacing, TypeScale } from '../theme/GunplaTheme';
import { HapticHelper } from '../services/harmony/HapticsAndWindow';
import {
  KitRunner,
  KitRunnerRegion,
  KitSectionPart,
  KitStructure,
  RunnerStats
} from '../model/VedaModels';
import { KitStructureResolver } from '../services/build/KitStructureResolver';
import { MediaUrlResolver } from '../services/network/VedaApiService';
import { BuildProgressStore } from '../services/storage/BuildProgressStore';
import {
  clampPanOffset,
  clampScale,
  computeFitRect,
  computeFocusTransform,
  FitRect,
  PanOffset,
  projectNormalizedRect,
  RUNNER_ZOOM_SPEC,
  ZoomTransform
} from '../utils/ViewportGeometry';

interface OverlayRect {
  regionKey: string;
  x: number;
  y: number;
  w: number;
  h: number;
  partId: string;
  label: string;
  isFocused: boolean;
  isCut: boolean;
}

@ComponentV2
export struct RunnerLocatorSheet {
  @Param kitId: string = '';
  @Param runner: KitRunner = {
    id: '',
    kit_id: '',
    kind: 'runner',
    label: '',
    color: null,
    material: null,
    copies: null,
    image_path: null,
    full_image_path: null,
    image_width: null,
    image_height: null
  };
  @Param allPartsOnRunner: KitSectionPart[] = [];
  @Param contextPartIds: string[] = [];
  @Param initialFocusPartId: string = '';
  @Param structure: KitStructure | null = null;
  @Event onClose: () => void = () => {};

  @Local focusedPartId: string = '';
  @Local showAllOnRunner: boolean = false;
  @Local vpW: number = 0;
  @Local vpH: number = 0;
  @Local natW: number = 1;
  @Local natH: number = 1;
  @Local zoomScale: number = 1.0;
  @Local baseScale: number = 1.0;
  @Local panX: number = 0;
  @Local panY: number = 0;
  @Local basePanX: number = 0;
  @Local basePanY: number = 0;
  @Local imgLoading: boolean = true;
  @Local imgError: boolean = false;
  @Local statusHint: string = '';

  private appState: AppState = AppState.instance;
  private store: BuildProgressStore = BuildProgressStore.instance;
  private mediaResolver: MediaUrlResolver = MediaUrlResolver.defaultResolver;
  private hasAutoFocused: boolean = false;

  // Memoized overlay cache so pinch-zoom/pan frames do zero array/Set allocations
  private cachedOverlayKey: string = '';
  private cachedOverlays: OverlayRect[] = [];

  aboutToAppear(): void {
    if (this.runner.image_width && this.runner.image_width > 0 &&
      this.runner.image_height && this.runner.image_height > 0) {
      this.natW = this.runner.image_width;
      this.natH = this.runner.image_height;
    }
    if (this.initialFocusPartId.length > 0) {
      this.focusedPartId = this.initialFocusPartId;
    } else if (this.contextPartIds.length > 0) {
      this.focusedPartId = this.contextPartIds[0];
    } else if (this.allPartsOnRunner.length > 0) {
      this.focusedPartId = this.allPartsOnRunner[0].id;
    }
    if (this.contextPartIds.length === 0) {
      this.showAllOnRunner = true;
    }
  }

  private getRunnerImageUrl(): string {
    return this.mediaResolver.resolveRunnerImageUrl(this.runner.image_path, this.runner.full_image_path);
  }

  private getRunnerStats(): RunnerStats {
    const _v: number = this.store.version;
    if (_v < 0) {
      return { runnerId: this.runner.id, total: 0, cut: 0, remaining: 0 };
    }
    return this.store.getRunnerStats(this.kitId, this.structure, this.runner.id);
  }

  private getDisplayParts(): KitSectionPart[] {
    if (this.showAllOnRunner || this.contextPartIds.length === 0) {
      return this.allPartsOnRunner;
    }
    const idSet: Set<string> = new Set<string>(this.contextPartIds);
    const filtered: KitSectionPart[] = [];
    for (let i: number = 0; i < this.allPartsOnRunner.length; i++) {
      if (idSet.has(this.allPartsOnRunner[i].id)) {
        filtered.push(this.allPartsOnRunner[i]);
      }
    }
    return filtered.length > 0 ? filtered : this.allPartsOnRunner;
  }

  private getFocusedPart(): KitSectionPart | null {
    for (let i: number = 0; i < this.allPartsOnRunner.length; i++) {
      if (this.allPartsOnRunner[i].id === this.focusedPartId) {
        return this.allPartsOnRunner[i];
      }
    }
    const list: KitSectionPart[] = this.getDisplayParts();
    return list.length > 0 ? list[0] : null;
  }

  private formatPartCode(part: KitSectionPart): string {
    return KitStructureResolver.formatPartCode(this.runner.label, part.label);
  }

  private getFitRect(): FitRect {
    return computeFitRect(this.vpW, this.vpH, this.natW, this.natH);
  }

  private getOverlays(): OverlayRect[] {
    const version: number = this.store.version;
    if (version < 0 || this.vpW <= 0 || this.vpH <= 0) {
      return [];
    }
    const cacheKey: string =
      `${this.kitId}|${this.runner.id}|${this.showAllOnRunner}|${this.focusedPartId}|${this.vpW}|${this.vpH}|${this.natW}|${this.natH}|${version}|${this.allPartsOnRunner.length}|${this.contextPartIds.length}`;
    if (cacheKey === this.cachedOverlayKey) {
      return this.cachedOverlays;
    }

    const fit: FitRect = this.getFitRect();
    const parts: KitSectionPart[] = this.getDisplayParts();
    const rects: OverlayRect[] = [];
    // Pass 0 draws non-focused parts; Pass 1 draws focused part on top
    for (let pass: number = 0; pass < 2; pass++) {
      for (let i: number = 0; i < parts.length; i++) {
        const p: KitSectionPart = parts[i];
        const isFocused: boolean = p.id === this.focusedPartId;
        if ((pass === 0 && isFocused) || (pass === 1 && !isFocused)) {
          continue;
        }
        if (!p.runner_regions || p.runner_regions.length === 0) {
          continue;
        }
        const cut: boolean = this.store.isPartCut(this.kitId, p.id);
        const code: string = this.formatPartCode(p);
        for (let r: number = 0; r < p.runner_regions.length; r++) {
          const rg: KitRunnerRegion = p.runner_regions[r];
          const proj: FitRect = projectNormalizedRect(
            rg.x,
            rg.y,
            rg.w,
            rg.h,
            fit,
            RUNNER_ZOOM_SPEC.minBoxSizeVp
          );
          rects.push({
            regionKey: `${p.id}_${r}`,
            x: proj.x,
            y: proj.y,
            w: proj.w,
            h: proj.h,
            partId: p.id,
            label: code,
            isFocused: isFocused,
            isCut: cut
          });
        }
      }
    }
    this.cachedOverlayKey = cacheKey;
    this.cachedOverlays = rects;
    return rects;
  }

  private clampPan(tx: number, ty: number, scale: number): void {
    const clamped: PanOffset = clampPanOffset(
      tx,
      ty,
      scale,
      this.getFitRect(),
      this.vpW,
      this.vpH,
      RUNNER_ZOOM_SPEC
    );
    this.panX = clamped.x;
    this.panY = clamped.y;
  }

  private focusOnPart(partId: string, animated: boolean): void {
    this.focusedPartId = partId;
    let targetPart: KitSectionPart | null = null;
    for (let i: number = 0; i < this.allPartsOnRunner.length; i++) {
      if (this.allPartsOnRunner[i].id === partId) {
        targetPart = this.allPartsOnRunner[i];
        break;
      }
    }
    if (!targetPart || !targetPart.runner_regions || targetPart.runner_regions.length === 0 ||
      this.vpW <= 0 || this.vpH <= 0) {
      return;
    }
    const rg: KitRunnerRegion = targetPart.runner_regions[0];
    const transform: ZoomTransform = computeFocusTransform(
      rg.x,
      rg.y,
      rg.w,
      rg.h,
      this.vpW,
      this.vpH,
      this.natW,
      this.natH,
      RUNNER_ZOOM_SPEC
    );

    const apply = (): void => {
      this.zoomScale = transform.scale;
      this.baseScale = transform.scale;
      this.panX = transform.panX;
      this.panY = transform.panY;
      this.basePanX = transform.panX;
      this.basePanY = transform.panY;
    };
    if (animated) {
      this.getUIContext().animateTo({ duration: MotionTokens.focusZoom, curve: Curve.EaseOut }, apply);
    } else {
      apply();
    }
  }

  private resetZoom(animated: boolean): void {
    const apply = (): void => {
      this.zoomScale = RUNNER_ZOOM_SPEC.minScale;
      this.baseScale = RUNNER_ZOOM_SPEC.minScale;
      this.panX = 0;
      this.panY = 0;
      this.basePanX = 0;
      this.basePanY = 0;
    };
    if (animated) {
      this.getUIContext().animateTo({ duration: MotionTokens.normal, curve: Curve.EaseOut }, apply);
    } else {
      apply();
    }
  }

  private handlePrimaryToggleCut(): void {
    const focused: KitSectionPart | null = this.getFocusedPart();
    if (!focused) {
      return;
    }
    const nowCut: boolean = this.store.togglePartCut(this.kitId, focused.id);
    if (!nowCut) {
      HapticHelper.lightTap();
      this.statusHint = `已撤销 ${this.formatPartCode(focused)}`;
      return;
    }
    const stats: RunnerStats = this.getRunnerStats();
    if (stats.remaining === 0 && stats.total > 0) {
      HapticHelper.successPulse();
      this.statusHint = `板件 ${this.runner.label} 已全部剪完，可以收走`;
      this.resetZoom(true);
      return;
    }
    HapticHelper.softTick();
    const displayList: KitSectionPart[] = this.getDisplayParts();
    for (let i: number = 0; i < displayList.length; i++) {
      const candidate: KitSectionPart = displayList[i];
      if (candidate.id !== focused.id && !this.store.isPartCut(this.kitId, candidate.id)) {
        this.statusHint = `已自动定位下一件：${this.formatPartCode(candidate)}`;
        this.focusOnPart(candidate.id, true);
        return;
      }
    }
    this.statusHint = `当前筛选的板件 ${this.runner.label} 零件已全部剪完`;
  }

  build() {
    Column() {
      // Sheet Header
      Row({ space: Spacing.sm }) {
        Row({ space: 6 }) {
          Text(`板件 ${this.runner.label}`)
            .fontSize(TypeScale.section)
            .fontWeight(FontWeight.Bold)
            .fontColor('#FFFFFF')
            .padding({ left: 10, right: 10, top: 4, bottom: 4 })
            .borderRadius(Radius.sm)
            .backgroundColor(this.appState.navy())

          Column({ space: 2 }) {
            Text(this.getRunnerStats().remaining === 0 && this.getRunnerStats().total > 0
              ? '本盒已清空'
              : `本盒剩 ${this.getRunnerStats().remaining} / ${this.getRunnerStats().total} 件`)
              .fontSize(TypeScale.label)
              .fontWeight(FontWeight.Medium)
              .fontColor(this.getRunnerStats().remaining === 0 && this.getRunnerStats().total > 0
                ? this.appState.emeraldText()
                : this.appState.textPrimary())
              .fontFeature("'tnum' 1")
            if (this.runner.color && this.runner.color.length > 0) {
              Text(this.runner.color)
                .fontSize(TypeScale.caption)
                .fontColor(this.appState.textSecondary())
            }
          }
          .alignItems(HorizontalAlign.Start)
        }
        .layoutWeight(1)

        Button({ type: ButtonType.Capsule }) {
          Row({ space: 4 }) {
            Image($r('app.media.ic_fit'))
              .width(14)
              .height(14)
              .fillColor(this.appState.textPrimary())
            Text(this.zoomScale > RUNNER_ZOOM_SPEC.headerResetThreshold ? '全图' : '聚焦')
              .fontSize(TypeScale.caption)
              .fontWeight(FontWeight.Medium)
              .fontColor(this.appState.textPrimary())
          }
          .padding({ left: 10, right: 12 })
        }
        .height(Spacing.touchMin)
        .backgroundColor(this.appState.surfaceSubtle())
        .border({ width: 1, color: this.appState.border() })
        .accessibilityText(this.zoomScale > RUNNER_ZOOM_SPEC.headerResetThreshold ? '显示板件全图' : '聚焦当前零件')
        .onClick(() => {
          HapticHelper.lightTap();
          if (this.zoomScale > RUNNER_ZOOM_SPEC.headerResetThreshold) {
            this.resetZoom(true);
          } else if (this.focusedPartId.length > 0) {
            this.focusOnPart(this.focusedPartId, true);
          }
        })

        Button({ type: ButtonType.Circle }) {
          Image($r('app.media.ic_close'))
            .width(18)
            .height(18)
            .fillColor(this.appState.textPrimary())
        }
        .width(Spacing.touchMin)
        .height(Spacing.touchMin)
        .backgroundColor(this.appState.surfaceSubtle())
        .accessibilityText('关闭板件定位弹窗')
        .onClick(() => {
          this.onClose();
        })
      }
      .width('100%')
      .padding({ left: Spacing.lg, right: Spacing.lg, top: Spacing.sm, bottom: Spacing.sm })

      // Mode Toggle Pills (when context parts subset exists)
      if (this.contextPartIds.length > 0) {
        Row({ space: Spacing.sm }) {
          Button({ type: ButtonType.Capsule }) {
            Text(`当前步骤/部位 (${this.contextPartIds.length})`)
              .fontSize(TypeScale.caption)
              .fontWeight(FontWeight.Medium)
              .fontColor(!this.showAllOnRunner ? '#FFFFFF' : this.appState.textSecondary())
              .fontFeature("'tnum' 1")
              .padding({ left: 12, right: 12 })
          }
          .height(34)
          .backgroundColor(!this.showAllOnRunner ? this.appState.navy() : this.appState.surfaceSubtle())
          .onClick(() => {
            this.showAllOnRunner = false;
            if (this.contextPartIds.length > 0) {
              this.focusOnPart(this.contextPartIds[0], true);
            }
          })

          Button({ type: ButtonType.Capsule }) {
            Text(`显示全板件 (${this.allPartsOnRunner.length})`)
              .fontSize(TypeScale.caption)
              .fontWeight(FontWeight.Medium)
              .fontColor(this.showAllOnRunner ? '#FFFFFF' : this.appState.textSecondary())
              .fontFeature("'tnum' 1")
              .padding({ left: 12, right: 12 })
          }
          .height(34)
          .backgroundColor(this.showAllOnRunner ? this.appState.navy() : this.appState.surfaceSubtle())
          .onClick(() => {
            this.showAllOnRunner = true;
            this.resetZoom(true);
          })

          Blank()
        }
        .width('100%')
        .padding({ left: Spacing.lg, right: Spacing.lg, bottom: Spacing.sm })
      }

      // Runner Empty Celebration Banner
      if (this.getRunnerStats().total > 0 && this.getRunnerStats().remaining === 0) {
        Row({ space: Spacing.sm }) {
          Image($r('app.media.ic_sparkle_done'))
            .width(18)
            .height(18)
            .fillColor(this.appState.emeraldText())
          Text(`板件 ${this.runner.label} 零件已全部剪完，可以收起来啦`)
            .fontSize(TypeScale.label)
            .fontWeight(FontWeight.Medium)
            .fontColor(this.appState.emeraldText())
            .layoutWeight(1)
        }
        .width('92%')
        .padding({ left: Spacing.md, right: Spacing.md, top: Spacing.sm, bottom: Spacing.sm })
        .margin({ bottom: Spacing.sm })
        .borderRadius(Radius.md)
        .backgroundColor(this.appState.emeraldSoft())
      }

      // Interactive Runner Photo Canvas
      Stack({ alignContent: Alignment.Center }) {
        Stack() {
          Stack() {
            if (this.getRunnerImageUrl().length > 0 && !this.imgError) {
              Image(this.getRunnerImageUrl())
                .width('100%')
                .height('100%')
                .objectFit(ImageFit.Contain)
                .draggable(false)
                .onComplete((event) => {
                  this.imgLoading = false;
                  if (event && event.width > 0 && event.height > 0) {
                    this.natW = event.width;
                    this.natH = event.height;
                  }
                  if (!this.hasAutoFocused && this.focusedPartId.length > 0 && this.vpW > 0) {
                    this.hasAutoFocused = true;
                    this.focusOnPart(this.focusedPartId, true);
                  }
                })
                .onError(() => {
                  this.imgLoading = false;
                  this.imgError = true;
                })
            }

            // Highlight Overlays (stable ForEach keys — never torn down during pinch-zoom;
            // Deuteranopia-safe dashed border for uncut siblings vs solid border for focused/cut)
            ForEach(this.getOverlays(), (ov: OverlayRect) => {
              Column()
                .position({ x: ov.x, y: ov.y })
                .width(ov.w)
                .height(ov.h)
                .border({
                  width: (ov.isFocused ? 2.6 : (ov.isCut ? 1.8 : 2.0)) /
                    Math.max(1, this.zoomScale * RUNNER_ZOOM_SPEC.strokeScaleDamping),
                  color: ov.isFocused
                    ? this.appState.accentHighlight()
                    : (ov.isCut ? this.appState.emerald() : this.appState.amberStroke()),
                  style: (!ov.isFocused && !ov.isCut) ? BorderStyle.Dashed : BorderStyle.Solid,
                  radius: 3
                })
                .backgroundColor(ov.isFocused
                  ? 'rgba(239, 68, 68, 0.20)'
                  : (ov.isCut ? 'rgba(16, 185, 129, 0.14)' : 'rgba(245, 158, 11, 0.18)'))
                .onClick(() => {
                  HapticHelper.lightTap();
                  this.statusHint = '';
                  this.focusOnPart(ov.partId, true);
                })
            }, (ov: OverlayRect) => `box_${ov.regionKey}_${ov.isFocused}_${ov.isCut}`)

            // Single-line Floating Labels & Deuteranopia Check Badges (stable ForEach keys)
            ForEach(this.getOverlays(), (ov: OverlayRect) => {
              if (ov.isFocused || !this.showAllOnRunner || ov.isCut) {
                Row({ space: 2 }) {
                  if (ov.isCut) {
                    Image($r('app.media.ic_check'))
                      .width(8)
                      .height(8)
                      .fillColor('#FFFFFF')
                  } else if (ov.isFocused) {
                    Image($r('app.media.ic_crosshair'))
                      .width(8)
                      .height(8)
                      .fillColor('#FFFFFF')
                  }
                  if (ov.isFocused || !this.showAllOnRunner) {
                    Text(ov.label)
                      .fontSize(9)
                      .fontWeight(FontWeight.Bold)
                      .fontColor('#FFFFFF')
                      .maxLines(1)
                      .fontFeature("'tnum' 1")
                  }
                }
                .padding({ left: 4, right: 4, top: 1, bottom: 1 })
                .borderRadius(3)
                .border({ width: 0.75, color: 'rgba(255, 255, 255, 0.4)' })
                .backgroundColor(ov.isFocused
                  ? this.appState.accentHighlight()
                  : (ov.isCut ? this.appState.emerald() : '#B45309'))
                .position({ x: ov.x, y: Math.max(2, ov.y - 15) })
                .scale({
                  x: 1 / Math.max(1, this.zoomScale * RUNNER_ZOOM_SPEC.badgeScaleDamping),
                  y: 1 / Math.max(1, this.zoomScale * RUNNER_ZOOM_SPEC.badgeScaleDamping),
                  centerX: 0,
                  centerY: '100%'
                })
                .hitTestBehavior(HitTestMode.None)
              }
            }, (ov: OverlayRect) => `lbl_${ov.regionKey}_${ov.isFocused}_${ov.isCut}_${this.showAllOnRunner}`)
          }
          .width('100%')
          .height('100%')
          .scale({ x: this.zoomScale, y: this.zoomScale, centerX: '50%', centerY: '50%' })
        }
        .width('100%')
        .height('100%')
        .translate({ x: this.panX, y: this.panY })

        if (this.imgLoading && !this.imgError) {
          Column({ space: Spacing.sm }) {
            LoadingProgress()
              .width(34)
              .height(34)
              .color(this.appState.accentHighlight())
            Text('正在加载板件高清图...')
              .fontSize(TypeScale.caption)
              .fontColor(this.appState.textSecondary())
          }
        }

        if (this.imgError || this.getRunnerImageUrl().length === 0) {
          Column({ space: Spacing.sm }) {
            Image($r('app.media.ic_layers'))
              .width(34)
              .height(34)
              .fillColor(this.appState.textMuted())
            Text('该板件暂无实拍定位图')
              .fontSize(TypeScale.label)
              .fontColor(this.appState.textSecondary())
          }
        }

        // Deuteranopia-safe Legend Strip (shape + icon + color)
        Row({ space: Spacing.md }) {
          Row({ space: 4 }) {
            Stack({ alignContent: Alignment.Center }) {
              Image($r('app.media.ic_crosshair'))
                .width(8)
                .height(8)
                .fillColor('#FFFFFF')
            }
            .width(12)
            .height(12)
            .borderRadius(3)
            .border({ width: 1, color: '#FFFFFF' })
            .backgroundColor(this.appState.accentHighlight())

            Text('当前零件')
              .fontSize(11)
              .fontColor('#FFFFFF')
          }
          Row({ space: 4 }) {
            Column()
              .width(11)
              .height(11)
              .border({
                width: 1.5,
                color: this.appState.amberStroke(),
                style: BorderStyle.Dashed,
                radius: 2
              })
            Text('同板件待剪')
              .fontSize(11)
              .fontColor('#FFFFFF')
          }
          Row({ space: 4 }) {
            Stack({ alignContent: Alignment.Center }) {
              Image($r('app.media.ic_check'))
                .width(8)
                .height(8)
                .fillColor('#FFFFFF')
            }
            .width(12)
            .height(12)
            .borderRadius(3)
            .backgroundColor(this.appState.emerald())

            Text('已剪')
              .fontSize(11)
              .fontColor('#FFFFFF')
          }
        }
        .padding({ left: 10, right: 10, top: 4, bottom: 4 })
        .borderRadius(Radius.pill)
        .backgroundColor('rgba(9, 13, 18, 0.78)')
        .position({ x: Spacing.md, y: Spacing.sm })
        .hitTestBehavior(HitTestMode.None)

        if (this.statusHint.length > 0) {
          Text(this.statusHint)
            .fontSize(TypeScale.caption)
            .fontWeight(FontWeight.Medium)
            .fontColor('#FFFFFF')
            .padding({ left: 12, right: 12, top: 6, bottom: 6 })
            .borderRadius(Radius.pill)
            .backgroundColor('rgba(15, 23, 42, 0.88)')
            .position({ x: Spacing.md, y: Math.max(8, this.vpH - 42) })
            .hitTestBehavior(HitTestMode.None)
        }
      }
      .layoutWeight(1)
      .width('100%')
      .clip(true)
      .backgroundColor(this.appState.isDarkMode ? '#05080B' : '#E9EDF2')
      .onAreaChange((_oldVal: Area, newVal: Area) => {
        const w: number = Number(newVal.width);
        const h: number = Number(newVal.height);
        if (w > 0 && h > 0) {
          this.vpW = w;
          this.vpH = h;
          if (!this.hasAutoFocused && !this.imgLoading && this.focusedPartId.length > 0) {
            this.hasAutoFocused = true;
            this.focusOnPart(this.focusedPartId, false);
          }
        }
      })
      .gesture(
        GestureGroup(
          GestureMode.Parallel,
          TapGesture({ count: 2 })
            .onAction(() => {
              if (this.zoomScale > RUNNER_ZOOM_SPEC.doubleTapResetThreshold) {
                this.resetZoom(true);
              } else if (this.focusedPartId.length > 0) {
                this.focusOnPart(this.focusedPartId, true);
              }
            }),
          PinchGesture({ fingers: 2 })
            .onActionStart(() => {
              this.baseScale = this.zoomScale;
            })
            .onActionUpdate((event: GestureEvent) => {
              const nextScale: number = clampScale(this.baseScale * event.scale, RUNNER_ZOOM_SPEC);
              this.zoomScale = nextScale;
              this.clampPan(this.panX, this.panY, nextScale);
            })
            .onActionEnd(() => {
              this.baseScale = this.zoomScale;
              this.basePanX = this.panX;
              this.basePanY = this.panY;
            }),
          PanGesture({ fingers: 1, distance: 4 })
            .onActionStart(() => {
              this.basePanX = this.panX;
              this.basePanY = this.panY;
            })
            .onActionUpdate((event: GestureEvent) => {
              if (this.zoomScale <= RUNNER_ZOOM_SPEC.activePanScaleThreshold) {
                return;
              }
              this.clampPan(this.basePanX + event.offsetX, this.basePanY + event.offsetY, this.zoomScale);
            })
            .onActionEnd(() => {
              this.basePanX = this.panX;
              this.basePanY = this.panY;
            })
        )
      )

      // Bottom Thumb-Zone Action Dock
      Column({ space: Spacing.sm }) {
        Scroll() {
          Row({ space: Spacing.sm }) {
            ForEach(this.getDisplayParts(), (p: KitSectionPart) => {
              Button({ type: ButtonType.Capsule }) {
                Row({ space: 4 }) {
                  if (this.store.version >= 0 && this.store.isPartCut(this.kitId, p.id)) {
                    Image($r('app.media.ic_check'))
                      .width(12)
                      .height(12)
                      .fillColor(this.focusedPartId === p.id ? '#FFFFFF' : this.appState.emeraldText())
                  }
                  Text(this.formatPartCode(p))
                    .fontSize(TypeScale.label)
                    .fontWeight(this.focusedPartId === p.id ? FontWeight.Bold : FontWeight.Medium)
                    .fontColor(this.focusedPartId === p.id
                      ? '#FFFFFF'
                      : (this.store.version >= 0 && this.store.isPartCut(this.kitId, p.id)
                        ? this.appState.emeraldText()
                        : this.appState.textPrimary()))
                    .fontFeature("'tnum' 1")
                }
                .padding({ left: 12, right: 12 })
              }
              .height(40)
              .backgroundColor(this.focusedPartId === p.id
                ? this.appState.accent()
                : (this.store.version >= 0 && this.store.isPartCut(this.kitId, p.id)
                  ? this.appState.emeraldSoft()
                  : this.appState.surfaceSubtle()))
              .border({
                width: 1,
                color: this.focusedPartId === p.id ? this.appState.accent() : this.appState.border()
              })
              .onClick(() => {
                HapticHelper.lightTap();
                this.statusHint = '';
                this.focusOnPart(p.id, true);
              })
            }, (p: KitSectionPart) => `${p.id}_${this.store.version}`)
          }
          .padding({ left: Spacing.lg, right: Spacing.lg })
        }
        .scrollable(ScrollDirection.Horizontal)
        .scrollBar(BarState.Off)
        .width('100%')

        // Focused part summary + Single Primary CTA
        if (this.getFocusedPart()) {
          Row({ space: Spacing.md }) {
            Stack({ alignContent: Alignment.Center }) {
              if (this.getFocusedPart()!.preview_image_path) {
                Image(this.mediaResolver.resolvePartPreviewUrl(this.getFocusedPart()!.preview_image_path))
                  .width(56)
                  .height(56)
                  .objectFit(ImageFit.Cover)
                  .borderRadius(Radius.md)
              } else {
                Image($r('app.media.ic_layers'))
                  .width(22)
                  .height(22)
                  .fillColor(this.appState.textMuted())
              }
            }
            .width(56)
            .height(56)
            .borderRadius(Radius.md)
            .backgroundColor(this.appState.surfaceSubtle())
            .border({ width: 1, color: this.appState.border() })

            Column({ space: 3 }) {
              Row({ space: 6 }) {
                Text(this.formatPartCode(this.getFocusedPart()!))
                  .fontSize(TypeScale.title)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.appState.textPrimary())
                  .fontFeature("'tnum' 1")

                if (this.getFocusedPart()!.quantity > 1) {
                  Text(`×${this.getFocusedPart()!.quantity}`)
                    .fontSize(TypeScale.caption)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(this.appState.amber())
                    .padding({ left: 6, right: 6, top: 2, bottom: 2 })
                    .borderRadius(Radius.pill)
                    .backgroundColor(this.appState.amberSoft())
                    .fontFeature("'tnum' 1")
                }
              }
              Text(this.store.version >= 0 && this.store.isPartCut(this.kitId, this.getFocusedPart()!.id)
                ? '已标记剪下'
                : '点选图中虚线框可切换同板件零件')
                .fontSize(TypeScale.caption)
                .fontColor(this.appState.textSecondary())
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
            }
            .alignItems(HorizontalAlign.Start)
            .layoutWeight(1)

            Button({ type: ButtonType.Capsule }) {
              Row({ space: 6 }) {
                Image($r('app.media.ic_check'))
                  .width(18)
                  .height(18)
                  .fillColor(this.store.version >= 0 && this.store.isPartCut(this.kitId, this.getFocusedPart()!.id)
                    ? this.appState.emeraldText()
                    : '#FFFFFF')
                Text(this.store.version >= 0 && this.store.isPartCut(this.kitId, this.getFocusedPart()!.id)
                  ? '已剪下 · 撤销'
                  : '标记已剪')
                  .fontSize(TypeScale.body)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.store.version >= 0 && this.store.isPartCut(this.kitId, this.getFocusedPart()!.id)
                    ? this.appState.emeraldText()
                    : '#FFFFFF')
              }
              .padding({ left: Spacing.lg, right: Spacing.lg })
            }
            .height(Spacing.dockButtonH)
            .backgroundColor(this.store.version >= 0 && this.store.isPartCut(this.kitId, this.getFocusedPart()!.id)
              ? this.appState.emeraldSoft()
              : this.appState.accent())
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
              this.handlePrimaryToggleCut();
            })
          }
          .width('100%')
          .padding({ left: Spacing.lg, right: Spacing.lg })
        }
      }
      .width('100%')
      .padding({ top: Spacing.sm, bottom: Math.max(Spacing.lg, this.appState.safeBottomVp + Spacing.sm) })
      .backgroundColor(this.appState.dockBg())
      .border({ width: { top: 1 }, color: this.appState.border() })
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.appState.card())
  }
}
