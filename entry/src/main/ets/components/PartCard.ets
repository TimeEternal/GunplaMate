import { AppState, MotionTokens, Radius, Spacing, TypeScale } from '../theme/GunplaTheme';
import { HapticHelper } from '../services/harmony/HapticsAndWindow';
import { ResolvedPartItem } from '../model/VedaModels';
import { VedaApiService } from '../services/network/VedaApiService';

@ComponentV2
export struct PartCard {
  @Param item: ResolvedPartItem = {
    part: {
      id: '',
      label: '',
      note: null,
      source: null,
      quantity: 1,
      runner_id: null,
      section_id: '',
      subsection_id: null,
      runner_part_id: null,
      runner_regions: [],
      preview_image_path: null
    },
    runnerLabel: '',
    displayCode: '',
    quantity: 1,
    sectionName: ''
  };
  @Param isCut: boolean = false;
  @Param runnerRemaining: number = -1;
  @Event onLocate: (item: ResolvedPartItem) => void = (_item: ResolvedPartItem) => {};
  @Event onToggleCut: (item: ResolvedPartItem) => void = (_item: ResolvedPartItem) => {};

  private appState: AppState = AppState.instance;

  private getPreviewUrl(): string {
    const path: string | null = this.item.part.preview_image_path;
    if (!path || path.length === 0) {
      return '';
    }
    return VedaApiService.instance.getMediaUrl(path, 'kit-images', 0);
  }

  private hasRunnerRegion(): boolean {
    return this.item.part.runner_id !== null && this.item.part.runner_id.length > 0;
  }

  @Builder
  private buildCheckButton() {
    Button({ type: ButtonType.Circle }) {
      Image($r('app.media.ic_check'))
        .width(20)
        .height(20)
        .fillColor(this.isCut ? '#FFFFFF' : this.appState.textMuted())
    }
    .width(46)
    .height(46)
    .backgroundColor(this.isCut ? this.appState.emerald() : this.appState.surfaceSubtle())
    .border({
      width: this.isCut ? 0 : 1.5,
      color: this.isCut ? this.appState.emerald() : this.appState.border()
    })
    .accessibilityText(this.isCut ? `取消标记已剪 ${this.item.displayCode}` : `标记已剪 ${this.item.displayCode}`)
    .stateStyles({
      normal: {
        .scale({ x: 1, y: 1 })
      },
      pressed: {
        .scale({ x: 0.92, y: 0.92 })
      }
    })
    .animation({ duration: MotionTokens.fast, curve: Curve.EaseOut })
    .onClick(() => {
      HapticHelper.softTick();
      this.onToggleCut(this.item);
    })
  }

  @Builder
  private buildLocateButton() {
    if (this.hasRunnerRegion()) {
      Button({ type: ButtonType.Capsule }) {
        Row({ space: 4 }) {
          Image($r('app.media.ic_crosshair'))
            .width(15)
            .height(15)
            .fillColor(this.isCut ? this.appState.textSecondary() : this.appState.accentHighlight())
          Text('定位')
            .fontSize(TypeScale.label)
            .fontWeight(FontWeight.Medium)
            .fontColor(this.isCut ? this.appState.textSecondary() : this.appState.accentHighlight())
        }
        .padding({ left: 10, right: 12 })
      }
      .height(Spacing.touchMin)
      .backgroundColor(this.isCut ? this.appState.surfaceSubtle() : this.appState.accentSoft())
      .border({
        width: 1,
        color: this.isCut ? this.appState.border() : this.appState.accentSoft()
      })
      .accessibilityText(`在板件图上定位 ${this.item.displayCode}`)
      .stateStyles({
        normal: {
          .scale({ x: 1, y: 1 })
        },
        pressed: {
          .scale({ x: 0.95, y: 0.95 })
        }
      })
      .animation({ duration: MotionTokens.fast, curve: Curve.EaseOut })
      .onClick(() => {
        HapticHelper.lightTap();
        this.onLocate(this.item);
      })
    }
  }

  @Builder
  private buildPartMeta() {
    Row({ space: Spacing.md }) {
      // Fixed 64x64 close-up image container (zero CLS)
      Stack({ alignContent: Alignment.Center }) {
        if (this.getPreviewUrl().length > 0) {
          Image(this.getPreviewUrl())
            .width(64)
            .height(64)
            .objectFit(ImageFit.Cover)
            .borderRadius(Radius.md)
            .alt($r('app.media.ic_layers'))
        } else {
          Image($r('app.media.ic_layers'))
            .width(24)
            .height(24)
            .fillColor(this.appState.textMuted())
        }

        if (this.isCut) {
          Column()
            .width(64)
            .height(64)
            .borderRadius(Radius.md)
            .backgroundColor('rgba(4, 120, 87, 0.24)')
        }
      }
      .width(64)
      .height(64)
      .borderRadius(Radius.md)
      .backgroundColor(this.appState.surfaceSubtle())
      .border({ width: 1, color: this.appState.border() })
      .onClick(() => {
        if (this.hasRunnerRegion()) {
          HapticHelper.lightTap();
          this.onLocate(this.item);
        }
      })

      Column({ space: 4 }) {
        Row({ space: Spacing.sm }) {
          Text(this.item.displayCode)
            .fontSize(TypeScale.partCode)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.isCut ? this.appState.textMuted() : this.appState.textPrimary())
            .decoration({
              type: this.isCut ? TextDecorationType.LineThrough : TextDecorationType.None
            })
            .fontFeature("'tnum' 1")

          if (this.item.quantity > 1) {
            Row({ space: 3 }) {
              Image($r('app.media.ic_alert'))
                .width(12)
                .height(12)
                .fillColor(this.appState.amber())
              Text(`需剪 ${this.item.quantity} 件`)
                .fontSize(TypeScale.caption)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.appState.amber())
                .fontFeature("'tnum' 1")
            }
            .padding({ left: 6, right: 6, top: 2, bottom: 2 })
            .borderRadius(Radius.pill)
            .backgroundColor(this.appState.amberSoft())
          }

          if (this.isCut) {
            Row({ space: 3 }) {
              Image($r('app.media.ic_check'))
                .width(12)
                .height(12)
                .fillColor(this.appState.emeraldText())
              Text('已剪')
                .fontSize(TypeScale.caption)
                .fontWeight(FontWeight.Medium)
                .fontColor(this.appState.emeraldText())
            }
            .padding({ left: 6, right: 6, top: 2, bottom: 2 })
            .borderRadius(Radius.pill)
            .backgroundColor(this.appState.emeraldSoft())
          }
        }
        .alignItems(VerticalAlign.Center)

        Row({ space: 6 }) {
          if (this.item.runnerLabel.length > 0) {
            Text(`板件 ${this.item.runnerLabel}`)
              .fontSize(TypeScale.caption)
              .fontWeight(FontWeight.Medium)
              .fontColor(this.appState.steel())
              .padding({ left: 6, right: 6, top: 2, bottom: 2 })
              .borderRadius(Radius.sm)
              .backgroundColor(this.appState.steelSoft())
          }

          if (this.runnerRemaining >= 0) {
            Text(this.runnerRemaining === 0 ? '该板件已清空' : `剩 ${this.runnerRemaining} 件`)
              .fontSize(TypeScale.caption)
              .fontColor(this.runnerRemaining === 0 ? this.appState.emeraldText() : this.appState.textSecondary())
              .fontFeature("'tnum' 1")
          }
        }

        if (this.item.part.note && this.item.part.note.trim().length > 0) {
          Text(this.item.part.note.trim())
            .fontSize(TypeScale.caption)
            .fontColor(this.appState.textSecondary())
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
        }
      }
      .alignItems(HorizontalAlign.Start)
      .layoutWeight(1)
    }
    .layoutWeight(1)
    .alignItems(VerticalAlign.Center)
    .onClick(() => {
      if (this.hasRunnerRegion()) {
        HapticHelper.lightTap();
        this.onLocate(this.item);
      }
    })
  }

  build() {
    Row({ space: Spacing.sm }) {
      if (this.appState.isLeftHanded) {
        this.buildCheckButton()
        this.buildLocateButton()
        this.buildPartMeta()
      } else {
        this.buildPartMeta()
        this.buildLocateButton()
        this.buildCheckButton()
      }
    }
    .width('100%')
    .padding({ left: Spacing.md, right: Spacing.md, top: Spacing.sm + 2, bottom: Spacing.sm + 2 })
    .borderRadius(Radius.lg)
    .backgroundColor(this.isCut ? this.appState.surfaceSubtle() : this.appState.card())
    .border({
      width: 1,
      color: this.isCut ? this.appState.border() : this.appState.border()
    })
    .opacity(this.isCut ? 0.78 : 1.0)
    .animation({ duration: MotionTokens.fast, curve: Curve.EaseOut })
  }
}
