# ICE RLCraft Optimizer 1.4.2

2026-12-29 · Minecraft 1.12.2 · Forge 14.23.5.2860

## 这次改了什么

安装 Voxtavium 或 Celeritas 后，ICE 在启动时自动关闭自己的地形渲染器和旧混合渲染层。同时跳过原版区块任务调度、透明面排序和顶点缓冲上传补丁。Rustic 格栅缓存和 OTG 继续按原配置运行。

得雷演化的 Thallium 可选包还带有 ThalliumFixes。它与旧版 ICE 会同时修改自动保存入口和区块写入队列，导致启动失败。1.4.2 检测到对应的 ThalliumFixes 存档补丁后会跳过 ICE 的自动保存分片和区块压缩队列，保留计划刻兼容修复及保存失败告警。此选择独立于地形渲染器。即使手动关闭第三方的存档选项，只要相应插件和补丁类还在，ICE 也会继续避让。

两个渲染器共用模组 ID。ICE 会检查同一个 JAR 的启动插件和地形渲染类，支持改名后的文件及 `mods/1.12.2` 目录。日志会列出识别到的文件。如果有多个地形渲染器，ICE 会提示只保留一个。ICE 不调整其他模组的加载顺序。

## 安装和切换

1. 退出游戏，备份存档。移出旧版 ICE，将 `ice-rlcraft-optimizer-1.4.2.jar` 放入 `mods`。联机时请同步更新客户端和服务端。
2. 每次只安装一个外部地形渲染器，按其要求配置依赖和 Java。ICE 不会自动卸载 OptiFine 等模组。
3. 在 `logs/latest.log` 搜索 `ICE Optimizer` 和渲染器名称。日志会说明 ICE 已让出地形渲染。要确认外部渲染器正常工作，还需进入游戏检查画面。
4. F6 可以暂停和恢复支持切换的优化，地形仍由外部渲染器绘制。原有设置会保留，移除外部渲染器后重启即可恢复。Nothirium 继续使用原有兼容逻辑。

## 得雷演化实测范围

测试使用 [Dec29-2026#2](https://github.com/Nischhelm/RLCraftParasited/releases/tag/Dec29-2026%232) 的独立副本。Voxtavium v1.3 使用包内的 Thallium 方案和 Java 25，已验证进入世界、F6、资源重载、切换维度和保存重进。

[CeleritasUnofficial 2.5.0-dev](https://www.curseforge.com/minecraft/mc-mods/celeritasunofficial/files/9328352) 使用 Java 8。即使不装 ICE，该构建也与整合包中的 iChunUtil、Nether API 和 Worldgen Mixins 有启动冲突。仅在调整 Mixin 访问权限和区块渲染配置后完成实测。这些第三方配置调整未包含在 ICE 中。

两组均已核实外部渲染器接管地形。残酷高塔的整包对照未测得稳定的帧率提升。测试基于单人世界，独立服务器性能仍待验证。

## English changelog

ICE now turns off its terrain renderer automatically when it finds Voxtavium or Celeritas. Your settings stay intact. Remove the external renderer and restart to switch back.

ICE also leaves autosaving and the chunk write queue to ThalliumFixes when it detects its save patches. You still get Rustic lattice caching, OTG optimizations, the 1.4.1 scheduled tick fix and save failure warnings. If ICE finds multiple terrain renderers, it lists them in the log so you can pick one.
