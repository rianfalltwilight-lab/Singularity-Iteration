# SI Sound Library · S4.5 工业声学补完

基于 0.1.11.449（7a599fcd）。本分支只交付音频与接入资料，未改 Java、运行时事件表或设备配置。全部 115 条见 [音频清单](manifest.tsv)，asset 相对于 src/main/resources/assets/mio_icif/sounds，补上 .ogg 即可。所有音源均为 48 kHz 单声道 Ogg Vorbis。

| 来源 | 循环 | 单次 | 用途 |
| --- | ---: | ---: | --- |
| 449 原路径 | 32 | 3 | 更新主循环、简化播放、成型加工、粉碎材质、旧堵料、手摇与完成声 |
| S4.5 新增 | 23 | 7 | 9 组设备双层、钻机动力和 4 种地层、三种堵料与四种机构动作 |
| S1 / S2 原有路径 | 21 | 29 | 短循环重构与偏尖动作修订，保留作备选 |

## 推荐接入顺序

为复现联合试听，直接以 449 为底，按 [试听用文件来源及哈希](preview.tsv) 从对应分支取 149 条音频，路径相对于 assets/mio_icif。S4.5 的同名文件优先。其他 51 条本批素材未被该方案选用，无需打入游戏。

- [试听事件](preview.sounds.json) 为相对 449 的新增事件，合并到 sounds.json。保留 449 原有条目。
- [试听设备](preview.kinds.json) 提供 48 个完整 kind 定义。可作为独立资源 acoustics/si_s45.json 加载，或按名称覆盖 machines.json 的 kinds 对应项。保留原 blocks、silent 及其他设备。只采用一种方式。
- [试听字幕](preview.zh_cn.json) 合入 lang/zh_cn.json，含冷凝器旧字幕修正。
- 已自行集成前批时，可改用 [本批事件](sounds.fragment.json)、[本批设备字段](machines.fragment.json) 和 [本批字幕](zh_cn.fragment.json)。设备字段按设备合并，不能直接作为完整定义加载。依赖 S3 的 machine.start.contactor、machine.stop.power_small 和 machine.stop.power_large。不要重复叠加两套方案。

## 声音与状态

钻杆底层持续运转，按 DrilledRock 的 STONE、SOIL、DEEP、ORE 顺序选择负载层。钻油设备保留单独的通用回退。提取机、回收机、洗矿机、锯、电炉、感应炉、高炉、水泵和精炼塔各两层。泵与精炼塔两层暂由 run 驱动，空化与重新引液仍需额外信号。

原来共用 workshop.jam 的 12 组设备改用 stop.jam 三个随机文件。正常停机、堵料、断电和重新启动分别使用现有状态，启动使用短促的机构动作。当前重新启动与首次启动共用 start，堵料与输出满也未进一步拆分。简化模式仅保留主循环。打粉机保持原有独立动作。

## 验证

449 的 Audition 在隔离目录加载 S1–S4.5。原始 recordings 表中 88 项有 56 项标记，联合配置中 168 项均无标记。两次检查的事件集合不同。Studio.load 另查本批全部音源，包括多文件变体与未绑定项。76 条循环各检出 40 个跳转点。循环最长 36 秒，单次动作均为 0.3–2 秒。清单的 cycle_s 是分析器估计值，纹理类声音未必具有真实周期。

六段离线双耳试听覆盖清晨开机、矿物加工、钻探换层、正常停机与堵料断电、深夜停机、观察室门窗变化。场景使用预设状态，尚未在客户端验证资源重载、多人同步与长时间听感。
