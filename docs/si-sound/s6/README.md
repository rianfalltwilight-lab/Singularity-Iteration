# SI Sound Library · S6 工具、建筑与交互

基线 0.1.11.449（7a599fcd）。120 条原创程序合成干声，覆盖 64 个事件，含 10 条 30 秒的循环与 110 条单次声音。文件为 48 kHz 单声道 Ogg Vorbis。分支只含素材与接入资料，未改 Java、原版声音或运行时事件表。

## 文件与顺序

[清单](manifest.tsv) 中 asset 补 .ogg 后相对于 src/main/resources/assets/mio_icif/sounds。先取文件，再合并 [事件片段](sounds.fragment.json) 与 [中文增量字幕](zh_cn.fragment.json)。事件片段按键覆盖，其中 4 个为旧键，其余 60 个待接入。28 个事件各有三个变体，每次选一个。避免把已有第一条重复追加。独立客户端资源包对旧键设置了 replace=true。

- machine.demolish 对应扳手拆机与外部扳手拆卸，cable.break 对应导线烧断，machine.metal_former.switch 对应两种金属成型机模式切换。三组各三条，449 已有调用。
- machine.work 为原路径短声，CoreSounds 中有注册，未查到主线直接调用。不要用于代替持续运转。
- 60 个新事件共 110 条声音，资源包提供定义，项目接入时再绑定播放条件。不要全局替换 Minecraft 原版声音。各交互以实际成功为准，避免服务端广播与客户端预测双响。

## 对照 449 的接入位置

| 操作 | 对照位置和建议 |
| --- | --- |
| 手钻 | AbstractDrill.mineBlock 和 mineArea 反映成功采掘。按实际持续使用状态维护一条主轴和一条接触声，避免范围挖掘逐格重复。铁、钻石、铱用 tool.drill.iron、diamond、iridium，按 DrilledRock 的 STONE、SOIL、DEEP、ORE 顺序对应 stone、soil、deep、ore。不要按清单行号推断枚举顺序。 |
| 链锯 | mio_icif_iron_chainsaw 的伐木模式与 mineBlock。空转保留 idle，接触时加入 cut 或 leaves，离开材料先退出接触层。 |
| 扳手 | mio_icif_wrench:319 和 mio_icif_wrench_elc:302 的 ITEM_FRAME_ROTATE_ITEM 分别对应 tool.wrench.turn 和 power。拆卸继续由原事件处理。 |
| 线缆、泡沫 | mio_icif_block_wire:667 剥线对应 cable.strip，705 覆盖湿泡沫对应 build.foam.apply，389 硬化对应 build.foam.harden。包覆绝缘层和建筑泡沫分开。AbstractWireBlockEntity:160 是烧断，正常拔线另用 cable.disconnect。 |
| 建筑与材料 | mio_icif_block_scaffold:428 目前选木材或石材的放置声，按实际材质选用。机壳、强化石、工业玻璃、格栅与检修舱门按模组方块选用。若已有原版放置反馈，注意去重。 |
| 流体与管路 | mio_icif_cell 现有桶声可按灌入、普通排出、高温排出区分。管道接入和拆开只在连接变化时触发。 |
| 检修、储物 | service、storage 下的动作可对应电池、升级模块、检修面板、保险件和箱体。未确认独立交互的声音保留作备选。 |
| 耳罩 | Acoustics:252 通过 isWorn 控制工业混音静音。只在佩戴状态改变时播放 earmuffs.on 或 off，放在静音的工业声道以外。保留手边工具声。 |

## 验证范围

使用 449 的 Studio.load 与 SampleAnalysis 逐条检查，10 条循环各检出 40 个跳转点。最高循环尖锐度 0.0638，单次 0.0691。短于 400 ms 的瞬态在测量综合响度时使用补静音窗口，交付音频保留原长度。整库最高真峰值 −5.9 dBTP。

车间检修、手持工具和材料对比为离线编排，车间底声来自 S4.5 的离线混音。耳罩演示只衰减工厂声。浏览器已检查文件解码与交互。实际客户端触发、连续采掘、多人同步和耳罩切换仍待接入验证。
