import { AppState, MotionTokens, Radius, Spacing, TypeScale } from '../theme/GunplaTheme';
import { ManualStepRegion } from '../model/VedaModels';
import {
  clampPanOffset,
  clampScale,
  computeFitRect,
  computeFocusTransform,
  FitRect,
  MANUAL_ZOOM_SPEC,
  PanOffset,
  projectNormalizedRect,
  ZoomTransform
} from '../utils/ViewportGeometry';

@ComponentV2
export struct ZoomableManualView {
  @Param imageUrl: string = '';
  @Param highlightRegion: ManualStepRegion | null = null;
  @Param hintText: string = '双指缩放 / 双击放大';
  @Param showHint: boolean = false;
  @Event onImageLoaded: (w: number, h: number) => void = (_w: number, _h: number) => {};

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
  @Local isLoading: boolean = true;
  @Local loadFailed: boolean = false;

  private appState: AppState = AppState.instance;

  @Monitor('imageUrl')
  onUrlChanged(): void {
    this.isLoading = true;
    this.loadFailed = false;
    this.resetTransform(false);
  }

  private getFitRect(): FitRect {
    return computeFitRect(this.vpW, this.vpH, this.natW, this.natH);
  }

  private clampPan(tx: number, ty: number, scale: number): void {
    const clamped: PanOffset = clampPanOffset(
      tx,
      ty,
      scale,
      this.getFitRect(),
      this.vpW,
      this.vpH,
      MANUAL_ZOOM_SPEC
    );
    this.panX = clamped.x;
    this.panY = clamped.y;
  }

  private resetTransform(animated: boolean): void {
    const apply = (): void => {
      this.zoomScale = MANUAL_ZOOM_SPEC.minScale;
      this.baseScale = MANUAL_ZOOM_SPEC.minScale;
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

  private toggleDoubleTapZoom(): void {
    if (this.zoomScale > MANUAL_ZOOM_SPEC.doubleTapResetThreshold) {
      this.resetTransform(true);
      return;
    }
    const transform: ZoomTransform = this.highlightRegion
      ? computeFocusTransform(
        this.highlightRegion.x,
        this.highlightRegion.y,
        this.highlightRegion.w,
        this.highlightRegion.h,
        this.vpW,
        this.vpH,
        this.natW,
        this.natH,
        MANUAL_ZOOM_SPEC
      )
      : { scale: MANUAL_ZOOM_SPEC.focusScale, panX: 0, panY: 0 };

    this.getUIContext().animateTo({ duration: MotionTokens.focusZoom, curve: Curve.EaseOut }, () => {
      this.zoomScale = transform.scale;
      this.baseScale = transform.scale;
      this.panX = transform.panX;
      this.panY = transform.panY;
      this.basePanX = transform.panX;
      this.basePanY = transform.panY;
    });
  }

  private getHighlightBox(): FitRect {
    const r: ManualStepRegion | null = this.highlightRegion;
    if (!r) {
      return { x: 0, y: 0, w: 0, h: 0 };
    }
    return projectNormalizedRect(
      r.x,
      r.y,
      r.w,
      r.h,
      this.getFitRect(),
      MANUAL_ZOOM_SPEC.minBoxSizeVp
    );
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      // Inner zoom + pan stage (pan outer, scale inner for exact deterministic coordinates)
      Stack() {
        Stack() {
          if (this.imageUrl.length > 0 && !this.loadFailed) {
            Image(this.imageUrl)
              .width('100%')
              .height('100%')
              .objectFit(ImageFit.Contain)
              .draggable(false)
              .onComplete((event) => {
                this.isLoading = false;
                if (event && event.width > 0 && event.height > 0) {
                  this.natW = event.width;
                  this.natH = event.height;
                  this.onImageLoaded(event.width, event.height);
                }
              })
              .onError(() => {
                this.isLoading = false;
                this.loadFailed = true;
              })
          }

          if (this.highlightRegion && !this.loadFailed && this.vpW > 0 && this.vpH > 0) {
            Stack()
              .position({ x: this.getHighlightBox().x, y: this.getHighlightBox().y })
              .width(this.getHighlightBox().w)
              .height(this.getHighlightBox().h)
              .border({ width: 2.5, color: this.appState.accentHighlight(), radius: 4 })
              .backgroundColor('rgba(239, 68, 68, 0.16)')
              .hitTestBehavior(HitTestMode.None)
          }
        }
        .width('100%')
        .height('100%')
        .scale({ x: this.zoomScale, y: this.zoomScale, centerX: '50%', centerY: '50%' })
      }
      .width('100%')
      .height('100%')
      .translate({ x: this.panX, y: this.panY })

      if (this.isLoading && !this.loadFailed && this.imageUrl.length > 0) {
        Column({ space: Spacing.sm }) {
          LoadingProgress()
            .width(32)
            .height(32)
            .color(this.appState.accentHighlight())
          Text('正在加载图纸...')
            .fontSize(TypeScale.caption)
            .fontColor(this.appState.textSecondary())
        }
      }

      if (this.loadFailed || this.imageUrl.length === 0) {
        Column({ space: Spacing.sm }) {
          Image($r('app.media.ic_book'))
            .width(32)
            .height(32)
            .fillColor(this.appState.textMuted())
          Text(this.loadFailed ? '图纸加载失败，请检查网络' : '暂无可用图纸')
            .fontSize(TypeScale.label)
            .fontColor(this.appState.textSecondary())
          if (this.loadFailed) {
            Button({ type: ButtonType.Capsule }) {
              Row({ space: 4 }) {
                Image($r('app.media.ic_refresh'))
                  .width(14)
                  .height(14)
                  .fillColor('#FFFFFF')
                Text('重试')
                  .fontSize(TypeScale.label)
                  .fontColor('#FFFFFF')
              }
              .padding({ left: 12, right: 14 })
            }
            .height(36)
            .backgroundColor(this.appState.accent())
            .onClick(() => {
              this.loadFailed = false;
              this.isLoading = true;
            })
          }
        }
      }

      // Reset zoom floating pill (only visible when zoomed)
      if (this.zoomScale > MANUAL_ZOOM_SPEC.headerResetThreshold) {
        Button({ type: ButtonType.Capsule }) {
          Row({ space: 4 }) {
            Image($r('app.media.ic_fit'))
              .width(14)
              .height(14)
              .fillColor('#FFFFFF')
            Text('复位')
              .fontSize(TypeScale.caption)
              .fontWeight(FontWeight.Medium)
              .fontColor('#FFFFFF')
          }
          .padding({ left: 10, right: 12 })
        }
        .height(34)
        .backgroundColor('rgba(15, 23, 42, 0.78)')
        .position({ x: Spacing.md, y: Spacing.md })
        .accessibilityText('重置图纸缩放')
        .onClick(() => {
          this.resetTransform(true);
        })
      } else if (this.showHint && !this.isLoading && !this.loadFailed) {
        Text(this.hintText)
          .fontSize(TypeScale.caption)
          .fontColor('#FFFFFF')
          .padding({ left: 10, right: 10, top: 4, bottom: 4 })
          .borderRadius(Radius.pill)
          .backgroundColor('rgba(15, 23, 42, 0.56)')
          .position({ x: Spacing.md, y: Spacing.md })
          .hitTestBehavior(HitTestMode.None)
      }
    }
    .width('100%')
    .height('100%')
    .clip(true)
    .backgroundColor(this.appState.isDarkMode ? '#0D1219' : '#FFFFFF')
    .onAreaChange((_oldVal: Area, newVal: Area) => {
      const w: number = Number(newVal.width);
      const h: number = Number(newVal.height);
      if (w > 0 && h > 0) {
        this.vpW = w;
        this.vpH = h;
      }
    })
    .gesture(
      GestureGroup(
        GestureMode.Parallel,
        TapGesture({ count: 2 })
          .onAction(() => {
            this.toggleDoubleTapZoom();
          }),
        PinchGesture({ fingers: 2 })
          .onActionStart(() => {
            this.baseScale = this.zoomScale;
          })
          .onActionUpdate((event: GestureEvent) => {
            const nextScale: number = clampScale(this.baseScale * event.scale, MANUAL_ZOOM_SPEC);
            this.zoomScale = nextScale;
            this.clampPan(this.panX, this.panY, nextScale);
          })
          .onActionEnd(() => {
            this.baseScale = this.zoomScale;
            this.basePanX = this.panX;
            this.basePanY = this.panY;
            if (this.zoomScale < MANUAL_ZOOM_SPEC.snapBackThreshold) {
              this.resetTransform(true);
            }
          }),
        PanGesture({ fingers: 1, distance: 4 })
          .onActionStart(() => {
            this.basePanX = this.panX;
            this.basePanY = this.panY;
          })
          .onActionUpdate((event: GestureEvent) => {
            if (this.zoomScale <= MANUAL_ZOOM_SPEC.activePanScaleThreshold) {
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
  }
}
