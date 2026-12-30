# ICE RLCraft Optimizer + ICE Performance Recorder

> **[ICE 1.4.5 · 按模组开关补丁](docs/ICE-1.4.5-RELEASE-NOTES.md)** · 2026-12-30 · Build `1.4.5-20261230` · [历史版本 / Releases](https://github.com/5Mr-Liu/iceoptimizer/releases)

从 1.4.3 可以直接升级。现在可以按模组关闭 ICE 补丁，也可以只关闭一项优化。本版还修复了寄生虫寻找光源时可能导致专服崩溃的问题。感谢 Nischhelm 的反馈！<br>
You can upgrade directly from 1.4.3. ICE 1.4.5 lets you turn off patches for a whole mod or a single optimization. It also fixes a dedicated server crash that could happen when parasites searched for light sources. Thanks to Nischhelm for reporting it!

ICE 检测到 **Voxtavium** 自带寄生虫模型合批功能时，会把这部分绘制交给它，自动停用 ICE 的寄生虫静态网格优化（`srp-static-mesh`）。**CeleritasUnofficial 2.5.0-dev** 没有这项合批功能，ICE 会沿用你的 `srpStaticMesh` 设置。<br>
When ICE detects **Voxtavium**'s built-in batching for Scape and Run: Parasites (SRP) models, it leaves batching to Voxtavium and skips its own `srp-static-mesh` optimization. **CeleritasUnofficial 2.5.0-dev** lacks that feature, so ICE follows your `srpStaticMesh` setting.

本版包含 [1.4.1 的区块保存修复](docs/ICE-1.4.1-RELEASE-NOTES.md)，保留了与 Worldgen Mixins 1.0.5 的兼容性日志和连续保存失败告警。<br>
This version includes the [1.4.1 chunk save fix](docs/ICE-1.4.1-RELEASE-NOTES.md) for Worldgen Mixins 1.0.5, along with the compatibility log entry and warnings for repeated save failures.

变更与验证记录：[1.20.3 发布说明](docs/ICE-1.20.3-RELEASE-NOTES.md)、[精简候选记录](docs/ICE-SLIM-PLAYTEST-20261107.md)、[功能与卡顿审查](docs/ICE-1.20.1-TO-LOCAL-AUDIT-20261107.md)、[1.20.2 发布说明](docs/ICE-1.20.2-RELEASE-NOTES.txt)。历史实验记录中的功能不一定在当前版本启用。

> [!IMPORTANT]
> **兼容范围 / Compatibility scope**<br>
> ICE 1.4.5 面向 RLCraft Dregora 和 Dregora Parasited（得雷演化）。从 1.0.5 起不再支持原版 RLCraft，原版玩家请使用 1.0.4 或更早版本。<br>
> ICE 1.4.5 targets RLCraft Dregora and Dregora Parasited. Support for classic RLCraft ended with 1.0.4. Use 1.0.4 or earlier for that pack.

标准环境为 Minecraft 1.12.2、Forge 14.23.5.2860 和 Java 8。外部渲染器可能需要其他 Java 版本和启动方式。<br>
The standard setup uses Minecraft 1.12.2, Forge 14.23.5.2860 and Java 8. External renderers may have different Java and launcher requirements.

## 项目组成 / Packages

| 文件 / Package | 用途 / Purpose |
| --- | --- |
| `ice-rlcraft-optimizer-*.jar` | 优化器，已包含启动补丁 / Optimizer including startup transformers |
| `ice-rlcraft-profiler-*.jar` | 性能记录、命令、报告和精确探针 / Profiling, commands, reports, and precise probes |
| `ice-rlcraft-optimizer-bundle-*.zip` | 一个优化器 JAR 和安装说明，先解压 / One optimizer JAR and installation instructions; extract before use |

Optimizer 和 Profiler 可以独立安装，各只需一个 JAR。自 1.0.12 起不再安装 Profiler Core 文件。<br>
Optimizer and Profiler can be installed independently, each with one JAR. Starting with 1.0.12, no separate Profiler Core is installed.

## 安装 / Installation

1. 退出游戏，停止服务端，备份存档和配置。<br>Close the game, stop the server and back up your worlds and settings.
2. 将旧版 ICE Optimizer 和旧的独立 Core 包移出 `mods`。可以保留 `config/ice-optimizer.cfg`。<br>Move older ICE Optimizer JARs and any separate Optimizer Core out of `mods`. Keep your existing `config/ice-optimizer.cfg`.
3. 把 `ice-rlcraft-optimizer-1.4.5.jar` 放进 `mods`。如果使用 `ice-rlcraft-optimizer-bundle-1.4.5.zip`，先解压，只安装其中的 JAR。<br>Put `ice-rlcraft-optimizer-1.4.5.jar` in `mods`. If you use the bundle ZIP, extract it first and install only the JAR.
4. 联机时，所有客户端和服务端都要安装 ICE Optimizer 1.4.5。外部地形渲染器只装在客户端。<br>For multiplayer, install ICE Optimizer 1.4.5 on every client and the server. Install external terrain renderers on clients only.

安装包只含 Optimizer，Profiler 可选。ICE 已内置用到的两个 [ASMUtil 方法](THIRD_PARTY_NOTICES.md)，无需额外安装。自行构建时从 `build/libs` 取安装文件。<br>
The package contains the optimizer only. The profiler is optional. ICE includes the two [ASMUtil methods](THIRD_PARTY_NOTICES.md) it uses, so there’s nothing extra to install. For local builds, install from `build/libs`.

### 按模组开关补丁 / Patch switches by mod

打开 `config/ice-optimizer.cfg`，在原有的 `general.settings` 下修改对应行。**改完请重启游戏或服务端。** 如果旧配置里还没有这个选项，可以在同一节添加一行。<br>
Edit the existing `general.settings` section of `config/ice-optimizer.cfg`. Add a line there if your older config lacks the option. **Restart the game or server after editing.**

| 想关闭的内容 / What to turn off | 设置 / Settings |
| --- | --- |
| ICE 的全部寄生虫补丁 / All ICE patches for SRP | `B:srpPatches=false` |
| 仅 ICE 的寻光优化 / Only ICE’s light search optimization | `B:srpPatches=true`<br>`B:srpLightSearch=false` |

关闭整个 SRP 分组后，ICE 不会向 SRP、SRPMixins 或相关原版类注入任何 SRP 补丁，`postApply` 阶段也会跳过。整合包的 `Target Blocks` 设置保持不变。启动日志中可搜索 `ICE srpPatches=false` 确认。<br>
With the SRP group off, ICE skips all SRP patches in SRP, SRPMixins and vanilla classes, including those applied during `postApply`. Your pack’s `Target Blocks` setting stays the same. Search the startup log for `ICE srpPatches=false` to confirm.

所有分组默认开启。关闭某组会跳过该组的补丁，重新开启时仍按各单项开关执行。<br>
All groups default to on. Turning a group off skips its patches. Turn it back on to use your individual settings again.

| 分组 / Group | 开关 / Switch |
| --- | --- |
| SRP 和 SRPMixins / SRP and SRPMixins | `srpPatches` |
| Lycanites Mobs | `lycanitesPatches` |
| Open Terrain Generator | `otgPatches` |
| Mo’ Bends | `moBendsPatches` |
| Ice and Fire | `iceAndFirePatches` |
| Xaero | `xaeroPatches` |
| Better Foliage | `betterFoliagePatches` |
| Recurrent Complex | `recurrentPatches` |
| OptiFine | `optifinePatches` |
| Fancy Block Particles | `fbpPatches` |
| 原版区块、实体、NBT、存档及 ICE 地形渲染 / Vanilla chunks, entities, NBT, saves and ICE terrain rendering | `vanillaPatches` |

### 地形渲染器 / Terrain renderers

**外部渲染器只选一个。** ICE 会在启动日志中列出检测到的渲染器，发现重复安装时给出警告。ICE 不改写你的渲染设置。移除外部渲染器后重启游戏，ICE 就会按原配置运行。<br>
**Choose at most one external renderer.** ICE lists the renderers it detects in the startup log and warns you if it finds more than one. Your settings stay intact. Remove the external renderer and restart the game to use your original setup again.

使用 Voxtavium 或 Celeritas 时，ICE 会让出地形渲染，跳过 Lycanites OBJ 显示列表补丁和原版纹理上传中的参数检查。FoamFix 的 PBO 上传优化、寄生虫姿态缓存、Rustic 格栅缓存和 OTG 仍按原配置运行。按 F6 恢复优化时，启动时跳过的补丁仍保持关闭。<br>
With Voxtavium or Celeritas, ICE leaves terrain rendering to the external renderer and skips its Lycanites OBJ display list patch and vanilla texture parameter checks. FoamFix PBO uploads, SRP pose caching, Rustic lattice caching and OTG keep their existing settings. Resuming with F6 leaves the skipped patches off.

检测到 ThalliumFixes 存档补丁后，ICE 会让出自动保存分片和区块压缩队列，保留计划刻修复和保存失败告警。<br>
When ICE detects the ThalliumFixes save patches, it leaves autosaves and the chunk write queue to ThalliumFixes. The scheduled tick fix and save warnings stay active.

| 选择 / Choice | 安装提示 / Setup |
| --- | --- |
| ICE | 标准整合包保留 RenderLib。使用 OptiFine 时关闭 Smart Animations、Fast Render 和 Render Regions。<br>Keep RenderLib in the standard pack. With OptiFine, turn off Smart Animations, Fast Render and Render Regions. |
| Nothirium | ICE 继续让出地形渲染，保留原有雾效适配。<br>ICE leaves terrain rendering to Nothirium and keeps its existing fog support. |
| Celeritas | 使用适用于 Forge 1.12.2 的版本。得雷演化中的 CeleritasUnofficial 2.5.0-dev 还需[额外的兼容调整](docs/ICE-1.4.3-RELEASE-NOTES.md)。<br>Use the Forge 1.12.2 build. CeleritasUnofficial 2.5.0-dev required extra compatibility changes in Dregora Parasited. |
| Voxtavium | 建议在整合包副本中按 [Voxtavium 安装说明](https://www.curseforge.com/minecraft/mc-mods/voxtavium) 配置 Java 和 Thallium Relauncher，移出 OptiFine、Entity Culling 和 Particle Culling。<br>Use a copy of the pack. Follow [Voxtavium's setup guide](https://www.curseforge.com/minecraft/mc-mods/voxtavium) for Java and Thallium Relauncher. Remove OptiFine, Entity Culling and Particle Culling. |

ICE 自有地形渲染器优先使用 OpenGL 4.3，最低要求 OpenGL 2.1。旧的 `nativeTerrainOpenGl21` 选项不再生效。光影包有各自的硬件要求，Android/gl4es 仍需实机验证。详见 [OpenGL 兼容说明](docs/OPENGL-21-COMPATIBILITY.md)。<br>
ICE's terrain renderer uses OpenGL 4.3 when available and requires at least OpenGL 2.1. The old `nativeTerrainOpenGl21` setting is ignored. Shader packs have their own hardware requirements. Android/gl4es still needs device testing. See [OpenGL compatibility](docs/OPENGL-21-COMPATIBILITY.md).

## 主要能力 / Key Features

- **自有地形 / Native terrain** — 常驻网格、有序索引和批量间接绘制，分摊区块重建/上传工作。<br>Resident geometry, ordered indices, indirect draws and scheduled chunk rebuilding/uploads.
- **CPU 与世界生成 / CPU and world generation** — 有界工作队列、确定性缓存、OTG/BO3/BO4 解析优化及 NBT 压缩。<br>Bounded work queues, deterministic caches, OTG/BO3/BO4 parsing improvements, and NBT compression.
- **模组适配 / Mod adapters** — 按真实类结构认证 RLCraft 常见模组；单个目标不兼容时只回退该目标。<br>Structural certification for common RLCraft mods; an incompatible target falls back independently.
- **性能取证 / Profiling** — 自动捕获卡顿、帧/Tick/JVM 指标、精确探针、根因聚类和离线 HTML 报告。<br>Automatic hitch capture, frame/tick/JVM metrics, precise probes, root-cause clustering, and offline HTML reports.
- **内容保留 / Content preservation** — 不通过删除内容、降低画质、跳过 Tick 或异步修改世界取得提升。<br>No content removal, quality reduction, skipped ticks or asynchronous world mutation is used to obtain gains.

## 1.20.3 历史记录 / 1.20.3 History

- 用户已实机测试精简候选并确认效果，1.20.3 保留其运行逻辑；没有新增功能或新的整局 FPS 测量。
- GL43 重建复用旧区间；Trinkets 缓存/差量及 Capability NBT 结果比较不接入生产路径，旧配置不会重新启用撤下的 Trinkets 功能。保留原装备 NBT 和已知 Capability 状态比较。
- 相对远程 1.20.2 纳入 OpenGL 2.1 兼容、多重纹理支持，以及局部 NBT、索引和命令上传优化。
- 保留双截棍物品动画、世界切换、透明排序、光影兼容及空 VBO 修复。其他设备的接口注入失败仍需对应启动日志，不在已确认修复范围。
- F6 切换会重建地形，约 2ms 的上传时间片不保证单帧耗时上限；不同显卡、驱动、光影及 Android/gl4es 仍需实测。

The user approved the slim candidate after playtesting. This version preserves that behavior; it does not include a new FPS benchmark. F6 rebuilds terrain during switching, and upload slices do not guarantee a frame-time ceiling.

## 使用 / Usage

配置文件 / Configuration:

- `config/ice-optimizer.cfg`
- `config/ice-profiler.cfg`

1.20.2 新增 OptiFine 兼容：关闭“地形动画”时，仍更新 `items/`、`item/` 路径下的武器及物品贴图动画，地形贴图遵循原设置。这是启动兼容补丁，不随 F6 暂停；尚未进行具体武器的实机验证，范围见 [物品动画修复记录](docs/ICE-1.20.1-OPTIFINE-ITEM-ANIMATIONS.txt)。

默认情况下，ICE 不会联网补全缺少纹理的玩家头颅资料：方块、物品栏/JEI、快捷栏、手持/掉落及佩戴头颅均在进入 `SkinManager`/CustomSkinLoader 前应用同一策略；已有 `textures` 数据照常渲染，不完整资料直接使用默认皮肤。将 `settings.allowIncompletePlayerSkullProfileLookup=true` 可恢复资料解析，再由 `settings.skullProfileAsync` 选择有界异步或原版同步模式；更改后需要重启客户端。<br>
By default, ICE does not resolve incomplete player-skull profiles online: placed, inventory/JEI, hotbar, held/dropped, and worn heads all apply the same policy before entering `SkinManager`/CustomSkinLoader; existing `textures` data still renders, while incomplete profiles use the default skin. Set `settings.allowIncompletePlayerSkullProfileLookup=true` to permit resolution, then use `settings.skullProfileAsync` to choose bounded asynchronous or vanilla synchronous lookup; restart the client after changing it.

只安装 Optimizer 时，原版 F3 右侧显示简要状态；可通过 `display.showF3Summary=false` 关闭。<br>
With Optimizer only, a compact status appears on the vanilla F3 screen; disable it with `display.showF3Summary=false`.

`F6` 暂停或恢复可即时切换的 ICE 优化，F3 显示 `PAUSED` 表示已暂停。可在“选项 → 控制 → ICE 优化”中改键。使用 ICE 自有地形时，切换后请等地形重建完成。使用外部渲染器时，F6 不会让 ICE 接管地形。暂停仅本次运行有效，启动补丁和已有缓存仍保留。单人集成服一同切换，远程服务器不受影响。<br>
`F6` pauses or resumes ICE's runtime optimizations. F3 shows `PAUSED` while paused. Rebind the key under Options → Controls → ICE Optimizer. With ICE's renderer, wait for terrain to rebuild after toggling. With an external renderer, F6 leaves terrain rendering alone. Pausing lasts for this session and keeps startup patches and existing caches in place. It also affects the integrated server in single-player. Remote servers are unaffected.

Profiler 快捷键 / Profiler hotkeys:

- `F8`：标记一次事件 / mark an event
- `F9`：开始或停止手动录制 / start or stop manual recording
- `F10`：打开 Dashboard / open the dashboard

常用命令 / Common commands:

```text
/iceprofiler status
/iceprofiler start [note]
/iceprofiler stop
/iceprofiler export
/iceprofiler compare <sessionA> <sessionB>
/iceprofiler deep <on|off>
```

客户端命令使用 `/iceprofilerclient`，别名为 `/iceclient` 和 `/icec`。<br>
Client-side commands use `/iceprofilerclient`, with aliases `/iceclient` and `/icec`.

报告目录 / Report directory:

```text
ice-profiler/sessions/<session-id>/
```

每个 Session 包含摘要、时间线、卡顿聚类、探针、折叠栈、HTML 报告和导出 ZIP。默认不记录玩家名、世界种子或精确坐标。<br>
Each session contains a summary, timeline, hitch clusters, probes, folded stacks, an HTML report, and an export ZIP. Player names, world seeds, and exact coordinates are not recorded by default.

1.0.16 同装时自动记录 F6 切换事件；时间线新增 `optimizer_runtime_state`（`1` 开启、`0` 暂停、`2` 本采样区间发生切换、`-1` 无状态来源）。FPS 按实际采样时间计算，同时保存 `frame_count` 和 `sample_interval_ns`；详细二进制格式升级为 ICECAP v5。状态记录只订阅切换事件，不参与优化启用判断。<br>
When installed together, 1.0.16 records F6 state changes and labels timeline intervals (1 unpaused, 0 paused, 2 changed within the interval, -1 unavailable). This describes the runtime switch, not each module's active coverage. FPS is normalized by elapsed sample time, with raw frame counts and nanosecond intervals retained. Binary captures use ICECAP v5. Recording observes switch events and never controls optimization admission.

## 构建与验证 / Build and Verification

需要 Java 8。<br>
Java 8 is required.

```powershell
.\gradlew.bat clean build optimizerBundleZip --no-daemon
```

1.20.3 发布使用 `build optimizerBundleZip verifyArtifactStartup`，覆盖常规回归、最终制品启动检查、版本元数据和包隔离。具体统计、源码提交和 SHA256 见 Release 的 `BUILD-INFO.txt`、`SHA256SUMS.txt` 及源码/构建证据包。用户已实测精简候选，此次打包不重新进行游戏内 FPS 测量。<br>
The 1.20.3 release runs the regular and final-artifact startup suites, metadata checks and package isolation checks. See the release build evidence for counts, source commit and hashes. User playtesting covers the slim candidate; packaging does not include a new in-game FPS benchmark.

项目目录、发布产物与历史归档的组织方式见 [目录说明](docs/PROJECT-LAYOUT.txt)。历史实验结论和被否定的方案保留在 `docs/`，继续开发前应先阅读对应工作记录。

## 文档 / Documentation

- [1.4.5 发布说明 / Release notes](docs/ICE-1.4.5-RELEASE-NOTES.md)
- [1.4.4 本地记录，未单独发布 / Local build, included in 1.4.5](docs/ICE-1.4.4-RELEASE-NOTES.md)
- [1.4.3 发布说明 / Release notes](docs/ICE-1.4.3-RELEASE-NOTES.md)
- [1.4.2 发布说明 / Release notes](docs/ICE-1.4.2-RELEASE-NOTES.md)
- [1.4.1 发布说明 / Release notes](docs/ICE-1.4.1-RELEASE-NOTES.md)
- [1.4 发布说明 / Release notes](docs/ICE-1.4-RELEASE-NOTES.md)
- [1.3 发布说明 / Release notes](docs/ICE-1.3-RELEASE-NOTES.md)
- [1.20.5 发布说明 / Release notes](docs/ICE-1.20.5-RELEASE-NOTES.md)
- [1.20.4 发布说明 / Release notes](docs/ICE-1.20.4-RELEASE-NOTES.md)
- [1.20.3 发布说明 / Release notes](docs/ICE-1.20.3-RELEASE-NOTES.md)
- [1.20.2 发布说明 / Release notes](docs/ICE-1.20.2-RELEASE-NOTES.txt)
- [1.20.1 发布说明 / Release notes](docs/ICE-1.20.1-RELEASE-NOTES.txt)
- [透明面排序修复 / Translucent sort fix](docs/ICE-1.20-TRANSPARENT-SORT-FIX.txt)
- [项目目录与归档 / Project layout](docs/PROJECT-LAYOUT.txt)
- [1.0.13 发布说明 / Release notes](docs/ICE-1.0.13-RELEASE-NOTES.md)

- [1.0.13 探索场景性能修复与验证 / Exploration performance fixes](docs/ICE-1.0.13-LIVE-PERFORMANCE-FIXES.md)
- [1.0.12 实际游玩性能分析 / Live performance audit](docs/ICE-1.0.12-LIVE-PERFORMANCE-AUDIT.md)

- [1.0.12 Profiler 单 JAR 构建与验证 / Profiler single JAR build and validation](docs/ICE-1.0.12-PROFILER-SINGLE-JAR-BUILD.md)
- [1.0.11 渲染提交优化与验证 / Render submission fixes and validation](docs/ICE-1.0.11-FPS-RENDER-BUILD.md)
- [1.0.10 现场卡顿优化与验证 / Live hitch fixes and validation](docs/ICE-1.0.10-LIVE-HITCH-BUILD.md)
- [1.0.9 模型提交优化与验证 / Model submission and validation](docs/ICE-1.0.9-MODEL-SUBMISSION-BUILD.md)
- [1.0.8 重构与验证 / Refactor and validation](docs/ICE-1.0.8-REFACTOR-BUILD.md)
- [单 JAR 构建与升级 / Single JAR build and upgrade](docs/ICE-SINGLE-JAR-BUILD.md)
- [分阶段结构调整方案 / Refactoring plan](docs/ICE-SINGLE-JAR-REFACTOR-PLAN.md)
- [1.0.7 构建说明 / Build notes](docs/ICE-1.0.7-RELEASE-NOTES.md)
- [渲染器测试包及接入范围 / Renderer test build and coverage](docs/ICE-1.0.7-RENDERER-TEST-BUILD.md)
- [实体渲染开销精简 / Entity render cleanup](docs/ICE-ENTITY-RENDER-CLEANUP.md)
- [1.0.6 发布说明 / Release notes](docs/ICE-1.0.6-RELEASE-NOTES.md)
- [1.0.5 发布说明 / Previous release notes](docs/ICE-1.0.5-RELEASE-NOTES.md)
- [ICE 2.0 架构方案 / Architecture plan](docs/ICE-2.0-ARCHITECTURE-PLAN.md)
- [当前架构 / Current architecture](docs/ARCHITECTURE.md)
- [版本历史 / Changelog](CHANGELOG.md)

## 许可证 / License

见 [LICENSE](LICENSE)。<br>
See [LICENSE](LICENSE).
