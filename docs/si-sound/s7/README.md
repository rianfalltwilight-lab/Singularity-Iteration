# SI Sound Library · S7 界面、终端与品牌声音

基线 0.1.11.449（7a599fcd）。100 条原创程序合成音效，76 个事件，单声道 48 kHz Ogg Vorbis。全部为单次播放。分支包含音频和接入资料，未改 Java、运行时事件表或 S5 的指挥轮盘与全息声源。

## 资源

[完整清单](manifest.tsv) 中 asset 加 .ogg 后相对于 src/main/resources/assets/mio_icif/sounds。将 [声音片段](sounds.fragment.json) 按事件名合并到 sounds.json，覆盖已有的三个键，保留其他内容。将 [简中片段](zh_cn.fragment.json) 并入 lang/zh_cn.json。新增的 73 个事件需按需绑定，避免多个反馈同时覆盖同一次操作。

12 个高频事件各有三个变体，其余 64 个事件各一条。449 试听资源包对 ui.click、ui.toggle 和 terminal.ambient 使用 replace=true，共 9 个文件可以由已有调用播放。另有 91 个文件供新动作使用。只取同路径 OGG 会漏掉变体。

## 接入建议

- SiButton、ShellUi、EnergyTerminalScreen、LaserTowerScreen 和部分装甲界面已调用 ui.click 或 ui.toggle。开关还用于世界内能源终端和飞行提示，因此通用音色保持中性。不要全局替换 Minecraft 的 UI_BUTTON_CLICK。
- EnergyTerminalClient.tick 当前在终端激活、玩家距离不超过 12 格时，每 40 游戏刻播放一次 terminal.ambient，播放参数为音量 0.25、音高 1。三个文件各 2 秒。不要再叠加一个常驻循环。低 TPS 或切换设备时需听测间隔。
- ui.slider 仅用于跨过有效刻度，拖动时可参考试听台的 64 ms 限频。ui.confirm、ui.reject 等明确操作结果应优先于普通点击。模式选择界面 mio_icif_gui_pattern_storage 仍调用原版按钮声，建议在现有调用点选择对应事件。
- 终端接入、网络状态、模式写入、数据传输、蓝图与交易事件按真实结果选用，避免界面刷新时重复提示。登录和退出用作终端会话反馈，不要求新增账号系统。告警只在状态转换时播放。
- progress 后缀对应主线 13 个实际进度文件名，标题来自主线 zh_cn。建议只对本地玩家新达成的目标触发。避免在同步已有进度时补播，注意与原版进度提示、挑战提示音去重。
- 品牌声音由短促的硬质接触、向中心收拢的电磁质感、低沉的机械归位组成。micro 适合小型标识反馈，standard 用于主入口，full 用于首次展示，return 用于归档，discovery 用于少数重大突破。避免与终端启动及专属进度声连续叠放。

## 验证

沿用 449 的 Studio.load、SampleAnalysis 逐条解码。整库最高尖锐度 0.0829，最高真峰值 −7.6 dBTP。短声测量响度时在末端补静音，未写入实际文件。核对了 13 个进度 ID、已有事件路径与资源包的文件引用。终端三个变体按 2 秒间隔混排，检查了九种相邻组合。

离线试听含品牌、终端、进度、连续操作四段混音。浏览器模拟台不代表实机音量或服务端调度，实际客户端资源重载、低 TPS、多终端共处及密集操作仍待听测。
