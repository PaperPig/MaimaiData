# MaimaiData iOS 接入与验收计划

适用于 `migration/kmp`，承接 [Android A6 验收与 I1–I3 总计划](KMP_MIGRATION_PLAN.md)。后续 iOS 开发默认按本文推进。

**当前进度**：I1 本地准备已完成，待触发首次 GitHub Actions `full` 验证。已完成 `:shared` 双 iOS 目标与静态框架（`Shared`）、`gradlew` LF 与可执行权限（`100755`）、`:shared` iOS Release 入口、独立 Debug 模块 `:shared-debug`（含 I1 脱敏样例、开发者菜单与 iOS Debug 入口）、`iosApp` Xcode 工程与 XCUITest 冒烟测试、以及仅监听 `ci/ios` 的 [Actions 工作流](../.github/workflows/ios-verify.yml)。Windows 本地结果：`:shared:testDebugUnitTest` 160/160、`:shared-debug:testDebugUnitTest` 6/6、`:app:testDebugUnitTest` 9/9、`:app:assembleDebug` 通过；`iosSimulatorArm64` 四个 `.klib` 编译任务全部成功（产物位于 `shared/build/classes/kotlin/iosSimulatorArm64/{main,test}/klib/` 与 `shared-debug/build/classes/kotlin/iosSimulatorArm64/{main,test}/klib/`）。待验收项：首次 `ci/ios` 云端 `full` 构建（Swift/链接/资源打包/XCUITest/Native 单测）与下载 `.app` 体验包后的浏览器或后续真机验收。最近一次构建链接：尚未触发。下一步：等待确认是否推送 `HEAD:refs/heads/ci/ios` 触发首次 `full` 构建。

**每次接续开发**先核对本段进度、[当前阶段](#4-按功能推进)和[开发者菜单](#5-debug-开发者菜单)。完成一批后更新本段，记录已完成项、本地测试结果、待验收项、最近一次构建链接及下一步。按[触发节点与提醒](#触发节点与提醒)跟进，已有体验包能验证的反馈优先复用原包。

**开发环境**：本地只有 Windows。代码和工程配置在 Windows 上维护，Xcode 编译、iOS 模拟器测试和设备包签名统一交给 GitHub Actions 托管的 macOS runner。普通提交不触发构建。每批共用一个体验包，逐项确认功能。

## 1. 在 Windows 上如何亲手验证

| 你要做的事 | 建议方式 | 需要重跑 Actions 吗 |
| --- | --- | --- |
| 调公式、状态、布局、异常分支 | 本机单测 + Android 模拟器或现有 Android 真机，使用固定数据 | 不需要 |
| 在浏览器点按 iOS 版 | 从 Actions 下载压缩的 ARM 模拟器 `.app`，将脱敏体验包手动上传到 [Appetize](https://docs.appetize.io/platform/app-management/uploading-apps/ios)，用 Windows 浏览器打开 | 同一版本反复操作无需构建。服务有独立用量限制，先试 FiNALE 页的渲染与输入 |
| 排查编译错误、崩溃或浏览器无法运行的情况 | 在 Windows 查看 Actions 日志和下载的诊断文件，结合测试摘要与截图定位失败步骤 | 先复用现有结果，集中修复后再按需申请构建 |
| 在 iPhone 上做最终验收 | I3 配置独立的 Actions 签名与分发流程，通过 [TestFlight](https://developer.apple.com/testflight/) 安装设备包 | 每个候选版本打一次设备包，可以反复测。没有 iPhone 时请测试者验收，未验证项保留待验状态 |

模拟器包不能安装到 iPhone。浏览器体验包只放固定曲库、假账号和脱敏成绩，关闭真实写入，不内置凭证。若无法使用浏览器服务，先核对自动化结果，手势、键盘等交互体验留待 TestFlight 真机验收。

## 2. 开发与验证分层

### Windows，每次改动

当前 Kotlin 2.2.21、Compose Multiplatform 1.9.3、Gradle 8.11.1、JDK 17。已有 80 个 `commonMain` Kotlin 文件。先保留版本，控制引入 iOS 时的变量。

```powershell
# 只动共享逻辑时
.\gradlew.bat :shared:testDebugUnitTest
# 改接口、导航、依赖，或准备出体验包时
.\gradlew.bat :shared:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug
# 有 Android 设备时，按需运行现有插桩回归
.\gradlew.bat :app:connectedDebugAndroidTest
```

这些单测在 JVM 上执行，当前基线为共享 160 项、Android 模块 9 项。优先让 Android 与 iOS 体验包使用同一组脱敏样本，覆盖空库、断网、超时、账号过期、同名曲、SD/DX 同 ID 和 B50 排序。为调试版提供场景切换入口，在同一个安装包中切换，发布版移除。先复用 Android 测试环境，无需为预览增加 Desktop 目标。

在 Windows 试一次 `.\gradlew.bat :shared:compileKotlinIosSimulatorArm64`，检查任务确实执行并产出 `.klib`。Kotlin 2.2.20 起默认支持[有条件的库交叉编译](https://kotlinlang.org/docs/whatsnew2220.html#stable-cross-platform-compilation-for-kotlin-libraries)。若遇到 cinterop 或宿主环境限制，记录原因并随下一批 Actions 构建验证。由 Actions 生成 [Apple 最终产物](https://kotlinlang.org/docs/native-target-support.html)，验证 Swift、链接、资源打包和运行行为。

### GitHub Actions，每批只选一种验证方式

| 模式 | 执行内容 | 启动模拟器 |
| --- | --- | --- |
| `build` 出体验包 | Xcode Debug，构建目标为 `generic/platform=iOS Simulator`，只编译 arm64。打包 `.app`，保留目录结构与执行权限 | 否 |
| `smoke` 体验包 + 冒烟 | 同一个 job 内使用 [build-for-testing 与 test-without-building](https://developer.apple.com/library/archive/technotes/tn2339/_index.html)，从同一构建输出取体验包。只选一台已安装运行时的 iPhone，运行启动、关键输入、结果与返回测试 | 是 |
| `full` 阶段回归 | 体验包 + 冒烟，再跑 `:shared:iosSimulatorArm64Test` 验证 Native 下的共享测试和 iOS 专属测试。首次接入、核心算法或存储层调整、发布前使用 | 是 |
| 设备候选版 | `iosArm64` 设备归档、签名、分发，在独立受保护流程执行 | 构建本身不需要 |

正常出包无需先跑一次独立编译工作流。Native 单测会额外链接测试程序，避免每次改文案都跑。

## 3. 控制 GitHub Actions 调用次数

### 触发节点与提醒

第 4 节的六个阶段各安排一次集中验证。到达节点时，开发者先在当前对话中提醒你。普通提交、单页调整和本地测试都不自动触发 macOS 构建。

| 提醒节点 | 何时提醒 | 建议模式 |
| --- | --- | --- |
| I1 | iOS 宿主、FiNALE 页面、第一版开发者菜单和工作流已就绪，准备首次云端编译运行 | 阶段回归 |
| I2a | 首页、离线工具、设置和关于可一起验收 | 体验包 + 冒烟 |
| I2b | 曲库、详情和进度已接入真实持久化，可验证重启和离线行为 | 阶段回归 |
| I2c | 账号、成绩和好友流程可一起验收 | 体验包 + 冒烟 |
| I2d | B50、分享、相册和 TTS 已接入，可区分模拟器与真机检查项 | 体验包 + 冒烟 |
| I3 | 双端候选提交已确定，准备发布演练 | 阶段回归，另安排真机候选包 |

- **本地开发完成时**，开发者汇报本批功能、本地自测结果、仍需 iOS 验证的内容及建议模式，询问是否触发本轮 Actions。默认等你确认后再触发。若你已明确授权本轮构建，直接按授权执行。
- **构建结束时**，由开发者在当前任务中跟进并回复运行链接、构建与测试结果。成功时附体验包下载入口和验收步骤，失败时说明失败环节、修复建议和是否需要重跑。没有额外授权时不自动重跑。
- **验收完成时**，按你的反馈逐项更新状态。自动测试通过的功能先标为「待验收」，你确认后再标为「已通过」。

六个节点是计划中的集中验证机会。若原生问题阻塞开发，先查看失败步骤的日志。模拟器测试失败时，优先查看工作流导出的 `diagnostics/xcresult-summary.json` 和可用附件。若信息不足，在下一批中补充针对性日志或复现用例。集中修复后说明仍需云端验证的内容，再按上述约定申请构建。

以上为对话内的跟进约定。当前尚未配置离线推送或后台通知。

### 工作流触发方式

1. **迁移期默认只监听固定验收分支** `ci/ios` 的 push。确认本轮构建和待验提交后，执行下方命令更新该分支才触发一次。普通 `migration/kmp` 推送不触发。工作流随待验提交一起进入验收分支，无需先改 `master`。验收分支只做快进更新，历史分叉时先核对提交。

   ```powershell
   git push origin HEAD:refs/heads/ci/ios
   ```

2. 迁移期默认执行「体验包 + 冒烟」。可让工作流读取验收提交的说明，包含 `[ios-build]` 时只出包，包含 `[ios-full]` 时做阶段回归。首次接入用后者。若要在界面选择模式，等工作流进入默认分支后启用 [workflow_dispatch](https://docs.github.com/en/actions/how-tos/manage-workflow-runs/manually-run-a-workflow)，选择迁移分支和模式。两种入口选一种作为日常方式，避免同一提交重复触发。
3. **同一批只用一个 macOS job**。用 [GitHub 的 arm64 runner](https://docs.github.com/en/actions/reference/runners/github-hosted-runners)，以 [macos-15 镜像](https://github.com/actions/runner-images/blob/main/images/macos/macos-15-arm64-Readme.md) + Xcode 26.0.x 作为首轮候选，匹配 [Kotlin 2.2.21 兼容表](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html)。运行前核对镜像实际安装的 Xcode、SDK、模拟器和 Android SDK 35。固定 JDK 17，记录版本。模拟器验证按分支设 [concurrency](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax#concurrency) 并取消过时任务，签名分发独立处理。
4. **让第二轮真正复用缓存**。[setup-gradle](https://github.com/gradle/actions/blob/main/docs/setup-gradle.md) 默认对非默认分支只读，为受信任的固定验收分支显式开启写缓存。启用 Gradle build cache，单独缓存 [~/.konan](https://kotlinlang.org/docs/native-improving-compilation-time.html)，按系统、架构、Kotlin 与 Xcode 版本隔离。避免每次换新 tag 导致缓存无法互用。先不缓存整个 DerivedData，不跑 clean、全架构 XCFramework 或 Release。
5. **保留一次运行能提供的诊断信息**。构建成功就压缩 `.app`，即使后续 UI 测试失败也保留它。输出提交 SHA、构建和测试耗时、缓存命中、失败截图、脱敏日志与测试结果，便于 Windows 直接查看。前两次分别记录冷启动和缓存命中耗时，再决定优化重点。运行失败时只重测受影响范围。

## 4. 按功能推进

| 阶段 | 交付与验证内容 | Actions 验证与人工验收 |
| --- | --- | --- |
| I1 宿主与首个可操作页面 | 同时声明 `iosSimulatorArm64()`、`iosArm64()` 和 framework。创建 `iosApp`、共享 Xcode scheme、`iosMain` 的 `ComposeUIViewController`。用最小菜单进入现有 `FinaleToDxScreen`，真实返回菜单 | 首次就做阶段回归，尽早发现整个 commonMain 的 Native 编译问题。不要等迁完业务才首次运行 |
| I2a 首页与离线工具 | 从 Android `MainActivity` 梳理导航和回调，复用 `MainShellScreen`，接 Rating、BREAK、设置与关于。接入图片渲染器、背景、图标和本地资源 | 同一体验包逐页确认。检查安全区、键盘遮挡、返回、滚动及前后台恢复 |
| I2b 曲库与进度 | 先接固定曲库，再接实际网络、缓存与数据库。先用一首歌验证读写、重启、事务回滚，再决定是否复用 Room KMP。保留 Android Room v4 升级链 | 在首次真实持久化时跑阶段回归。覆盖搜索、收藏、详情、曲绘、等级和版本进度、离线重开及更新失败 |
| I2c 账号与成绩 | 假账号跑通水鱼、落雪、切换与删除、成绩、好友排名，再接 Keychain、真实登录与 OAuth 回调 | 同批验收取消授权、凭证过期、账号隔离与深链返回。真实授权和写入仅用获授权测试账号，在受控设备执行 |
| I2d 导出与系统能力 | 对照 Android `CreateBest50` 验证 B50 版式和成绩，接分享、相册、TTS。按能力隐藏 Android 专属应用更新和微信 VPN 代理，保留曲库更新，另评估主动导入 | 模拟器可先看版式，真机检查相册拒绝、分享取消、语音中断、后台恢复和性能 |
| I3 发布演练 | 同一提交跑双端回归，复查当前 Apple 提交所需 SDK、签名与隐私配置，记录平台差异和未通过项 | 真机候选包验收后再合并。模拟器通过不能替代真机确认 |

### I1 实施检查单

- [x] 在 `:shared` 加入两个 iOS 目标和 framework，创建 `iosApp`、共享 scheme 与 `iosMain` 入口。保持 Windows 本地单测与 Android Debug 构建可用，记录 Windows 编译 `.klib` 的实际结果。（`:shared` 160/160、`:shared-debug` 6/6、`:app` 9/9、`:app:assembleDebug` 通过；Windows 上 `iosSimulatorArm64` main/test `.klib` 交叉编译全部成功。）
- [x] 先解决整个 `:shared` 的 Native 编译。即使首页只挂 FiNALE，编译也会覆盖其余共享源码。将 JVM 专属调用留在平台实现中。（全部 80 个 `commonMain` 文件与 `commonTest` 已通过 Windows `compileKotlinIosSimulatorArm64` / `compileTestKotlinIosSimulatorArm64`；链接与测试运行仍待 Actions `full` 验证。）
- [ ] 采用 [Xcode 直接集成](https://kotlinlang.org/docs/multiplatform/multiplatform-direct-integration.html)，由 Actions 中的 Xcode 调用对应模块的 `embedAndSignAppleFrameworkForXcode`，避免外层再单独链接一次。确认 Git 中 `gradlew` 可执行且使用 LF 换行。（已完成配置、`gradlew` `100755` 与 LF；待 Actions 验证。）
- [ ] 按 [UIKit 接入说明](https://kotlinlang.org/docs/multiplatform/compose-uikit-integration.html) 配置 `Info.plist` 和宿主，验证中文、图标与资源打包。进入依赖图片的页面前注入 `LocalMaimaiImageRenderer`，当前默认实现会抛错。（已配置 `Info.plist` 并注入 `IosPlaceholderImageRenderer`；待 Actions 验证。）
- [x] 交付[第一版开发者菜单](#5-debug-开发者菜单)，同一包可载入 FiNALE 样例、清空输入并返回。此时无需实现后续阶段的账号或曲库模拟。（已隔离到 `:shared-debug`，Android 使用 `debugImplementation`，iOS 仅 `Debug` 链接；待体验包验收。）
- [ ] 按第 3 节配置工作流，核对普通分支推送不会触发。完成本地检查后汇报并确认首次 `full` 构建，跟进运行结果和体验包。（已创建仅监听 `ci/ios` 的工作流；待确认后推送触发。）
- [ ] 首轮 UI 冒烟复用 [FiNALE 用例](KMP_MIGRATION_PLAN.md#5-首个试点的开发自测用例)。空输入提示错误，单独 TAP PERFECT = 1 得到 100.0000%，清空后 BREAK PERFECT = 1 且总分 2550 得到 100.7500%，改成 2499 报错并清除结果，最后收键盘并返回。
- [ ] 在 Windows 下载同一提交的体验包，通过浏览器实际操作输入、计算与返回。若浏览器环境不适配，核对 Actions 自动测试结果，将未能亲自操作的部分标为待真机验收。

## 5. Debug 开发者菜单

**目标**：在同一个体验包中切换样本、复现异常、恢复初始状态。每个阶段交付业务功能时一并交付对应菜单项。重复验证同一场景无需重新编译或触发 Actions。

### 入口与操作

- I1 在 Debug 启动页提供「开发者菜单」。I2a 接入 `SettingsFlowScreen` 后，入口改为「设置 → 关于 → 连点版本号 5 次」。交付体验包时随附当前入口说明。
- 菜单顶部显示构建版本、提交短 SHA、当前场景和数据来源。选择场景后点「应用」，回到对应功能并刷新状态。仅展示当前阶段已实现的场景。
- 提供「恢复默认场景」和「重置测试数据」。前者解除模拟故障，保留测试库中的收藏等用户操作。后者二次确认后只清空体验包的测试数据并恢复初始样本。重启应用保留已选场景和测试库，便于验收离线重开与持久化。

### 分阶段交付与验收

| 阶段 | 新增菜单能力 | 同一包内的验收操作 |
| --- | --- | --- |
| I1 | FiNALE 空表、TAP PERFECT = 1、BREAK PERFECT = 1 配总分 2550 或 2499 | 依次加载并手动计算，核对 100.0000%、100.7500% 和非法总分报错。清空后还能手动输入 |
| I2a | 离线工具入口、Rating 临界值、BREAK 多页分布样本 | 切换样本，核对结果、分页、取消和返回。确认新菜单入口可用 |
| I2b | 固定曲库、空库、同名曲、SD/DX 同 ID、模拟断网、请求超时、更新失败 | 收藏歌曲后模拟断网并重开，检查收藏与缓存。模拟更新失败后旧库仍可用，恢复正常后能重试 |
| I2c | 未登录、水鱼登录、落雪绑定、两套独立模拟账号与成绩、空成绩、凭证过期、OAuth 取消、好友排名 | 从账号 A 切到 B 再切回，核对成绩归属。模拟过期后检查重新登录提示，取消授权后可重试 |
| I2d | 固定 B35/B15 成绩、封面缺失、相册拒绝、分享取消、TTS 失败 | 用相同成绩对照 Android 的 B50 图，检查缺图、失败提示、恢复与重试。真实系统弹窗和音频行为另用真机验收 |
| I3 | 检查 Release 与 TestFlight 候选包 | 检查构建依赖和包内资源，确认不含调试菜单、测试样本和模拟服务。连点版本号无调试入口，正常功能仍可用 |

### 实现边界与回归

1. **隔离调试代码。** 由 Android Debug 和 iOS Debug 宿主装配菜单与模拟服务。共享页面只接收可选入口回调、初始输入或业务接口。将样本和模拟实现放入仅调试与测试构建引用的代码及资源中，发布构建从依赖和资源打包环节排除。
2. **复用真实业务规则。** 双端和自动化测试使用同一套脱敏样本。FiNALE 只预填输入，实际结果由现有计算器生成。账号优先复用 `DivingFishAuthClient`、`LxnsAccountClient`、`FriendRelayGateway` 等接口，朗读复用 `SongTitleTtsPlayer`。模拟响应仍经过已有状态机、排序和错误处理。
3. **分开模拟与真实环境。** 浏览器体验包固定接入模拟服务和独立测试库，禁止连接真实账号、写入线上成绩或读取真实凭证。真实 Keychain、网络、OAuth 和系统授权在受控设备上单独验证。菜单重置操作不得触及真实数据。
4. **防止场景串数据。** 切换场景时取消旧请求或忽略迟到响应，刷新关联页面状态。Windows 单测覆盖切换、恢复默认、重置、账号隔离和异常恢复。iOS 冒烟验证一次切换与恢复，复用当批工作流。交付说明中列出新增场景、预期结果和仍需真机确认的项目。
