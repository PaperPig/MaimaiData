# MaimaiData 跨平台迁移计划

**状态：Android 迁移（A0–A6）全部已通过，iOS 宿主接入（I1）进行中。**

**iOS 开发入口**：[iOS 接入与验收计划](IOS_MIGRATION_PLAN.md) 是 I1–I3 的执行文档。每次接续开发先看文首进度与当前阶段，按第 3 节提醒构建，按第 5 节逐步交付 Debug 开发者菜单。多个功能可以共用一个体验包，仍然逐项验收。

目标是用同一份 Kotlin 业务代码和 Compose Multiplatform 页面产出 Android 与 iOS 应用。先在 Android 完成迁移并对照原版验收，确认可替代当前版本后，再开始 iOS 工程和平台适配。现有 Android 产品是行为和界面的基准。

**逐功能验收。** 每完成一个功能，开发者自测后交给你校对。你确认没问题，该功能即验收通过。无需截图、录像或另行提交验收材料。

## 1. 方案判断

| 问题 | 结论 | 对本项目的影响 |
| --- | --- | --- |
| KMP 是否合适 | 推荐 Kotlin Multiplatform（KMP）配合 Compose Multiplatform（CMP） | Kotlin 的模型、算法、页面状态和大部分 UI 可以共用。已有 Android 代码可按功能逐步替换，保留持续发布能力。 |
| 要先把 XML 全部改成 Compose 吗 | 无需一次改完 | 先搭共享模块，迁一个功能就直接把它的 UI 写进 `commonMain`。Android 通过原 Activity 或 Fragment 承载，未迁页面继续用 XML。 |
| Compose 能在 iOS 上运行吗 | 共享 Compose API 可以 | [JetBrains 支持矩阵](https://kotlinlang.org/docs/multiplatform/supported-platforms.html)将 Android 和 iOS 上的 KMP 与 CMP 均列为 Stable。混入 `Context`、`R.*`、`AndroidView` 或 JVM 专属 API 的代码仍需隔离。 |
| 为什么先做 Android | 可以用同一设备、同一数据、同一交互路线对照 | 把迁移造成的差异和 iOS 平台差异分开排查。代价是 Apple 平台上的渲染、依赖和系统行为会较晚得到验证。 |
| 何时开始 iOS | Android 各功能经你验收通过、A6 整体回归完成后 | 在此之前不写 Swift、`iosMain`、Xcode 工程、iOS 打包或签名流程。Android 阶段只核对依赖的跨平台支持情况。 |

**一份代码的边界**是同一条主线、同一个业务实现、同一套共享页面和测试。Android 与 iOS 分别保留启动入口、系统授权、凭证保存、文件处理、分享、音频和签名。Android 达到原版一致是进入 iOS 的条件，iOS 仍需独立编译与验收。

## 2. 基线与版本管理

基线为 `master` 的 `abd72f3`，Android v2.8.1。当前仅有 `:app` 模块，Kotlin 2.1.0、AGP 8.9.0、Gradle 8.11.1、JDK 17、Room 2.7.0。Android 的 minSdk 为 28，compileSdk 和 targetSdk 均为 34。

`app/src/main` 下有 114 个 Kotlin 文件、29 个 Java 文件和 47 个布局 XML（含一个版本限定变体）。按文件名统计有 13 个 Activity 和 6 个 Fragment，含基类。布局还包括列表项、对话框和复用控件。进度按用户能完成的任务计算，删除的 XML 数量仅供参考。

### 同仓库、独立分支、独立目录

- 原目录的 `master` 继续维护和发布 Android。迁移分支 `migration/kmp` 从同一个基线创建，独立工作目录为 `.worktrees/kmp`。两边共用 Git 历史，各自拥有源码和构建输出。
- 不需要新建远程仓库。另建仓库适用于需要独立权限或另行发布的产品，本项目最终要合回原仓库，保留共同历史更容易同步修复。
- 迁移期间只在迁移目录提交。每批开始前把 `master` 新增的修复合入迁移分支，更新基准版本和受影响的测试。主线紧急修复先落到 `master`，再同步过来。
- 每批拆分工具链、业务抽取、页面接入、旧代码清理。每一步可以单独回退。先保留旧入口用于对照，验收通过后再删该功能的旧实现，避免两套逻辑长期分叉。
- 计划在双端验收后通过 PR 合回 `master`。合并前再对比最新主线，复测升级、数据和发布包。迁移完成后双端随同一主线演进。

## 3. 目标结构和迁移规则

以下是实施后的目录设计，当前不创建这些模块。

| 位置 | 负责内容 | 约束 |
| --- | --- | --- |
| `shared/src/commonMain` | 模型、计算、用例、仓库接口、页面状态、共享 Compose UI 和资源 | 不引用 Android SDK、JVM 专属类、UIKit 或平台资源 ID。页面通过事件和接口调用外部能力。 |
| `shared/src/commonTest` | 固定输入、预期输出、异常和状态转换测试 | 从原版收集脱敏样本，两端执行同一组规则。 |
| `app` 与必要的 `androidMain` | Android 入口、过渡期 XML、Room、已有网络和系统服务适配 | 保留原包名、升级路径、数据和用户操作习惯。原 Activity 可先只承载一页共享 UI。 |
| 后续的 `iosApp` 与 `iosMain` | iOS 入口、共享页面宿主、原生能力适配 | A6 通过后再创建。共享页面和规则直接复用。 |

每个功能都按以下顺序推进。

1. 核对该功能的原版入口、操作和异常处理，为关键规则准备回归用例。
2. 提取独立规则和状态，先让旧 Android 页面调用共享逻辑。核对结果后再迁 UI。
3. 在 `commonMain` 编写 CMP 页面。业务文案、图标和颜色逐步进入共享资源，宿主提供返回、分享、权限等回调。
4. 从原 Android 入口接入并自测。完成后标记为「待验收」，提供可测试的版本、功能入口和简短的自测结果，交给你校对。
5. 你确认没问题即标记为「已通过」。如有问题，按反馈修复、自测后重新交给你验收。通过后再清理该功能已无引用的旧布局、适配器和重复公式。

## 4. Android 先行的实施顺序

| 阶段 | 实施内容 | 开发与自测重点 |
| --- | --- | --- |
| A0 功能梳理 | 按原版入口列出功能、关联页面、弹窗和系统依赖，排定迁移顺序。 | 清单中的每个功能都能单独交付和验收。只做梳理，无需制作基线包或留档。 |
| A1 共享模块 | 在迁移分支引入 KMP、CMP、共享资源和测试。先只让 Android 消费 `:shared`。迁移 `ConvertUtils.achievementToRating`，保持原调用位置可用。 | 原 Android 界面不变，编译、原有测试、共享边界测试通过。没有数据库、包名、权限或登录变化。 |
| A2 首个完整页面 | 按第 5 节迁移 `FinaleToDxActivity` 的 FiNALE 转 DX 功能，保持 Rating 页原入口。 | 开发者自测后交给你校对。你确认通过后，再将这套做法用于后续功能。 |
| A3 其余计算工具 | 依次迁移单曲与目标 Rating、判定掉率、BREAK 分布。将 `BreakDistributionCalculator` 的 JVM 优先队列依赖隔离或替换。 | 系数临界点、AP/AP+、目标推荐、分布顺序、分页和取消行为一致。无计算卡顿或重复结果。 |
| A4 曲库与进度 | 先接现有数据接口，再迁搜索历史、列表和筛选、详情、谱面切换、图表与大图、等级和版本进度、设置和关于。逐项交付验收。 | 冷启动、离线、更新失败、收藏、排序、搜索、详情和统计可对照。列表滚动、图片内存与旧版比较。 |
| A5 账号、成绩与系统能力 | 按水鱼、落雪、个人成绩和 B50、好友与 OAuth、微信传分、朗读、图片保存和分享逐项迁移。每项先抽接口，再接页面。 | 登录、切换、删除、失败恢复和成绩归属正确。真实写入用获授权的测试数据单独验收。Android 原生功能可继续使用。 |
| A6 Android 整体回归 | 统一首页与导航，检查功能间衔接、升级安装、后台恢复、资源和性能。 | 开发者按第 6 节做整体回归。已通过的功能无需重复验收，若发现回归问题，修复后只将受影响的功能交给你复验。 |

A1 的工具链选择需参考 [KMP 兼容表](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html)。现有 Kotlin 2.1.0 搭配的 Gradle 和 AGP 超出了该版 KMP 的完整支持范围。实施时先验证 Kotlin、Compose 编译器、AGP、KSP 和 Room 的组合，必要升级单独提交。避免把 targetSdk 行为变更混在页面迁移中。

## 5. 首个试点的开发自测用例

选择 FiNALE 转 DX，因为它可以离线运行，有明确的四行四列输入和可核算的输出，同时能检验数字键盘、滚动、表单校验、状态恢复和返回导航。暂时不触碰账号、网络和数据库。

**原版对照文件**为 `RatingFragment.kt`、`FinaleToDxActivity.kt`、`activity_finale_to_dx.xml` 和 `finale_to_dx_styles.xml`。基线入口为 Rating 页的「DX分数转换」。

| 输入（未写项留空） | 原版预期 | 验收重点 |
| --- | --- | --- |
| 全部留空 | 提示至少填写一项判定次数，结果显示占位符 | 错误位置、首次输入焦点 |
| TAP PERFECT = 1 | 100.0000% | 无 BREAK 时不加奖励 |
| BREAK PERFECT = 1 | 100.5000% – 101.0000% | 区间、四位小数 |
| 上一项再填绝赞总分 2550 | 100.7500% | 精确值替换区间 |
| BREAK PERFECT = 1，总分 2499 或 2601 | 绝赞总分报错，清除旧结果 | 边界 2500 和 2600 允许 |
| BREAK 四类判定各 1 次 | 47.8000% – 55.4250% | GREAT 上下界和额外奖励 |
| 计算后旋转、切后台、返回再进入 | 状态保留或重置行为与原版一致 | 输入、结果、滚动、焦点和返回栈 |

上表数字按基线公式推导，供开发者在 A2 自测。你可以按日常使用方式校对，无需逐条执行或填写这张表。

## 6. Android 整体回归与进度

- [x] 功能清单中的各项均已由你确认通过，没有遗漏的入口或未处理的反馈（A6 统一首页外壳 `MainShellScreen`、背景裁剪与 NEW 淡入淡出节奏修复已通过用户验收）。
- [x] 开发者检查跨页面导航、键盘、系统栏、返回、旋转及深色系统设置，覆盖较新系统（真机 `PKH110` Android 17 / API 37）与小屏/横屏容器（`320×568dp`、`640×360dp` Compose 插桩测试）。**残余风险：无 API 28 实体机，minSdk 28 仅通过 Lint `NewApi=0` 与兼容 API 核查。**
- [x] 计算数值、舍入、排序、筛选、进度分母、成绩归属和 B35/B15 选取与原版一致。包含 SD/DX 同基础 ID、同名曲、空白曲名、宴会场和双人谱（已由 `:shared` `A6RegressionEdgeCasesTest` 与原有 160 条共享单测覆盖）。
- [x] 分别测试全新安装和同包名同签名覆盖升级。Room v4 schema 与 `master` 零差异；6 张表读写与事务回滚、收藏/设置/搜索记录/历史账号/落雪绑定/加密好友库往返已通过 `A6PersistenceUpgradeTest`；真机 `master` → `migration/kmp`（`adb install -r`）覆盖升级正常启动无崩溃。
- [x] 测试无网络、超时、取消、授权拒绝、凭证过期、账号切换、OAuth 回调、后台恢复及分享失败（`A6RegressionUiTest` 覆盖真实 `maimaidata://friend-oauth?error=access_denied` DeepLink 回调，修复 `PictureUtils.savePicture` IO 线程 Toast 崩溃与 `uri!!` 空指针、`PictureUtils.shareImage` 与 `FriendManageActivity` 分享 `ActivityNotFoundException` 兜底；未保存明文凭证）。
- [x] 对比冷启动、长列表滚动、峰值内存、B50 导出时间与包体积（真机 `PKH110` 实测，Release 包因 `minifyEnabled = false` 未混淆导致 Compose/Material3 DEX +14.92 MB）：
  - APK 体积：Debug `36.53 MB` → `57.18 MB`（+20.65 MB）；Release 未混淆 `31.66 MB` → `46.69 MB`（+15.03 MB；`res` 1176→948 文件，-0.13 MB）。
  - 冷启动（5 次中位数）：`504 ms` → `549 ms`（+45 ms / +8.9%）。
  - 曲库滚动（`gfxinfo`）：Janky `3 (0.63%)` → `8 (1.79%)`，legacy janky `106 (22.27%)` → `60 (13.45%)`，p50/p90/p95/p99 `8/16/16/18 ms` → `8/12/17/28 ms`。
  - 内存（`meminfo`）：Total PSS `212.3 MB` → `229.9 MB`（+17.6 MB / +8.3%）；Native Heap `50.9 MB` → `47.2 MB`；Graphics `43.4 MB` → `43.4 MB`。
  - B50 导出（50 张合成卡 `2150×1550`）：`176 ms`。
- [x] 共享代码不引用 Android/JVM 专属 API（`commonMain` 扫描 0 违规）；已清理旧 `BaseActivity`、`BaseFragment`、`SongListFragment`、`RatingFragment`、`WindowsUtils`、`ConvertUtils`、`Extensions`、全部 XML 布局/菜单/动画及 110 项 `UnusedResources`（保留 VPN `R.array.bypass_private_route` 与 `CreateBest50` 静态映射的 `mmd_player_num_drating_0..9`），移除 5 个无用 AndroidX 依赖；依赖跨平台矩阵与未验证风险已登记（iOS 宿主/Keychain/Ktor/Coil/B50 绘图/TTS 播放/微信传分限制见第 7–8 节）。
- [x] 共享测试（160/160）、Android 单测（9/9）、真机插桩测试（15/15）和 Debug/Release 构建通过；Lint `NewApi=0`、`UnusedResources=0`（45 条 warning，仅 1 条既有的 Glide 4.12.0 `NotificationTarget` `NotificationPermission` 误报）。阻断问题为零。

开发者按功能更新进度。状态为「待迁移 → 开发中 → 待验收 → 已通过」。收到修改反馈后转为「待修复」，修复并自测后回到「待验收」。完整功能清单见 [ANDROID_FEATURE_INVENTORY.md](ANDROID_FEATURE_INVENTORY.md)。

| 功能 | 入口 | 状态 | 反馈与处理 |
| --- | --- | --- | --- |
| 曲库列表与筛选 | 首页 Tab 1 | 已通过 | A4-6 列表与 A4-7 筛选面板均已验收通过，已清理旧 SongListAdapter、SongListItemAnimator、SearchLayout、ClearEditText、相关 XML/drawable/style/string（`flexbox` 仍供 A5 `item_owner_share_account.xml` 使用） |
| 搜索历史与排序 | 曲库页搜索栏 | 已通过 | A4-7 已验收通过，排序与历史规则统一走 `:shared`，已清理旧 `SongSortField` 与历史列表 XML |
| 后台曲库更新与更新弹窗 | 首页 / 设置页 | 已通过 | 验收通过，已清理旧 AppUpdateDialog、view_song_data_update_status.xml 及未引用的字符串与颜色 |
| 歌曲详情与谱面切换 | 曲库/完成表/查分点击歌曲 | 已通过 | 验收通过，已清理旧 SongLevelFragment、ChartBarView、JudgmentLossUi 及相关 XML/样式/资源 |
| 曲绘大图查看、保存与分享 | 歌曲详情页点击曲绘 | 已通过 | A4 查看页、歌曲详情曲绘联动过渡动画（`SharedCoverViewerOverlay`）及保存/分享均已验收通过，A6 已修复 `PictureUtils` IO 线程 Toast 与异常兜底 |
| FiNALE 转 DX | Rating 页 → DX分数转换 | 已通过 | 验收通过，已清理旧 XML 布局与样式 |
| 单曲与目标 Rating 计算 | Rating 页 → Rating 计算器 | 已通过 | 验收通过，已清理旧 XML 布局、样式、适配器与模型 |
| 判定扣分规则与展示 | 歌曲详情页 / BREAK 分布弹窗 | 已通过 | 验收通过，`shared` 规则与 `JudgmentLossTable` 由歌曲详情与 BREAK 分布共用 |
| BREAK 绝赞分布 | Rating 页 → BREAK 分布 | 已通过 | 验收通过，已清理旧 XML 布局、副本算法与未引用字符串 |
| 等级完成表 | Rating 页 → 等级进度 | 已通过 | 验收通过，已清理旧 XML 布局、适配器与模型 |
| 版本/牌子完成表 | Rating 页 → 版本进度 | 已通过 | 验收通过，已清理旧 XML 布局、适配器与模型 |
| 水鱼账号登录/切换/删除 | Rating 页 → 水鱼登录/切换 | 已通过 | A5-1 已验收通过，已清理旧 `AccountListBottomSheet`、`AccountAdapter`、相关 XML/图标/未引用字符串，并已将 `DivingFishAccountTest` 迁至 Compose UI 测试 |
| 落雪账号绑定与玩家名片 | Rating 页 → 落雪绑定/名片 | 已通过 | A5-2 已验收通过，已清理旧 `LxnsBindDialog`、`dialog_lxns_bind.xml`、`bg_profile_avatar_placeholder.xml`、`ic_player_star.xml` 及未引用字符串 |
| 个人成绩与 B50 导出分享 | Rating 页 → 查询成绩 | 已通过 | A5-3 已验收通过，已清理旧 `RecordAdapter`、`ProberVersionAdapter`、相关布局/菜单/shape 资源与未引用颜色及字符串 |
| 好友管理与 OAuth 中继 | Rating 页 → 好友管理 / DeepLink | 已通过 | A5-4 已验收通过，统一了卡片主次按钮高度（`40.dp`），已清理旧 `FriendAdapter`、5 个 XML 布局、按钮样式、`ic_trash_outline.xml`、未引用字符串及 `flexbox` 依赖 |
| 歌曲详情好友达成率排名 | 歌曲详情页 | 已通过 | A5-5 已验收通过，已将好友谱面键解析、曲库匹配、资格过滤、并列排名与详情加载器迁至 `:shared`，并清理 3 条未引用 `song_friend_ranking*` 字符串 |
| 微信传分代理 | Rating 页 → 更新成绩 | 已通过 | A5-6 已验收通过，已修复状态日志框行高与居中，已清理旧 `ProberUpdateDialog`、`dialog_prober_update.xml`、`selector_filter_btn_*.xml`、`bg_collapsible_header.xml`、`ic_expand_more.xml`、`ButtonStyle`、`status_box_bg` 及 31 条未引用字符串 |
| TTS 朗读 | 歌曲详情页 | 已通过 | A5-7 已验收通过，已将朗读文本校验、缓存键原文、SSML 构造/转义、重试策略、`SongTitleTtsPlayer` 接口与 `TtsPlaybackCoordinator` 状态机迁至 `:shared` 并清理 4 条未引用 TTS 字符串 |
| 设置与关于 | 首页顶栏菜单 → 设置 | 已通过 | 验收通过，已清理旧 SettingsFragment / AboutFragment 与 XML 资源 |

## 7. 避免返工的技术边界

| 模块 | Android 阶段 | iOS 阶段 |
| --- | --- | --- |
| Room 与持久化 | 保留 `AppDataBase`、DAO 和迁移链。先抽仓库接口，隔离 Entity 上的 Parcelable、资源 ID 和 Context。 | 再评估 [Room KMP](https://developer.android.com/kotlin/multiplatform/room) 和 SQLite 驱动。单独处理路径和初始化，先做迁移与事务测试。 |
| 网络、模型与图片 | Retrofit、RxJava、Gson、Glide 可在 Android 适配层继续工作。按功能引入协程、共享模型，确有收益再换 Ktor、序列化库和 Coil。 | 复用已有共享协议和状态，补平台网络引擎、缓存路径与系统配置。 |
| 设置与账号 | 普通偏好和敏感凭证分开。保留已有账号兼容逻辑，禁止复制密码、Cookie、Token 到共享明文配置。 | Keychain 等系统存储，复测解绑、撤销、过期和回调。 |
| 自定义 View、B50 和 TTS | 图表、背景和手势逐步改成 CMP。绘图先复用 `CreateBest50`，朗读先复用 `TtsManager`。共享导出数据、版式和朗读文本。 | 适配图片渲染、系统分享、相册和语音播放。用相同成绩比对 B50 成图。 |
| 微信传分 | 保留 Android `VpnService` 等现有能力，页面按能力开关展示。 | 优先评估水鱼、落雪同步或用户主动导入。自动传分另做可行性评审。[Apple TN3120](https://developer.apple.com/documentation/technotes/tn3120-expected-use-cases-for-network-extension-packet-tunnel-providers) 对 Packet Tunnel 的用途有限制，不能假定可直接复刻 Android 流程。 |

## 8. Android 验收后的 iOS 与发布

1. **I1 先验证宿主。** 在 Windows 上维护 iOS 目标、原生入口和共享资源，由 GitHub Actions 托管的 macOS runner 使用 Xcode 构建 [Apple 最终二进制](https://kotlinlang.org/docs/native-target-support.html)，在云端模拟器运行 FiNALE 页面，复用第 5 节测试。
2. **I2 按功能接平台实现。** 按离线工具、曲库、账号、好友、导出与系统能力的顺序接入。共享层只修复跨平台问题，避免另写一份业务规则。验证安全区、键盘、返回手势、无障碍、性能与后台行为。
3. **I3 双端发布演练。** 让同一提交分别构建 Android 和 iOS，执行相同数据用例，保留两端产物与测试报告。签名资料独立管理，iOS 真机与分发单独验收。确认平台差异、发布范围和回滚点后再合回主线。

**当前阶段为 I1**，按 [iOS 接入与验收计划](IOS_MIGRATION_PLAN.md) 验证 Windows 本地开发、GitHub Actions 按需构建和 FiNALE 首个可操作页面。
