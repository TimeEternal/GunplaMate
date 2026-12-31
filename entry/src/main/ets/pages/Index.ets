import { common } from '@kit.AbilityKit';
import { AppState, MotionTokens, Radius, Spacing, TypeScale } from '../theme/GunplaTheme';
import { HapticHelper, WindowHelper } from '../services/harmony/HapticsAndWindow';
import { formatCutProgressText } from '../utils/Formatters';
import {
  DiscoverKitSummary,
  DiscoverKitsQuery,
  DiscoverKitsResponse,
  NavKitParam,
  WorkbenchRouteParam
} from '../model/VedaModels';
import { VedaApiService } from '../services/network/VedaApiService';
import { BuildProgressStore, KitBuildRecord } from '../services/storage/BuildProgressStore';
import { KitCardSkeleton } from '../components/SkeletonBlocks';

interface FilterChipItem {
  id: string;
  label: string;
  sort: string;
  line: string;
}

interface QuickDemoKit {
  kitId: string;
  shortName: string;
  line: string;
  modeTag: string;
}

const FILTER_CHIPS: FilterChipItem[] = [
  { id: 'trending', label: '热门精选', sort: 'likes-desc', line: '' },
  { id: 'hg', label: 'HG', sort: 'likes-desc', line: 'High Grade' },
  { id: 'rg', label: 'RG', sort: 'likes-desc', line: 'Real Grade' },
  { id: 'mg', label: 'MG', sort: 'likes-desc', line: 'Master Grade' },
  { id: 'pg', label: 'PG', sort: 'likes-desc', line: 'Perfect Grade' },
  { id: 'parts', label: '零件最多', sort: 'parts-most', line: '' },
  { id: 'newest', label: '最新发售', sort: 'date-newest', line: '' }
];

const QUICK_DEMO_KITS: QuickDemoKit[] = [
  { kitId: 'adf8d706-6c65-4cf1-8790-44d1279eade2', shortName: '异灵高达', line: 'HG', modeTag: '单步精拼 · 90步' },
  { kitId: 'bfc5977c-1632-4626-a5b0-036b6113221a', shortName: '风灵高达', line: 'HG', modeTag: '单步精拼 · 74步' },
  { kitId: 'd5fec08e-7c2d-475e-99cf-cabcafb05752', shortName: '海牛高达', line: 'RG', modeTag: '说明书 + 部位' },
  { kitId: '07f9b098-fb6d-4985-ab92-62d49cbbbe72', shortName: '元祖 2.0', line: 'RG', modeTag: '说明书 + 部位' }
];

const SKELETON_INDICES: number[] = [0, 1, 2, 3, 4, 5];
const PAGE_SIZE: number = 16;

@Entry
@ComponentV2
struct Index {
  @Provider('pageStack') pageStack: NavPathStack = new NavPathStack();

  @Local kits: DiscoverKitSummary[] = [];
  @Local totalCount: number = 0;
  @Local activeChipId: string = 'trending';
  @Local searchText: string = '';
  @Local isLoading: boolean = true;
  @Local isLoadingMore: boolean = false;
  @Local errorMessage: string = '';

  private appState: AppState = AppState.instance;
  private store: BuildProgressStore = BuildProgressStore.instance;

  aboutToAppear(): void {
    this.loadKits(true);
  }

  private getActiveChip(): FilterChipItem {
    for (let i: number = 0; i < FILTER_CHIPS.length; i++) {
      if (FILTER_CHIPS[i].id === this.activeChipId) {
        return FILTER_CHIPS[i];
      }
    }
    return FILTER_CHIPS[0];
  }

  private async loadKits(reset: boolean): Promise<void> {
    if (reset) {
      this.isLoading = true;
      this.errorMessage = '';
    } else {
      if (this.isLoadingMore || this.kits.length >= this.totalCount) {
        return;
      }
      this.isLoadingMore = true;
    }

    const chip: FilterChipItem = this.getActiveChip();
    const query: DiscoverKitsQuery = {
      search: this.searchText.trim(),
      lines: chip.line.length > 0 ? [chip.line] : null,
      sort: chip.sort,
      limit: PAGE_SIZE,
      offset: reset ? 0 : this.kits.length
    };

    try {
      const res: DiscoverKitsResponse = await VedaApiService.instance.listKits(query);
      this.totalCount = res.total_count;
      if (reset) {
        this.kits = res.items;
      } else {
        const merged: DiscoverKitSummary[] = [];
        for (let i: number = 0; i < this.kits.length; i++) {
          merged.push(this.kits[i]);
        }
        for (let j: number = 0; j < res.items.length; j++) {
          merged.push(res.items[j]);
        }
        this.kits = merged;
      }
    } catch (err) {
      const e: Error = err as Error;
      this.errorMessage = e.message && e.message.length > 0 ? e.message : '加载模型目录失败，请检查网络连接';
    } finally {
      this.isLoading = false;
      this.isLoadingMore = false;
    }
  }

  private toggleTheme(): void {
    HapticHelper.lightTap();
    this.appState.isDarkMode = !this.appState.isDarkMode;
    this.store.saveSettings();
    const ctx: common.UIAbilityContext | undefined = this.getUIContext().getHostContext() as common.UIAbilityContext;
    WindowHelper.setStatusBarContentColor(ctx, this.appState.isDarkMode);
  }

  private openKitDetail(kitId: string, name: string, lineShort: string, coverUrl: string): void {
    HapticHelper.lightTap();
    const param: NavKitParam = {
      kitId: kitId,
      kitName: name,
      lineShortName: lineShort,
      coverUrl: coverUrl
    };
    this.pageStack.pushPathByName('KitDetailPage', param);
  }

  private resumeRecord(rec: KitBuildRecord): void {
    HapticHelper.lightTap();
    const param: WorkbenchRouteParam = {
      kitId: rec.kitId,
      kitName: rec.kitName,
      lineShortName: rec.lineShortName,
      coverUrl: rec.coverUrl
    };
    this.pageStack.pushPathByName('BuildWorkbenchPage', param);
  }

  private getKitCoverUrl(kit: DiscoverKitSummary): string {
    const raw: string | null = kit.cover_image_url ? kit.cover_image_url : kit.box_art_url;
    return VedaApiService.instance.getMediaUrl(raw, 'kit-images', 600);
  }

  private getKitLineLabel(kit: DiscoverKitSummary): string {
    if (!kit.product_line) {
      return 'KIT';
    }
    return kit.product_line.short_name ? kit.product_line.short_name : kit.product_line.name;
  }

  private getKitSavedCutCount(kitId: string): number {
    const _v: number = this.store.version;
    if (_v < 0) {
      return 0;
    }
    return this.store.getCutCount(kitId);
  }

  private getRecentBuild(): KitBuildRecord | null {
    const _v: number = this.store.version;
    if (_v < 0) {
      return null;
    }
    const list: KitBuildRecord[] = this.store.getRecentRecords();
    return list.length > 0 ? list[0] : null;
  }

  @Builder
  private buildResumeHeroCard(rec: KitBuildRecord) {
    Column({ space: Spacing.md }) {
      Row({ space: Spacing.md }) {
        Stack({ alignContent: Alignment.Center }) {
          if (rec.coverUrl.length > 0) {
            Image(rec.coverUrl)
              .width(68)
              .height(68)
              .objectFit(ImageFit.Cover)
              .borderRadius(Radius.md)
          } else {
            Image($r('app.media.ic_layers'))
              .width(24)
              .height(24)
              .fillColor('#93C5FD')
          }
        }
        .width(68)
        .height(68)
        .borderRadius(Radius.md)
        .backgroundColor('rgba(255, 255, 255, 0.12)')

        Column({ space: 4 }) {
          Row({ space: 6 }) {
            Text('继续拼装')
              .fontSize(TypeScale.caption)
              .fontWeight(FontWeight.Bold)
              .fontColor('#FFFFFF')
              .padding({ left: 8, right: 8, top: 2, bottom: 2 })
              .borderRadius(Radius.pill)
              .backgroundColor('rgba(255, 255, 255, 0.18)')

            if (rec.lineShortName.length > 0) {
              Text(rec.lineShortName)
                .fontSize(TypeScale.caption)
                .fontWeight(FontWeight.Medium)
                .fontColor('#CBD5E1')
            }
          }

          Text(rec.kitName)
            .fontSize(TypeScale.section)
            .fontWeight(FontWeight.Bold)
            .fontColor('#FFFFFF')
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })

          Text(formatCutProgressText(
            rec.cutPartIds.length,
            rec.totalParts,
            rec.currentStepIndex,
            rec.totalSteps,
            rec.currentPageIndex,
            rec.totalPages
          ))
            .fontSize(TypeScale.caption)
            .fontColor('#CBD5E1')
            .fontFeature("'tnum' 1")
        }
        .alignItems(HorizontalAlign.Start)
        .layoutWeight(1)
      }
      .width('100%')

      // Progress bar inside navy card
      Row({ space: Spacing.md }) {
        Column() {
          Progress({
            value: rec.cutPartIds.length,
            total: Math.max(1, rec.totalParts),
            type: ProgressType.Linear
          })
            .width('100%')
            .height(6)
            .color('#34D399')
            .backgroundColor('rgba(255, 255, 255, 0.2)')
        }
        .layoutWeight(1)

        Button({ type: ButtonType.Capsule }) {
          Row({ space: 6 }) {
            Text('继续')
              .fontSize(TypeScale.label)
              .fontWeight(FontWeight.Bold)
              .fontColor('#FFFFFF')
            Image($r('app.media.ic_arrow_right'))
              .width(14)
              .height(14)
              .fillColor('#FFFFFF')
          }
          .padding({ left: 14, right: 12 })
        }
        .height(40)
        .backgroundColor(this.appState.accent())
        .onClick(() => {
          this.resumeRecord(rec);
        })
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)
    }
    .width('100%')
    .padding(Spacing.lg)
    .borderRadius(Radius.xl)
    .backgroundColor(this.appState.navy())
    .shadow(this.appState.cardShadow())
    .onClick(() => {
      this.resumeRecord(rec);
    })
  }

  @Builder
  private buildKitCard(kit: DiscoverKitSummary) {
    Column() {
      // Aspect-ratio locked cover (zero CLS)
      Stack({ alignContent: Alignment.TopStart }) {
        Image(this.getKitCoverUrl(kit))
          .width('100%')
          .aspectRatio(1.0)
          .objectFit(ImageFit.Cover)
          .borderRadius({ topLeft: Radius.lg, topRight: Radius.lg })
          .backgroundColor(this.appState.surfaceSubtle())

        Row({ space: 4 }) {
          Text(this.getKitLineLabel(kit))
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor('#FFFFFF')
            .padding({ left: 7, right: 7, top: 3, bottom: 3 })
            .borderRadius(Radius.sm)
            .backgroundColor('rgba(15, 23, 42, 0.78)')

          if (this.getKitSavedCutCount(kit.id) > 0) {
            Row({ space: 2 }) {
              Image($r('app.media.ic_check'))
                .width(10)
                .height(10)
                .fillColor('#FFFFFF')
              Text(`${this.getKitSavedCutCount(kit.id)}`)
                .fontSize(11)
                .fontWeight(FontWeight.Bold)
                .fontColor('#FFFFFF')
                .fontFeature("'tnum' 1")
            }
            .padding({ left: 6, right: 6, top: 3, bottom: 3 })
            .borderRadius(Radius.sm)
            .backgroundColor(this.appState.emerald())
          }
        }
        .padding(Spacing.sm)
      }
      .width('100%')

      Column({ space: 4 }) {
        Text(kit.name)
          .fontSize(TypeScale.label + 1)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.appState.textPrimary())
          .maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .lineHeight(19)
          .height(38)

        Row({ space: Spacing.sm }) {
          Text(kit.total_parts_count > 0 ? `${kit.total_parts_count} 零件` : '仅说明书')
            .fontSize(TypeScale.caption)
            .fontColor(this.appState.textSecondary())
            .fontFeature("'tnum' 1")
          Blank()
          Image($r('app.media.ic_chevron_right'))
            .width(14)
            .height(14)
            .fillColor(this.appState.textMuted())
        }
        .width('100%')
      }
      .alignItems(HorizontalAlign.Start)
      .padding({ left: Spacing.md, right: Spacing.md, top: Spacing.sm + 2, bottom: Spacing.md })
      .width('100%')
    }
    .width('100%')
    .borderRadius(Radius.lg)
    .backgroundColor(this.appState.card())
    .border({ width: 1, color: this.appState.border() })
    .shadow(this.appState.cardShadow())
    .stateStyles({
      normal: {
        .scale({ x: 1, y: 1 })
        .opacity(1)
      },
      pressed: {
        .scale({ x: 0.97, y: 0.97 })
        .opacity(0.92)
      }
    })
    .animation({ duration: MotionTokens.fast, curve: Curve.EaseOut })
    .onClick(() => {
      this.openKitDetail(kit.id, kit.name, this.getKitLineLabel(kit), this.getKitCoverUrl(kit));
    })
  }

  build() {
    Navigation(this.pageStack) {
      Column() {
        // Safe-area Top Brand Bar
        Row({ space: Spacing.md }) {
          Column({ space: 2 }) {
            Text('胶匠')
              .fontSize(TypeScale.hero)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.appState.textPrimary())
            Text('GUNPLA WORKBENCH')
              .fontSize(10)
              .fontWeight(FontWeight.Medium)
              .letterSpacing(1.6)
              .fontColor(this.appState.textSecondary())
          }
          .alignItems(HorizontalAlign.Start)

          Blank()

          // Dark Cutting Mat Toggle (44x44)
          Button({ type: ButtonType.Circle }) {
            Image(this.appState.isDarkMode ? $r('app.media.ic_sun') : $r('app.media.ic_moon'))
              .width(20)
              .height(20)
              .fillColor(this.appState.textPrimary())
          }
          .width(Spacing.touchMin)
          .height(Spacing.touchMin)
          .backgroundColor(this.appState.card())
          .border({ width: 1, color: this.appState.border() })
          .accessibilityText(this.appState.isDarkMode ? '切换亮色工作台主题' : '切换暗光切割垫主题')
          .onClick(() => {
            this.toggleTheme();
          })
        }
        .width('100%')
        .padding({
          left: Spacing.lg,
          right: Spacing.lg,
          top: this.appState.safeTopVp + Spacing.sm,
          bottom: Spacing.sm
        })

        // Scrollable Catalog Body
        Scroll() {
          Column({ space: Spacing.lg }) {
            // Resume Hero Card (shown when user has started a kit)
            if (this.getRecentBuild()) {
              this.buildResumeHeroCard(this.getRecentBuild()!)
            }

            // Search Bar (46vp tall)
            Search({ value: this.searchText, placeholder: '搜索高达型号、HG/RG/MG、货号...' })
              .height(46)
              .backgroundColor(this.appState.card())
              .border({ width: 1, color: this.appState.border(), radius: Radius.lg })
              .placeholderColor(this.appState.textMuted())
              .fontColor(this.appState.textPrimary())
              .searchIcon({ color: this.appState.textMuted() })
              .onChange((val: string) => {
                this.searchText = val;
              })
              .onSubmit((val: string) => {
                this.searchText = val;
                this.loadKits(true);
              })

            // Quick-Test Featured Mode Strip
            Column({ space: Spacing.sm }) {
              Row({ space: 6 }) {
                Image($r('app.media.ic_steps'))
                  .width(15)
                  .height(15)
                  .fillColor(this.appState.accentHighlight())
                Text('快速体验两种拼装模式')
                  .fontSize(TypeScale.label)
                  .fontWeight(FontWeight.Medium)
                  .fontColor(this.appState.textPrimary())
              }
              .width('100%')

              Scroll() {
                Row({ space: Spacing.sm }) {
                  ForEach(QUICK_DEMO_KITS, (demo: QuickDemoKit) => {
                    Column({ space: 3 }) {
                      Row({ space: 6 }) {
                        Text(demo.line)
                          .fontSize(11)
                          .fontWeight(FontWeight.Bold)
                          .fontColor(this.appState.steel())
                          .padding({ left: 6, right: 6, top: 2, bottom: 2 })
                          .borderRadius(Radius.sm)
                          .backgroundColor(this.appState.steelSoft())
                        Text(demo.shortName)
                          .fontSize(TypeScale.label + 1)
                          .fontWeight(FontWeight.Bold)
                          .fontColor(this.appState.textPrimary())
                      }
                      Text(demo.modeTag)
                        .fontSize(11)
                        .fontColor(this.appState.textSecondary())
                        .fontFeature("'tnum' 1")
                    }
                    .alignItems(HorizontalAlign.Start)
                    .padding({ left: 12, right: 14, top: 10, bottom: 10 })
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
                      this.openKitDetail(demo.kitId, `${demo.line} ${demo.shortName}`, demo.line, '');
                    })
                  }, (demo: QuickDemoKit) => demo.kitId)
                }
              }
              .scrollable(ScrollDirection.Horizontal)
              .scrollBar(BarState.Off)
              .width('100%')
            }
            .width('100%')

            // Horizontal Filter Chips
            Scroll() {
              Row({ space: Spacing.sm }) {
                ForEach(FILTER_CHIPS, (chip: FilterChipItem) => {
                  Button({ type: ButtonType.Capsule }) {
                    Text(chip.label)
                      .fontSize(TypeScale.label)
                      .fontWeight(this.activeChipId === chip.id ? FontWeight.Bold : FontWeight.Medium)
                      .fontColor(this.activeChipId === chip.id ? '#FFFFFF' : this.appState.textSecondary())
                      .padding({ left: 12, right: 12 })
                  }
                  .height(38)
                  .backgroundColor(this.activeChipId === chip.id ? this.appState.navy() : this.appState.card())
                  .border({
                    width: 1,
                    color: this.activeChipId === chip.id ? this.appState.navy() : this.appState.border()
                  })
                  .onClick(() => {
                    HapticHelper.lightTap();
                    this.activeChipId = chip.id;
                    this.loadKits(true);
                  })
                }, (chip: FilterChipItem) => chip.id)
              }
            }
            .scrollable(ScrollDirection.Horizontal)
            .scrollBar(BarState.Off)
            .width('100%')

            // Section Heading
            Row() {
              Text(this.searchText.trim().length > 0 ? `搜索结果` : '模型目录')
                .fontSize(TypeScale.section)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.appState.textPrimary())
              Blank()
              if (this.totalCount > 0 && !this.isLoading) {
                Text(`共 ${this.totalCount} 款`)
                  .fontSize(TypeScale.caption)
                  .fontColor(this.appState.textSecondary())
                  .fontFeature("'tnum' 1")
              }
            }
            .width('100%')

            // Error Recovery Card
            if (this.errorMessage.length > 0 && !this.isLoading) {
              Column({ space: Spacing.md }) {
                Image($r('app.media.ic_alert'))
                  .width(32)
                  .height(32)
                  .fillColor(this.appState.accentHighlight())
                Text(this.errorMessage)
                  .fontSize(TypeScale.body)
                  .fontColor(this.appState.textSecondary())
                  .textAlign(TextAlign.Center)
                Button({ type: ButtonType.Capsule }) {
                  Row({ space: 6 }) {
                    Image($r('app.media.ic_refresh'))
                      .width(16)
                      .height(16)
                      .fillColor('#FFFFFF')
                    Text('重新加载')
                      .fontSize(TypeScale.label)
                      .fontWeight(FontWeight.Bold)
                      .fontColor('#FFFFFF')
                  }
                  .padding({ left: 18, right: 20 })
                }
                .height(Spacing.touchMin)
                .backgroundColor(this.appState.accent())
                .onClick(() => {
                  this.loadKits(true);
                })
              }
              .width('100%')
              .padding(Spacing.xxl)
              .borderRadius(Radius.lg)
              .backgroundColor(this.appState.card())
              .border({ width: 1, color: this.appState.border() })
            }

            // Skeleton Grid while loading
            if (this.isLoading) {
              Grid() {
                ForEach(SKELETON_INDICES, (_idx: number) => {
                  GridItem() {
                    KitCardSkeleton()
                  }
                }, (idx: number) => `skel_${idx}`)
              }
              .columnsTemplate('1fr 1fr')
              .columnsGap(Spacing.md)
              .rowsGap(Spacing.md)
              .width('100%')
            } else if (this.kits.length === 0 && this.errorMessage.length === 0) {
              Column({ space: Spacing.sm }) {
                Image($r('app.media.ic_search'))
                  .width(32)
                  .height(32)
                  .fillColor(this.appState.textMuted())
                Text('未找到匹配的模型套件')
                  .fontSize(TypeScale.body)
                  .fontColor(this.appState.textSecondary())
              }
              .width('100%')
              .padding(Spacing.xxl)
            } else if (this.kits.length > 0) {
              Grid() {
                ForEach(this.kits, (kit: DiscoverKitSummary) => {
                  GridItem() {
                    this.buildKitCard(kit)
                  }
                }, (kit: DiscoverKitSummary) => kit.id)
              }
              .columnsTemplate('1fr 1fr')
              .columnsGap(Spacing.md)
              .rowsGap(Spacing.md)
              .width('100%')

              // Load More Footer
              if (this.kits.length < this.totalCount) {
                Button({ type: ButtonType.Capsule }) {
                  Row({ space: Spacing.sm }) {
                    if (this.isLoadingMore) {
                      LoadingProgress()
                        .width(16)
                        .height(16)
                        .color(this.appState.textPrimary())
                    }
                    Text(this.isLoadingMore ? '正在加载更多...' : `加载更多 (${this.kits.length}/${this.totalCount})`)
                      .fontSize(TypeScale.label)
                      .fontWeight(FontWeight.Medium)
                      .fontColor(this.appState.textPrimary())
                      .fontFeature("'tnum' 1")
                  }
                  .padding({ left: 20, right: 20 })
                }
                .height(Spacing.touchMin)
                .backgroundColor(this.appState.card())
                .border({ width: 1, color: this.appState.border() })
                .margin({ top: Spacing.xs })
                .onClick(() => {
                  this.loadKits(false);
                })
              }
            }
          }
          .padding({
            left: Spacing.lg,
            right: Spacing.lg,
            top: Spacing.sm,
            bottom: Math.max(Spacing.xxl, this.appState.safeBottomVp + Spacing.xl)
          })
          .width('100%')
        }
        .layoutWeight(1)
        .scrollBar(BarState.Off)
        .width('100%')
      }
      .width('100%')
      .height('100%')
      .backgroundColor(this.appState.bg())
    }
    .hideTitleBar(true)
    .mode(NavigationMode.Stack)
    .width('100%')
    .height('100%')
  }
}
