<p align="center">
  <img src="./entry/src/main/resources/base/media/startIcon.png" width="112" height="112" alt="胶匠 GunplaMate 应用图标" />
</p>

# 胶匠 GunplaMate（鸿蒙 + Android 双端高达拼装助手）

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](./LICENSE)
[![Build & Release GunplaMate (HarmonyOS + Android)](https://github.com/TimeEternal/GunplaMate/actions/workflows/build.yml/badge.svg)](https://github.com/TimeEternal/GunplaMate/actions/workflows/build.yml)
[![HarmonyOS 7.0+](https://img.shields.io/badge/HarmonyOS%207.0%2B-API%2026%20%7C%20ArkTS-DC2626?logo=harmonyos&logoColor=white)](https://developer.huawei.com/consumer/cn/harmonyos/)
[![Android 8.0+](https://img.shields.io/badge/Android%208.0%2B-API%2026%2B%20%7C%20Compose-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)

**一步找件，红框定位，单手畅拼。**  
胶匠（GunplaMate）是一款同时支持 **HarmonyOS 7.0+（原生 ArkTS / `@ComponentV2`）** 与 **Android 8.0+（原生 Kotlin / Jetpack Compose）** 的高达模型拼装助手，专为手机桌面支架竖屏拼装与单手拇指操作打磨，**无需代理直连加载**模型目录、高清板件实拍图、零件特写与说明书扫描页。

> **系统要求**：鸿蒙端最低兼容 **`HarmonyOS 7.0（API 26）`**；Android 端最低兼容 **`Android 8.0（API 26）`**。

---

## 真机界面预览

<p align="center">
  <img src="./docs/screenshots/home.jpg" width="175" alt="首页 · 模型目录与快速体验" />
  &nbsp;&nbsp;
  <img src="./docs/screenshots/detail.jpg" width="175" alt="详情 · 板件速览与部位进度" />
  &nbsp;&nbsp;
  <img src="./docs/screenshots/workbench.jpg" width="175" alt="工作台 · 单步精拼" />
  &nbsp;&nbsp;
  <img src="./docs/screenshots/locator.jpg" width="175" alt="板件红框 · 自动缩放定位" />
  &nbsp;&nbsp;
  <img src="./docs/screenshots/manual-page.jpg" width="175" alt="原页溯源 · 步骤位置高亮" />
</p>

---

## 为什么做「胶匠」？

拼装 HG / RG / MG 时，真正耗费精力的往往不是剪水口，而是反复低头找零件：

- 翻十几片板件半天找不到 `A-17` 在哪一角；
- 看到说明书一个细小图形，不确定是不是自己手里剪下来的那个零件；
- 同一步骤里多个零件落在同一片板件上，来回拿放浪费时间；
- 手机放在桌面支架上拼一半自动息屏，打勾按钮还总挡手。

| 传统纸质/PDF 说明书 | 胶匠 GunplaMate |
| :--- | :--- |
| 整页黑白大图反复双指拖来拖去 | 热门套件拆解为 **单步精拼图**，一步一屏，也可一键红框溯源原页 |
| 靠眼睛在密密麻麻板件上找编号 | 点击 **「定位」** 自动 **2.25× 缩放聚焦准星红框**，虚线琥珀框标出同板件待剪件 |
| 拼完忘记哪些板件已经空了 | 实时统计每片板件剩余数，清空时提示 **可收走** |
| 息屏/误触/进度丢失 | 自动 **屏幕常亮**、**左手/右手镜像**、**计时与进度本地持久化** |

---

## 核心特性

### 1. 一步找件 + 板件红框自动聚焦（`RunnerLocatorSheet`）
- 每个零件同时展示 **高清特写实拍图** 与所属板件上的精确归一化框选坐标；
- 点击 **「定位」** 自动平滑放大（`2.25×`）并居中聚焦目标零件（高对比准星红框 + 准星图标单行角标）；
- 同一步骤 / 部位落在同一片板件上的其他待剪零件同步以 **虚线琥珀框** 高亮，已剪零件在全板件总览下自动绘制 **角标对勾**，点选框体即可通过逆变换命中直接切换聚焦；
- 点击 **「标记已剪」** 后自动跳转到下一个同板件待剪件，清空整片板件时触发完成提示与成功震动反馈。

### 2. 双模式自适应拼装工作台（`BuildWorkbenchPage` / `BuildWorkbenchScreen`）
- **单步精拼模式**（如 `HG 异灵高达` 90 步、`HG 风灵高达` 74 步）：上半区显示步骤裁切图（支持双击/双指缩放与「第 N 页 · 原页」红框溯源），下半区自动联动本步零件与板件快捷定位芯片；
- **说明书 + 部位找件模式**（如 `RG 海牛高达`、`RG 元祖 2.0`）：上半区高清翻阅整页说明书，下半区按中英对照部位（`头部 · Head`、`躯干 · Body` 等）筛件与定位；
- **仅说明书兜底模式**：未录入零件结构的套件自动进入整本说明书浏览，并在首页清晰标记 `仅说明书`。

### 3. 桌面支架与单手人体工学
- **左手 / 右手镜像**：一键翻转零件卡片打勾热区与底部翻页按钮顺序；
- **自动屏幕常亮**：进入工作台自动保持常亮（鸿蒙 `WindowHelper` / Android `FLAG_KEEP_SCREEN_ON`），退出自动释放；
- **实时计时与断点续拼**：进度与计时自动持久化至本地（鸿蒙 `@kit.ArkData` Preferences / Android `SharedPreferences` + `StateFlow<ProgressSnapshot>`），首页海军蓝「继续拼装」卡片一键直达上次位置；
- **触觉反馈**：鸿蒙端接入 `@kit.SensorServiceKit` 预设震动（无马达设备安全降级），Android 端接入 Compose `LocalHapticFeedback`。

### 4. `ui-ux-pro-max` 双主题与红绿色弱友好设计系统
- 亮色 **Swiss Precision Workbench**（`#F8FAFC` 画布 / `#1E3A5F` 海军蓝 / `#DC2626` 朱红 CTA）与暗色 **OLED Cutting Mat**（`#090D12` 低眩光切割垫底色），完整规范见 [`design-system/gunplamate/MASTER.md`](./design-system/gunplamate/MASTER.md)；
- **红绿色弱（Deuteranopia）双通道视觉编码**：板件定位与工作台芯片严禁仅靠颜色区分状态——聚焦件叠加高对比外发光光晕 + 四角 L 型准星括号 + 准星角标，同板件待剪件采用虚线描边，全板件总览已剪件绘制角标对勾，工作台/板件/部位胶囊同步配对对勾或准星图标与等宽计数（`'tnum'`）；
- 全应用零 Emoji 图标（鸿蒙 23 枚 24×24 Phosphor 风格 SVG 矢量图标 / Android Material Rounded 矢量图标），满足 WCAG ≥ 4.5:1 对比度、≥ `44vp`/`44dp` 触控热区、骨架屏与零 CLS 布局。

---

## 双端可扩展与高性能架构

双端共享一致的领域模型、检索索引、媒体路由与视口几何算法，在无代理直连、弱网翻页与高密度板件缩放场景下保持零卡顿与高可测性：

```mermaid
flowchart TD
    UI["双端 UI 层 (HarmonyOS ArkUI @ComponentV2 / Android Compose)"]
    Geom["ViewportGeometry (ZoomSpec + 逆变换命中 hitTestOverlay + 单层 Canvas / graphicsLayer)"]
    Catalog["GunplaCatalogRegistry + GunplaCatalogRepository (声明式分级别名提升 + 分页去重)"]
    Search["CatalogSearchEngine (零正则预归一化索引 + U+3000 全角空格/连字符折叠)"]
    Struct["KitStructureResolver + KitStructureIndex (O(1) 哈希索引 + 单遍 computeAllRunnerStats)"]
    Store["BuildProgressStore + ProgressSnapshot (预构建已剪 Set + 100 条上限持久化)"]
    Net["KitRemoteDataSource / VedaApiService + MediaUrlResolver (MediaMirrorRule CDN 重写 + BoundedLruCache)"]

    UI --> Geom
    UI --> Catalog
    UI --> Struct
    UI --> Store
    Catalog --> Search
    Catalog --> Net
    Struct --> Store
```

1. **声明式媒体路由与 CDN 镜像重写（`MediaUrlResolver` & `MediaMirrorRule`）**
   - 双端 `VedaApiService` 内置 `MediaUrlResolver`，通过声明式前缀规则 `MediaMirrorRule` 自动将受阻的旧域名（如 `veda-media.steepappowner.workers.dev`）无感重写为直连 Supabase 存储源，并支持 `withAdditionalMirrors(...)` 扩展自定义国内/私有 CDN 镜像链；
   - 提供 `resolveKitCoverUrl`、`resolveKitHeroUrl`（自动派生 `_w600/<file>.webp` 缩略图并在封面/封绘间兜底）、`resolveRunnerImageUrl` 与 `resolvePartPreviewUrl` 等语义化资源解析入口。
2. **声明式分级注册表与远程数据源解耦（`GunplaCatalogRegistry` & `KitRemoteDataSource`）**
   - `GunplaCatalogRegistry`（鸿蒙端 `GRADE_DESCRIPTORS` / `CATALOG_FILTER_CHIPS`）集中声明 `HG`、`RG`、`MG`、`PG`、`MGSD`、`FM`、`EG`、`SD` 等产品线、默认比例与常见别名（如 `hguc`、`hgce`、`hgtwfm`、`mgex`、`verka`、`pgu`、`re100`、`sdcs`、`bb战士`）；
   - `GunplaCatalogRepository` 支持**单词分级别名自动提升**（输入 `MGSD`、`HGUC` 等自动升级为精确 `product_line` 过滤，而 `hg 风灵` 或含全角空格的 `hg　风灵` 保持多词联合检索）、`mergePages` 跨页去重以及协程取消安全（`CancellationException` 透传与分页请求锁）；
   - Android 端通过 `KitRemoteDataSource` 接口将目录仓库与底层 HTTP 传输完全解耦，便于单元测试注入假数据源与后续后端迁移。
3. **零正则预归一化检索引擎（`CatalogSearchEngine`）**
   - 在目录分页入库时（`indexKit`）一次性预生成 `spacedSearchKey` 与 `compactSearchKey`（自动注入 `P-Bandai`/`网限`、`Gundam Base`/`高达基地`、`配件包` 等限定词标签）；
   - 每次按键过滤（`filterIndexedKits`）**零正则表达式、零逐项字符串分配**，原生支持全角 ASCII（`0xFF01..0xFF5E`）、CJK 全角空格 **`U+3000`** 与不换行空格 **`U+00A0`** 折叠及型号分隔符（`-`、`_`、`/`、`·`、括号）消解，输入 `rx782`、`ＲＸ－７８` 或 `ＨＧ　风灵　ＰＢ` 均可毫秒级命中 `RX-78-2` 与网限套件。
4. **`KitStructureIndex` O(1) 结构索引与预构建进度集合**
   - `KitStructureResolver` 为每个 `KitStructure` 构建不可变 `KitStructureIndex`（Kotlin 端 `WeakHashMap` 自动回收，ArkTS 端 `MAX_INDEXED_STRUCTURES = 8` 有界槽位缓存），将板件、部位、零件 ID 反查从嵌套线性扫描降至 `O(1)`，并通过 `computeAllRunnerStats` 单遍 `O(totalParts)` 计算全板件剩余数；
   - `ProgressSnapshot`（Android）与 `KitBuildRecord`（HarmonyOS）预维护 `Set<String>` 已剪集合（`getCutSet`），消除列表滚动与重组时的临时集合转换分配。
5. **有界 LRU 内存缓存与 Coil / OkHttp 磁盘缓存体系**
   - `BoundedLruCache` 严格限制长时拼装会话的内存占用：目录分页缓存上限 **`16` 页**（`MAX_CACHED_QUERY_PAGES`），套件详情/结构/步骤/说明书缓存上限 **`24` 套**（`MAX_CACHED_KITS`），本地拼装历史记录上限 **`100` 套**（`MAX_STORED_RECORDS`）；
   - Android 端在 `MainActivity.kt` 与 `VedaApiService.kt` 中配置 **`32 MiB`** OkHttp HTTP 磁盘缓存（`veda_http_cache`），并与 Coil 3 `SingletonImageLoader` 共享连接池，启用 **`20%` 可用堆内存图片缓存（限制在 `16 MiB–128 MiB`）** 与 **`128 MiB`** 图片磁盘缓存（`gunpla_image_cache`）。
6. **共享视口几何与单层 Canvas / GPU 渲染（`ViewportGeometry`）**
   - 双端共享 `ViewportGeometry`（`ZoomSpec.RUNNER` / `ZoomSpec.MANUAL`），统一处理等比留白投影（`computeFitRect`）、边缘回弹限位（`clampPan` / `clampPanOffset`）、目标聚焦矩阵（`computeFocusTransform`）与屏幕坐标逆变换命中检测（`hitTestOverlay`）；
   - Android 端通过单层 `Canvas` 绘制全部框线/准星/对勾角标，配合 `Modifier.graphicsLayer` 与 `derivedStateOf` 阈值订阅实现双指缩放/平移帧 **零重组**；鸿蒙端通过 `cachedOverlays` 记忆化与稳定 `ForEach` 键值避免手势过程中的节点重建。

---

## 代码架构（MVVM + 单一职责分层）

```text
GunplaMate/
├── AppScope/                          # 鸿蒙应用配置与 256×256 分层图标
├── design-system/gunplamate/MASTER.md # 双端设计系统、色弱双通道与视口几何规范
├── docs/screenshots/                  # 真机实测截图
├── scripts/ci_setup_ohos_signing.py   # CI 签名注入与 SDK 版本对齐脚本
├── cliff.toml                         # git-cliff 语义化更新日志配置
├── .github/workflows/build.yml        # GitHub Actions 校验、标签构建与 Release 发布
├── android/                           # 原生 Android（Kotlin + Jetpack Compose + Material 3）
│   └── app/src/
│       ├── main/java/com/gunpla/mate/
│       │   ├── MainActivity.kt            # Compose Navigation 入口与有界 Coil 3 / OkHttp 缓存初始化
│       │   ├── theme/GunplaTheme.kt       # 与鸿蒙 1:1 对齐的双主题 Token
│       │   ├── model/VedaModels.kt        # kotlinx.serialization 模型定义
│       │   ├── utils/
│       │   │   ├── Formatters.kt          # 计时与进度文案格式化
│       │   │   ├── SectionLabels.kt       # 部位中英对照映射
│       │   │   └── ViewportGeometry.kt    # ZoomSpec、等比投影、限位与逆变换命中检测
│       │   ├── services/
│       │   │   ├── build/KitStructureResolver.kt   # WeakHashMap O(1) KitStructureIndex 与单遍统计
│       │   │   ├── catalog/GunplaCatalog.kt        # GunplaCatalogRegistry / 零正则检索引擎 / 目录仓库
│       │   │   ├── network/VedaApiService.kt       # KitRemoteDataSource / MediaUrlResolver / BoundedLruCache
│       │   │   └── storage/BuildProgressStore.kt   # SharedPreferences 持久化与预索引 ProgressSnapshot
│       │   └── ui/
│       │       ├── components/            # PartCard / 单层 Canvas RunnerLocatorSheet / ZoomableManualView / Sheets
│       │       └── screens/               # HomeScreen / KitDetailScreen / BuildWorkbenchScreen
│       └── test/java/com/gunpla/mate/
│           └── GunplaMateCoreTest.kt      # JUnit 4 核心架构单元测试（8 组覆盖镜像重写/LRU/检索/几何/索引）
└── entry/src/main/ets/                # 原生 HarmonyOS 7.0+（ArkTS / @ComponentV2）
    ├── entryability/
    │   └── EntryAbility.ets           # 沉浸式安全区同步与进度仓库初始化
    ├── theme/
    │   └── GunplaTheme.ets            # 双主题 Token、Spacing / Radius / TypeScale / MotionTokens
    ├── model/
    │   └── VedaModels.ets             # 严格 ArkTS 1.1 接口模型定义
    ├── utils/
    │   ├── AppLogger.ets              # 统一 hilog 日志封装
    │   ├── Formatters.ets             # 计时与进度文案格式化
    │   ├── SectionLabels.ets          # 部位中英对照映射
    │   └── ViewportGeometry.ets       # RUNNER_ZOOM_SPEC / MANUAL_ZOOM_SPEC 与视口几何纯函数
    ├── services/
    │   ├── build/KitStructureResolver.ets # 有界槽位 O(1) KitStructureIndex 与单遍板件统计
    │   ├── catalog/GunplaCatalog.ets      # 声明式分级注册表、U+3000 零正则检索与目录分页仓库
    │   ├── harmony/HapticsAndWindow.ets   # 震动反馈、屏幕常亮与状态栏样式
    │   ├── network/VedaApiService.ets     # Supabase REST/RPC 客户端、MediaUrlResolver 与 BoundedLruCache
    │   └── storage/BuildProgressStore.ets # Preferences 持久化与预维护已剪 Set 的 @ObservedV2 仓库
    ├── components/
    │   ├── RunnerLocatorSheet.ets     # 板件准星红框/虚线待剪框/对勾角标自动缩放定位弹窗
    │   ├── WorkbenchSheets.ets        # 步骤/页码跳转弹窗与说明书原页高亮弹窗
    │   ├── PartCard.ets               # 零件卡片（支持左右手镜像与多件警告）
    │   ├── ZoomableManualView.ets     # 可缩放图纸查看器（含归一化红框叠加）
    │   └── SkeletonBlocks.ets         # 加载骨架屏占位组件
    └── pages/
        ├── Index.ets                  # 首页目录、继续拼装卡片与快速体验入口
        ├── KitDetailPage.ets          # 套件详情、板件速览与部位清单
        └── BuildWorkbenchPage.ets     # 双模式拼装工作台
```

---

## 本地开发与构建

> **环境要求**：DevEco Studio（HarmonyOS SDK **`26.0.0` / API 26** 及以上）、真机或模拟器运行 **HarmonyOS 7.0+**。

```bash
git clone https://github.com/TimeEternal/GunplaMate.git
cd GunplaMate
```

1. 使用 **DevEco Studio** 打开工程目录，等待依赖同步并配置签名（`.sign/` 已被 `.gitignore` 忽略，不会入库）。
2. 或通过命令行编译并安装到已连接真机：

```powershell
$env:DEVECO_SDK_HOME = "D:\tools\DevEco Studio\sdk"
& "D:\tools\DevEco Studio\tools\node\node.exe" "D:\tools\DevEco Studio\tools\hvigor\bin\hvigorw.js" `
  --mode module -p module=entry@default -p product=default -p requiredDeviceType=phone `
  assembleHap --analyze=normal --parallel --incremental --daemon
hdc install -r entry/build/default/outputs/default/entry-default-signed.hap
hdc shell aa start -a EntryAbility -b com.gunpla.mate
```

> **提示**：图片与目录均直连 `wiqnzhocfdprwppkbxws.supabase.co`（无需代理）。模拟器无实体马达，触觉反馈请在真机体验。

### Android 端单元测试与本地构建

> **环境要求**：JDK 17+（如 `D:\tools\jdk-17` 或 `D:\tools\jdk-21`）、Android SDK（`compileSdk 35` / `minSdk 26`）。

仅运行 JUnit 4 核心架构单元测试（覆盖 `MediaUrlResolver` 镜像重写、`BoundedLruCache` 淘汰、`CatalogSearchEngine` 全角 `U+3000`/连字符折叠、`GunplaCatalogRepository` 别名提升与分页去重、`ViewportGeometry` 逆变换命中检测及 `KitStructureResolver` O(1) 索引）：

```powershell
cd android
$env:JAVA_HOME = "D:\tools\jdk-17"
$env:ANDROID_HOME = "D:\tools\android-sdk"
.\gradlew.bat testDebugUnitTest --no-daemon
```

编译 Debug / Release APK 并安装到设备：

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --no-daemon
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

## CI/CD 与 `git-cliff` 自动发版

仓库已配置 **GitHub Actions + git-cliff**（见 [`.github/workflows/build.yml`](./.github/workflows/build.yml) 与 [`cliff.toml`](./cliff.toml)）：

- 推送 `main` / PR：执行 `verify` 任务，校验 `cliff.toml`、签名脚本、鸿蒙路由与资源、Android 工程结构；
- 推送 `v*` 标签（例如 `git tag v0.2.0 && git push origin v0.2.0`）：并行构建 **HarmonyOS（`.app`/`.hap`）** 与 **Android（`GunplaMate-android-release.apk`）**，用 `git-cliff` 生成分类中文更新日志并发布到同一个 GitHub Release；
- 手动触发 `workflow_dispatch`：构建双端包并更新滚动 `latest` Release。

Fork 本仓库后，在 **Settings → Secrets and variables → Actions** 可选配置以下签名 Secrets：

| Secret 名称 | 平台 | 说明 |
| :--- | :---: | :--- |
| `OHOS_SIGNING_BUNDLE_B64` | HarmonyOS | Base64 编码的鸿蒙签名包（含 `.p12` / `.cer` / `.p7b` / `sign-config.json5`）；未配置时自动产出未签名 `.hap` |
| `ANDROID_KEYSTORE_B64` | Android | Base64 编码的 `.jks` 签名库；未配置时自动使用 debug 签名以便直接安装 |
| `ANDROID_KEYSTORE_PASSWORD` | Android | Keystore 密码 |
| `ANDROID_KEY_ALIAS` | Android | Key 别名 |
| `ANDROID_KEY_PASSWORD` | Android | Key 密码 |

---

## 致谢与协议

- 模型目录、板件实拍图、零件特写与说明书索引数据来自 [Veda](https://veda-build.vercel.app/) 公开目录接口。
- 界面设计与无障碍规范参考 `ui-ux-pro-max` 设计体系。
- 本项目基于 [MIT License](./LICENSE) 开源。
