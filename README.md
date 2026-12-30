# MaimaiData

MaimaiData 是面向舞萌 DX 玩家开发的 Android 应用，支持曲库检索、谱面信息与进度查询、Rating 计算、成绩查看和传分。

## 下载

在 [GitHub Releases](https://github.com/PaperPig/MaimaiData/releases) 下载已发布的 APK。应用支持 Android 9 及以上版本。

## 最近更新

### v2.8.1 Latest

1. 支持通过好友码查看水鱼和落雪查分器好友的成绩，并在歌曲详情比较达成率。
2. 修复水鱼账号含特殊字符时登录失败、删除当前账号后仍保持登录的问题。曲库更新写入失败时会保留原有数据。
3. 优化账号管理和更新流程。

### v2.8.0

1. 适配舞萌DX 2027
2. 支持落雪查分器
3. 微信传分支持选择传分目标与上传难度
4. 新增判定计算工具
5. 新增精简视图，支持新歌优先显示
6. 支持曲名语音朗读
7. 歌曲详情支持长图分享与 DX 分数显示
8. B50 图片支持预览与分享
9. 界面与交互优化
10. 修复部分已知问题

### v2.7.0

1. 支持舞萌DX2026

### v2.6.2
1. 添加资源文件
2. 修复部分歌曲无法上传到查分器的问题
3. 修复无法获取公众号成绩的问题

### v2.6.0 

1. 适配舞萌DX2025
2. 增加了历史搜索功能
3. 增加了传分功能
   实现方式来自[bakapiano](https://github.com/bakapiano/maimaidx-prober-updater-android)
4. 支持了id搜索歌曲
5. 部分界面布局调整

本版本开始数据由读取json文件修改为本地数据库获取，可能会导致意料之外的问题，请窒息

### v2.5.4
1. 修复打开版本进度崩溃问题
2. 增加歌曲id显示
3. 增加谱师名复制
4. 设置中可开启谱师名搜索和B50图片自定义昵称

### v2.5.3
1. 进度表记忆上次选择的版本和等级
2. 歌曲详情界面显示国服添加版本和谱面类型
3. 歌曲详情界面长按标题和别名可以进行复制
4. 歌曲详情界面点击歌曲封面可查看大图

### v2.5.0
1. 更新主题色为prism
2. 优化搜索布局，支持了歌曲别名和定数等级的搜索
3. 增加了歌曲别名、拟合定数的显示
4. 增加了曲目列表右侧的快速滚动条
5. 增加了账号切换功能
6. 谱面note分布改为图表显示

## 本地构建

使用 JDK 17 和 Android SDK 34，在仓库根目录执行以下命令。

Windows PowerShell

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

macOS 或 Linux

```bash
sh ./gradlew :app:assembleDebug :app:testDebugUnitTest
```

调试 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。好友功能使用 Cloudflare Worker 和 D1，独立部署说明见 [好友服务 README](friend-relay-worker/README.md)。

## 曲名读音数据
曲名语音朗读的读音数据保存在 [reading/jackdata_reading.json](reading/jackdata_reading.json)，每条记录包含 `title`、`reading` 和 `reviewed_by`（`AI` / `Human` 审核标记），读音生成与复核规则见 [reading/maimai_reading_rules.md](reading/maimai_reading_rules.md)。如发现读音错误或缺失，欢迎通过 Issue 或 Pull Request 反馈补充。

## 感谢
感谢[Diving-Fish](https://github.com/Diving-Fish/maimaidx-prober)提供的谱面数据

感谢[maimaiDX](https://github.com/Yuri-YuzuChaN/maimaiDX)提供的别名库

传分功能实现方式来自[bakapiano](https://github.com/bakapiano/maimaidx-prober-updater-android)

## 许可证
本项目基于 Apache License 2.0 开源许可证发布。您可以在遵守许可证条款的前提下自由使用、修改和分发本软件。
