# ICE 1.4.3 · Voxtavium 与 Celeritas 兼容更新

适用于 Minecraft 1.12.2、Forge 14.23.5.2860、RLCraft Dregora 和 Dregora Parasited（得雷演化）。

从 1.4.1 可以直接升级。如果你在用 Voxtavium 或 Celeritas，ICE 现在会自动关闭自己的地形渲染器，无需手动改配置。

## 这次改了什么

- **Voxtavium** 自带寄生虫模型合批时，ICE 会把这部分绘制交给它，避免重复处理。
- **CeleritasUnofficial 2.5.0-dev** 没有这项合批功能，ICE 会沿用你的 `srpStaticMesh` 设置。
- 使用这两种渲染器时，ICE 也会跳过两处可能重叠的补丁，涉及 Lycanites 模型和原版纹理参数。Rustic 格栅缓存、寄生虫姿态缓存和 OTG 优化仍按原配置运行。
- 检测到 **ThalliumFixes** 的存档补丁时，ICE 会让它处理自动保存和区块写入队列。1.4.1 的 Worldgen Mixins 存档修复和保存失败提醒仍然有效。
- 按 F6 恢复优化时，ICE 会保留启动时的兼容设置。移除外部渲染器并重启游戏，即可恢复原来的设置。

## 升级方法

退出游戏和服务端，备份存档，移出旧版 ICE，再把 `ice-rlcraft-optimizer-1.4.3.jar` 放进 `mods`。下载 ZIP 的玩家请先解压。联机时客户端和服务端一起升级。外部地形渲染器只装在客户端，选择一个即可。

## 测试说明

在得雷演化 Dec29-2026#2 的残酷高塔测试中，Voxtavium v1.3 搭配本版的帧率有所改善。Celeritas 的测试结果波动较大，尚未确认有稳定的帧率提升。

CeleritasUnofficial 2.5.0-dev 与该整合包里的部分模组存在启动冲突，实测时额外调整了 Mixin 访问权限和区块渲染配置。ICE 不包含这些第三方调整。源码包里的 `evidence/TEST-REPORT.md` 记录了测试条件。

## English

ICE now turns off its terrain renderer automatically when you use Voxtavium or Celeritas. If Voxtavium already batches parasite models, ICE lets it handle them. CeleritasUnofficial 2.5.0-dev keeps your existing static mesh setting.

With ThalliumFixes save patches installed, ICE leaves autosaves and the chunk write queue to ThalliumFixes. The save fixes and warnings from 1.4.1 stay active. F6 respects the settings chosen at startup.

You can update directly from 1.4.1. Back up your world and replace the old ICE JAR. Keep your config. Use only one external terrain renderer on the client.

Celeritas required extra compatibility changes in our Dregora Parasited test instance. Those changes are separate from ICE. We did not see a consistent FPS gain with Celeritas.
