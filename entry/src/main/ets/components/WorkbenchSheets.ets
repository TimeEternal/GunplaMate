import { AppState, Radius, Spacing, TypeScale } from '../theme/GunplaTheme';
import { HapticHelper } from '../services/harmony/HapticsAndWindow';
import { KitManualPage, KitManualStep, ManualStepRegion } from '../model/VedaModels';
import { ZoomableManualView } from './ZoomableManualView';

@ComponentV2
export struct ManualPageSheet {
  @Param title: string = '说明书原页';
  @Param imageUrl: string = '';
  @Param highlightRegion: ManualStepRegion | null = null;
  @Event onClose: () => void = () => {};

  private appState: AppState = AppState.instance;

  build() {
    Column() {
      Row({ space: Spacing.sm }) {
        Text(this.title)
          .fontSize(TypeScale.section)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.appState.textPrimary())
          .layoutWeight(1)
        Button({ type: ButtonType.Circle }) {
          Image($r('app.media.ic_close'))
            .width(18)
            .height(18)
            .fillColor(this.appState.textPrimary())
        }
        .width(Spacing.touchMin)
        .height(Spacing.touchMin)
        .backgroundColor(this.appState.surfaceSubtle())
        .accessibilityText('关闭原页预览')
        .onClick(() => {
          this.onClose();
        })
      }
      .width('100%')
      .padding({ left: Spacing.lg, right: Spacing.lg, top: Spacing.sm, bottom: Spacing.sm })

      Column() {
        ZoomableManualView({
          imageUrl: this.imageUrl,
          highlightRegion: this.highlightRegion,
          hintText: '红框处为当前步骤位置 · 双指缩放',
          showHint: true
        })
      }
      .layoutWeight(1)
      .width('100%')
      .padding({ bottom: this.appState.safeBottomVp })
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.appState.card())
  }
}

@ComponentV2
export struct StepPickerSheet {
  @Param isStepMode: boolean = true;
  @Param steps: KitManualStep[] = [];
  @Param pages: KitManualPage[] = [];
  @Param currentStepIndex: number = 0;
  @Param currentPageIndex: number = 0;
  @Event onSelectStep: (idx: number) => void = (_idx: number) => {};
  @Event onSelectPage: (idx: number) => void = (_idx: number) => {};
  @Event onClose: () => void = () => {};

  private appState: AppState = AppState.instance;

  build() {
    Column() {
      Row({ space: Spacing.sm }) {
        Text(this.isStepMode
          ? `快速跳转步骤（共 ${this.steps.length} 步）`
          : `选择说明书页码（共 ${this.pages.length} 页）`)
          .fontSize(TypeScale.section)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.appState.textPrimary())
          .fontFeature("'tnum' 1")
          .layoutWeight(1)

        Button({ type: ButtonType.Circle }) {
          Image($r('app.media.ic_close'))
            .width(18)
            .height(18)
            .fillColor(this.appState.textPrimary())
        }
        .width(Spacing.touchMin)
        .height(Spacing.touchMin)
        .backgroundColor(this.appState.surfaceSubtle())
        .accessibilityText('关闭跳转弹窗')
        .onClick(() => {
          this.onClose();
        })
      }
      .width('100%')
      .padding({ left: Spacing.lg, right: Spacing.lg, top: Spacing.sm, bottom: Spacing.md })

      Scroll() {
        if (this.isStepMode) {
          Grid() {
            ForEach(this.steps, (st: KitManualStep, idx: number) => {
              GridItem() {
                Button({ type: ButtonType.Normal }) {
                  Column({ space: 2 }) {
                    Text(`${st.step_number !== null ? st.step_number : idx + 1}`)
                      .fontSize(TypeScale.body)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(this.currentStepIndex === idx ? '#FFFFFF' : this.appState.textPrimary())
                      .fontFeature("'tnum' 1")
                    Text(st.manual_parts && st.manual_parts.length > 0 ? `${st.manual_parts.length}件` : '组装')
                      .fontSize(10)
                      .fontColor(this.currentStepIndex === idx ? '#FFFFFF' : this.appState.textSecondary())
                  }
                }
                .width('100%')
                .height(52)
                .borderRadius(Radius.md)
                .backgroundColor(this.currentStepIndex === idx ? this.appState.accent() : this.appState.surfaceSubtle())
                .border({
                  width: 1,
                  color: this.currentStepIndex === idx ? this.appState.accent() : this.appState.border()
                })
                .onClick(() => {
                  HapticHelper.lightTap();
                  this.onSelectStep(idx);
                })
              }
            }, (st: KitManualStep, idx: number) => `${st.id}_${idx}`)
          }
          .columnsTemplate('1fr 1fr 1fr 1fr 1fr')
          .columnsGap(Spacing.sm)
          .rowsGap(Spacing.sm)
          .padding({ left: Spacing.lg, right: Spacing.lg, bottom: Spacing.xxl })
        } else {
          Grid() {
            ForEach(this.pages, (pg: KitManualPage, idx: number) => {
              GridItem() {
                Column({ space: 4 }) {
                  Image(pg.thumbnailUrl)
                    .width('100%')
                    .aspectRatio(0.72)
                    .objectFit(ImageFit.Cover)
                    .borderRadius(Radius.sm)
                    .border({
                      width: this.currentPageIndex === idx ? 2.5 : 1,
                      color: this.currentPageIndex === idx ? this.appState.accentHighlight() : this.appState.border()
                    })
                  Text(`第 ${pg.page_number !== null ? pg.page_number : idx + 1} 页`)
                    .fontSize(TypeScale.caption)
                    .fontWeight(this.currentPageIndex === idx ? FontWeight.Bold : FontWeight.Medium)
                    .fontColor(this.currentPageIndex === idx ? this.appState.accentHighlight() : this.appState.textSecondary())
                    .fontFeature("'tnum' 1")
                }
                .onClick(() => {
                  HapticHelper.lightTap();
                  this.onSelectPage(idx);
                })
              }
            }, (pg: KitManualPage, idx: number) => `${pg.id}_${idx}`)
          }
          .columnsTemplate('1fr 1fr 1fr')
          .columnsGap(Spacing.md)
          .rowsGap(Spacing.md)
          .padding({ left: Spacing.lg, right: Spacing.lg, bottom: Spacing.xxl })
        }
      }
      .layoutWeight(1)
      .scrollBar(BarState.Off)
      .width('100%')
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.appState.card())
  }
}
