# MaimaiData Android 功能清单（A0）

基线：`master` `abd72f3`（Android v2.8.1，`com.paperpig.maimaidata`）。

本清单按原版用户入口整理全部页面、弹窗、后台组件、系统能力依赖和建议迁移批次。每项均可独立交付和验收。迁移主计划见 [KMP_MIGRATION_PLAN.md](KMP_MIGRATION_PLAN.md)。

## 1. 底栏 Tab 1：曲库列表

| 功能 | 原版入口 | 关联组件 | 主要依赖与系统能力 | 批次 |
| --- | --- | --- | --- | --- |
| 曲库列表与筛选 | 启动默认首页（Tab 1） | `MainActivity`, `SongListFragment`, `SongListScreen`, `SongListCards`, `SongListFastScrollbar`, `SongSearchPanel`, `SongSearchState`, `SongSearchRules` | Room（`SongDao`/`ChartDao`/`AliasDao`）、SharedPreferences（收藏/搜索历史）、Glide、协程/RxJava | A4 |
| 搜索历史与排序 | 曲库页搜索栏 | `SongSearchPanel`, `SongSearchState`, `SongSearchRules`, `SongListFragment` | SharedPreferences、Room | A4 |
| 后台曲库更新胶囊 | 曲库更新进行中（首页底部） | `MainActivity`, `MainUpdateOverlay`, `SongDataUpdateCapsule`, `SongDataRepository.updateProgress` | Retrofit/OkHttp、文件下载、Room 事务写入 | A4 |
| 应用/曲库更新弹窗 | 启动自动检查、设置页手动检查 | `MainUpdateOverlay`, `AppUpdateConfirmDialog`, `SongDataUpdateConfirmDialog`, `AppUpdateChecker.resolveStartupPrompt` | Retrofit/RxJava、浏览器外链、SharedPreferences（忽略版本） | A4 |
| 歌曲详情与谱面切换 | 曲库/完成表/查分列表点击歌曲 | `SongDetailActivity`, `SongLevelFragment` | Room、Glide、自定义 View（`ChartBarView`）、好友成绩查询、SharedPreferences（收藏） | A4 |
| 键型分布图与判定扣分表 | 歌曲详情页 | `SongLevelFragment`, `ChartBarView`, `JudgmentLossUi` | 自定义绘图、计算逻辑 | A3（规则）/ A4（页面） |
| 歌曲详情好友达成率排名 | 歌曲详情页 | `SongDetailActivity`, `SongDetailFriendRankingLoader`, `FriendRankingRules`, `SharedFriendCatalogMatcher`, `FriendStore`, `FriendScoreStorage` | 本地加密存储、好友成绩快照查询 | A5 |
| 谱面/曲名 TTS 朗读 | 歌曲详情页 | `SongDetailActivity`, `TtsPlaybackCoordinator`, `TtsRules`, `SongTitleTtsPlayer`, `AndroidSongTitleTtsPlayer`, `TtsManager` | `tts-edge-java`、音频播放 | A5 |
| 曲绘大图查看、保存与分享 | 歌曲详情页点击曲绘 | `PinchImageActivity`, `PinchImageView` | 手势缩放、Glide、`PictureUtils`、`PermissionHelper`、`FileProvider` | A4（查看）/ A5（保存与分享） |

## 2. 底栏 Tab 2：查分与工具（`RatingFragment`）

### 2.1 离线计算工具

| 功能 | 原版入口 | 关联组件 | 主要依赖与系统能力 | 批次 |
| --- | --- | --- | --- | --- |
| FiNALE 转 DX | Rating 页 → DX分数转换 | `FinaleToDxActivity`, `activity_finale_to_dx.xml`, `finale_to_dx_styles.xml` | 纯离线计算、数字键盘、滚动、状态恢复 | **A2（首个试点）** |
| 单曲与目标 Rating 计算 | Rating 页 → Rating 计算器 | `RatingCalculatorActivity`, `RatingResultAdapter`, `ConvertUtils.achievementToRating` | 离线计算（共享 `AchievementRatingCalculator`）、列表展示 | A1（基础公式）/ A3（页面） |
| BREAK 绝赞分布 | Rating 页 → BREAK 分布 | `BreakDistributionActivity`, `BreakDistributionCalculator` | 离线计算（需隔离或替换 JVM `PriorityQueue`）、分页/取消、对话框 | A3 |

### 2.2 进度与完成表

| 功能 | 原版入口 | 关联组件 | 主要依赖与系统能力 | 批次 |
| --- | --- | --- | --- | --- |
| 等级完成表 | Rating 页 → 等级进度 | `LevelCheckActivity`, `LevelCheckAdapter`, `LevelArrayAdapter`, `ChecklistUi` | Room（`SongWithChartsDao`/`RecordDao`）、Glide、统计分母规则 | A4 |
| 版本/牌子完成表 | Rating 页 → 版本进度 | `VersionCheckActivity`, `VersionCheckAdapter`, `VersionArrayAdapter`, `ChecklistUi` | Room（`SongWithChartsDao`/`RecordDao`）、Glide、统计分母规则 | A4 |

### 2.3 账号、成绩与系统能力

| 功能 | 原版入口 | 关联组件 | 主要依赖与系统能力 | 批次 |
| --- | --- | --- | --- | --- |
| 水鱼账号登录/切换/删除 | Rating 页 → 水鱼登录/切换 | `LoginActivity`, `DivingFishLoginScreen`, `DivingFishAccountSheet`, `DivingFishLoginCoordinator`, `DivingFishAccountRules` | Retrofit/OkHttp、Cookie/Token 存储、SharedPreferences | A5 |
| 落雪账号绑定与玩家名片 | Rating 页 → 落雪绑定/名片卡片 | `RatingFragment`, `LxnsBindSheet`, `LxnsBindCoordinator`, `LxnsAccountRules`, `PlayerProfileCard`, `PlayerProfileRules`, `PlayerProfileRepository`, `PlayerProfileDao` | Retrofit/OkHttp、Room、Glide、Token 存储 | A5 |
| 个人成绩与 B50 导出分享 | Rating 页 → 查询成绩（水鱼/落雪） | `ProberActivity`, `ProberScreen`, `ProberRecordCard`, `ProberRules`, `LxnsRecordMapper`, `CreateBest50` | Room、Retrofit、`CreateBest50` 绘图、`PictureUtils`、`PermissionHelper` | A5 |
| 好友管理与 OAuth 中继 | Rating 页 → 好友管理；DeepLink `maimaidata://friend-oauth` | `FriendManageActivity`, `FriendManageScreen`, `FriendManageDialogs`, `FriendManageCoordinator`, `FriendManageRules`, `FriendStore`, `FriendScoreStorage`, `TokenCipher` | OAuth 浏览器跳转、DeepLink 回调、剪贴板、系统分享、加密凭证存储、Cloudflare Worker 中继 | A5 |
| 微信传分代理 | Rating 页 → 更新成绩（代理） | `LocalVpnService`, `HttpServerService`, `RatingTabScreen`, `WechatProxyCard`, `WechatProxyLogSheet`, `WechatProxyCoordinator`, `WechatProxyRules`, `CrawlerCaller`, `WechatCrawler`, `LxnsHtmlUploader` | Android `VpnService`、NanoHTTPD 本地服务、剪贴板、拉起微信、VPN 授权与帮助弹窗 | A5（保留 Android 原生能力，按能力开关展示） |

## 3. 设置与关于

| 功能 | 原版入口 | 关联组件 | 主要依赖与系统能力 | 批次 |
| --- | --- | --- | --- | --- |
| 设置页 | 首页顶栏菜单 → 设置 | `SettingsActivity`, `SettingsFragment`, `settings_preferences.xml` | SharedPreferences、手动检查应用/曲库更新 | A4 |
| 关于页 | 设置页/菜单 → 关于 | `AboutFragment`, `abot_preferences.xml` | 版本信息、开源协议资产文件、浏览器外链 | A4 |

## 4. 平台基础与全局基础设施

| 模块 | 当前实现 | Android 阶段策略 |
| --- | --- | --- |
| 主框架与导航 | `MainActivity`, `MainShellScreen`, `MainShellModels`, `AndroidMaimaiDxBackground`, `EdgeToEdgeHelper` | A6 已完成统一 Compose 首页外壳与导航重构，清理旧 `BaseActivity`、`BaseFragment`、`SongListFragment`、`RatingFragment` 与全部 XML 布局/菜单/动画 |
| 数据库与持久化 | `AppDataBase`（Room 2.7.0，schema v1–v4）、DAO、迁移链 | Android 阶段保留 Room v4 与全部迁移语义，逐步抽取仓库接口 |
| 共享规则层 | `:shared`（KMP + Compose Multiplatform，仅 `androidTarget`） | A1 落地工具链与 `AchievementRatingCalculator`，A2 落地 FiNALE 转 DX 规则、状态与 CMP 页面 |
| 凭证与偏好 | `SpUtil`, `Settings`, `TokenCipher` | 普通偏好与敏感凭证分开，禁止复制密码/Cookie/Token 到共享明文配置 |
| 网络与图片 | Retrofit 2.9、RxJava 2、Gson、OkHttp 4.9、Glide 4.12 | 保留在 Android 适配层，按功能抽取共享模型与接口 |

## 5. 推荐迁移顺序

1. **A1 共享模块**：升级兼容工具链，接入 `:shared`（仅 `androidTarget`），迁移 `ConvertUtils.achievementToRating` 并补齐边界测试。
2. **A2 首个完整页面**：迁移 `FinaleToDxActivity`（FiNALE 转 DX），验证 KMP 逻辑 + CMP UI + 资源 + 状态保存 + 返回/键盘/Edge-to-Edge 全链路。
3. **A3 其余计算工具**：单曲与目标 Rating 计算、判定扣分规则、BREAK 绝赞分布（替换 JVM `PriorityQueue`）。
4. **A4 曲库与进度**：搜索历史、曲库列表与筛选、歌曲详情、谱面切换、等级/版本完成表、设置与关于、大图查看。
5. **A5 账号、成绩与系统能力**：水鱼登录、落雪绑定与名片、个人成绩与 B50 导出分享、好友管理与 OAuth、歌曲详情好友排名、微信传分代理、TTS 朗读。
6. **A6 Android 整体回归**：统一导航与样式，复测全量回归、升级安装、性能与依赖跨平台边界，清理已验收的旧实现。
