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
| 靠眼睛在密密麻麻板件上找编号 | 点击 **「定位」** 自动 **2.25× 缩放聚焦红框**，橙框标出同板件待剪件 |
| 拼完忘记哪些板件已经空了 | 实时统计每片板件剩余数，清空时提示 **可收走** |
| 息屏/误触/进度丢失 | 自动 **屏幕常亮**、**左手/右手镜像**、**计时与进度本地持久化** |

---

## 核心特性

### 1. 一步找件 + 板件红框自动聚焦（`RunnerLocatorSheet`）
- 每个零件同时展示 **高清特写实拍图** 与所属板件上的精确归一化框选坐标；
- 点击 **「定位」** 自动平滑放大并居中聚焦目标零件（红框 + 自适应单行角标）；
- 同一步骤 / 部位落在同一片板件上的其他待剪零件同步以 **橙框** 高亮，点击框体即可切换；
- 点击 **「标记已剪」** 后自动跳转到下一个同板件待剪件，清空整片板件时触发完成提示与成功震动反馈。

### 2. 双模式自适应拼装工作台（`BuildWorkbenchPage`）
- **单步精拼模式**（如 `HG 异灵高达` 90 步、`HG 风灵高达` 74 步）：上半区显示步骤裁切图（支持双击/双指缩放与「第 N 页 · 原页」红框溯源），下半区自动联动本步零件与板件快捷定位芯片；
- **说明书 + 部位找件模式**（如 `RG 海牛高达`、`RG 元祖 2.0`）：上半区高清翻阅整页说明书，下半区按中英对照部位（`头部 · Head`、`躯干 · Body` 等）筛件与定位；
- **仅说明书兜底模式**：未录入零件结构的套件自动进入整本说明书浏览，并在首页清晰标记 `仅说明书`。

### 3. 桌面支架与单手人体工学
- **左手 / 右手镜像**：一键翻转零件卡片打勾热区与底部翻页按钮顺序；
- **自动屏幕常亮**：进入工作台自动常亮，退出自动释放；
- **实时计时与断点续拼**：进度与计时自动写入 `@kit.ArkData` Preferences，首页海军蓝「继续拼装」卡片一键直达上次位置；
- **触觉反馈**：接入 `@kit.SensorServiceKit` `effectId` 预设震动（模拟器无马达自动安全降级）。

### 4. `ui-ux-pro-max` 双主题设计系统
- 亮色 **Swiss Precision Workbench**（`#F8FAFC` 画布 / `#1E3A5F` 海军蓝 / `#DC2626` 朱红 CTA）与暗色 **OLED Cutting Mat**（`#090D12` 低眩光切割垫底色），详情见 [`design-system/gunplamate/MASTER.md`](./design-system/gunplamate/MASTER.md)；
- 全应用零 Emoji 图标，统一使用 23 枚 24×24 Phosphor 风格单色 SVG 矢量图标；
- 满足 WCAG ≥ 4.5:1 对比度、≥ `44vp` 触控热区、等宽数字（`'tnum' 1`）、骨架屏与零 CLS 布局。

---

## 代码架构（MVVM + 单一职责分层）

```text
GunplaMate/
├── AppScope/                          # 应用配置与 256×256 分层图标
├── design-system/gunplamate/MASTER.md # 设计系统规范
├── docs/screenshots/                  # 真机实测截图
├── scripts/ci_setup_ohos_signing.py   # CI 签名注入与 SDK 版本对齐脚本
├── cliff.toml                         # git-cliff 语义化更新日志配置
├── .github/workflows/build.yml        # GitHub Actions 校验、标签构建与 Release 发布
├── android/                           # 原生 Android（Kotlin + Jetpack Compose + Material 3）
│   ├── app/src/main/java/com/gunpla/mate/
│   │   ├── MainActivity.kt            # Compose Navigation 入口与 Coil OkHttp 初始化
│   │   ├── theme/GunplaTheme.kt       # 与鸿蒙 1:1 对齐的双主题 Token
│   │   ├── model/VedaModels.kt        # kotlinx.serialization 模型定义
│   │   ├── utils/                     # SectionLabels / Formatters
│   │   ├── services/                  # VedaApiService / BuildProgressStore / KitStructureResolver
│   │   └── ui/                        # PartCard / RunnerLocatorSheet / ZoomableManualView / 3 大页面
│   └── app/src/test/                  # JUnit 核心逻辑单元测试
└── entry/src/main/ets/
    ├── entryability/
    │   └── EntryAbility.ets           # 沉浸式安全区同步与进度仓库初始化
    ├── theme/
    │   └── GunplaTheme.ets            # 双主题 Token、Spacing / Radius / TypeScale / MotionTokens
    ├── model/
    │   └── VedaModels.ets             # 严格 ArkTS 1.1 接口模型定义
    ├── utils/
    │   ├── AppLogger.ets              # 统一 hilog 日志封装
    │   ├── Formatters.ets             # 计时与进度文案格式化
    │   └── SectionLabels.ets          # 部位中英对照映射
    ├── services/
    │   ├── network/VedaApiService.ets # Supabase REST/RPC 客户端 + 匿名 JWT 并发去重续期
    │   ├── storage/BuildProgressStore.ets # Preferences 持久化与 @ObservedV2 响应式进度
    │   ├── build/KitStructureResolver.ets # 板件/部位/步骤零件关联与快捷统计纯逻辑
    │   └── harmony/HapticsAndWindow.ets   # 震动反馈、屏幕常亮与状态栏样式
    ├── components/
    │   ├── RunnerLocatorSheet.ets     # 板件红框高亮自动缩放定位弹窗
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

### Android 端本地构建

> **环境要求**：JDK 17、Android SDK（`compileSdk 35` / `minSdk 26`）。

```powershell
cd android
$env:JAVA_HOME = "D:\tools\jdk-17"
$env:ANDROID_HOME = "D:\tools\android-sdk"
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
