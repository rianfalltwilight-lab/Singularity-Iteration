# PROJECT ARGENT：银白工业重做（已封存，未完成）

2027-01-01 应用户要求停下封存。本分支从 0.1.11.455（`1a585cb4a`）切出，**没有合进主线，也不能直接发布**。

## 美术方向的结论

| 方案 | 结果 |
| --- | --- |
| 搪瓷银白方盒（本分支里 64 台机器现在的样子） | 用户否定：太素，搪瓷色不好看，状态小点和黄色铭牌多余 |
| 三种银白方盒：拉丝素面、压筋面板、功能侧面（[对比图](silver-casings-rejected.png)） | 用户否定：“不太对，你先看看分子重组仪的美术风格” |
| 瓷白体块，照分子重组仪的造型和色值（[五台样机](porcelain-volumes.png)） | 已给用户看，用户没有表态就决定先停 |

重新开工时从第三种接着谈，不要回到前两种。

## 分支里有什么

- `tools/argent/`：机器外观的生成脚本。`build.py` 生成模型和贴图（`--check` 只核对），`designs/` 是 64 台机器的设计，`show.py`、`motion.py` 做离线预览，`RigLab.java` 预览动作。
- `tools/argent/drafts/`：样机脚本。`porcelain.py <输出.png>` 画瓷白体块样机；`look.py`、`shot.py` 画三种被否定的银白方盒。
- `src/main/java/.../common/client/machine/`：新的机器动画框架。`rig/` 是动作曲线和零件，`MachineModel` 是模型加载器，`MachineStage` 是渲染器，`MachineAir` 负责烟气，`ClientVitals` 读取机器的真实负载。
- `src/main/resources/assets/mio_icif/`：64 台机器的新模型、贴图和方块状态，外壳还是被否定的搪瓷版。

瓷白体块样机只存在于脚本和图片里，没有做成游戏里的模型。

## 验证情况

- 主模组能编译（`compileJava`）；`tools/argent/build.py --check` 通过，64 台、293 个文件与脚本一致。
- 画面只在离线预览里看过，没有进过游戏。GameTest 没有跑，完整的 `check` 在这个状态下也没有跑。

## 没做完的

- 约 130 台机器还没有设计。
- 设置项 `machine_motion` 缺四种语言的文本。
- 风力、水力发电机等没有运行状态的方块还不会动；聚变控制器、采矿机等自带渲染器的机器还没有接入。
- 新框架没有单元测试；没有做性能基准。
- 旧的状态灯资源 `models/block/status/lamp_*.json` 还没有清理。
- 打粉机和电炉样机的顶面有虚线接缝；五台样机的线缆连接、碰撞和遮挡形状都没有做。
- 版本号和 `CHANGELOG.md` 没有动。
