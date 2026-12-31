import { AppState, Radius, Spacing } from '../theme/GunplaTheme';

@ComponentV2
export struct KitCardSkeleton {
  @Local pulseOpacity: number = 0.55;
  private appState: AppState = AppState.instance;
  private timerId: number = -1;

  aboutToAppear(): void {
    this.timerId = setInterval(() => {
      this.pulseOpacity = this.pulseOpacity > 0.7 ? 0.45 : 0.9;
    }, 680);
  }

  aboutToDisappear(): void {
    if (this.timerId !== -1) {
      clearInterval(this.timerId);
      this.timerId = -1;
    }
  }

  build() {
    Column() {
      Column()
        .width('100%')
        .aspectRatio(1.0)
        .borderRadius({ topLeft: Radius.lg, topRight: Radius.lg })
        .backgroundColor(this.appState.skeleton())

      Column({ space: Spacing.sm }) {
        Row()
          .width('36%')
          .height(14)
          .borderRadius(Radius.sm)
          .backgroundColor(this.appState.skeleton())

        Row()
          .width('90%')
          .height(16)
          .borderRadius(Radius.sm)
          .backgroundColor(this.appState.skeleton())

        Row()
          .width('56%')
          .height(12)
          .borderRadius(Radius.sm)
          .backgroundColor(this.appState.skeleton())
      }
      .alignItems(HorizontalAlign.Start)
      .padding(Spacing.md)
      .width('100%')
    }
    .width('100%')
    .borderRadius(Radius.lg)
    .backgroundColor(this.appState.card())
    .border({ width: 1, color: this.appState.border() })
    .opacity(this.pulseOpacity)
    .animation({ duration: 600, curve: Curve.EaseInOut })
  }
}

@ComponentV2
export struct PartCardSkeleton {
  private appState: AppState = AppState.instance;

  build() {
    Row({ space: Spacing.md }) {
      Column()
        .width(64)
        .height(64)
        .borderRadius(Radius.md)
        .backgroundColor(this.appState.skeleton())

      Column({ space: Spacing.sm }) {
        Row()
          .width('42%')
          .height(16)
          .borderRadius(Radius.sm)
          .backgroundColor(this.appState.skeleton())
        Row()
          .width('68%')
          .height(12)
          .borderRadius(Radius.sm)
          .backgroundColor(this.appState.skeleton())
      }
      .alignItems(HorizontalAlign.Start)
      .layoutWeight(1)

      Row()
        .width(44)
        .height(44)
        .borderRadius(Radius.pill)
        .backgroundColor(this.appState.skeleton())
    }
    .width('100%')
    .padding(Spacing.md)
    .borderRadius(Radius.lg)
    .backgroundColor(this.appState.card())
    .border({ width: 1, color: this.appState.border() })
    .opacity(0.75)
  }
}

@ComponentV2
export struct WorkbenchSkeleton {
  private appState: AppState = AppState.instance;

  build() {
    Column({ space: Spacing.md }) {
      Column()
        .width('100%')
        .height('42%')
        .borderRadius(Radius.lg)
        .backgroundColor(this.appState.skeleton())

      Row({ space: Spacing.sm }) {
        Row()
          .width(84)
          .height(34)
          .borderRadius(Radius.pill)
          .backgroundColor(this.appState.skeleton())
        Row()
          .width(76)
          .height(34)
          .borderRadius(Radius.pill)
          .backgroundColor(this.appState.skeleton())
        Row()
          .width(76)
          .height(34)
          .borderRadius(Radius.pill)
          .backgroundColor(this.appState.skeleton())
      }
      .width('100%')

      PartCardSkeleton()
      PartCardSkeleton()
      PartCardSkeleton()
    }
    .width('100%')
    .height('100%')
    .padding({ left: Spacing.lg, right: Spacing.lg, top: Spacing.sm })
  }
}
