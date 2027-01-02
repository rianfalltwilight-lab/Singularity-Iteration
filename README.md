# 奇点迭代：擎天计划（ATLAS）

`si_atlas`，奇点迭代的独立附属，NeoForge 21.1.218 / Minecraft 1.21.1 / Java 21。用 16 种整格的工业方块搭出大型设施；设施成型后可以展开、运转，停机后变回原来的方块。

**还没有在 Minecraft 里运行过。** 现在到哪一步，见 [docs/STATUS.md](docs/STATUS.md)。

## 需要什么

- 本体 `mio_icif` 0.1.11.479 或更高。
- 0.1.11.482 起的晶格视界是可选的：有就接上，没有也能用。

## 构建

需要把本体的 core JAR 放进 `libs/`：`singularity-iteration-core-0.1.11.479.jar`（已在仓库里）和 `singularity-iteration-core-0.1.11.487.jar`（要自己从本体构建后放入）。

```bash
./gradlew --offline build
```

产物在 `build/libs/`。构建会跑全部离线测试，不会启动游戏。

## 目录

| 位置 | 内容 |
| --- | --- |
| `src/engine` | 图纸、几何、动作、运行模型、施工、配方规划。纯 Java，看不见游戏 |
| `src/main` | 模组：方块、核心、端口、渲染、界面、网络 |
| `src/lattice` | 晶格视界接入，本体没有时不加载 |
| `src/lab`、`lab/` | 离线实验室：用同一套几何、贴图和运行模型拍图片与影片，不会打进 JAR |
| `audit/` | 从外面检查本体能量账目和结构勘察的程序：`sh audit/run.sh` |
| `tools/` | 生成贴图、方块状态、配方、标签、战利品表和四种语言 |

改了 `tools/` 里的内容后重新生成：

```bash
SI_SOURCE=/path/to/Singularity-Iteration python3 tools/data.py
```
