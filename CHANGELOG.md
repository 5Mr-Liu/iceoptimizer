# Changelog

## 1.4.5 - 2026-12-30

Build `1.4.5-20261230` · [1.4.5 发布说明 / Release notes](docs/ICE-1.4.5-RELEASE-NOTES.md)

- 新增按模组分组的补丁开关。在 `config/ice-optimizer.cfg` 原有的 `general.settings` 下设置 `B:srpPatches=false` 并重启，ICE 就不会向 SRP、SRPMixins 或相关原版类注入 SRP 补丁，包括 `postApply` 阶段。`Target Blocks` 保持不变。<br>
  You can now disable ICE patches by mod. Set `B:srpPatches=false` in the existing `general.settings` section of `config/ice-optimizer.cfg` and restart. ICE skips all SRP patches in SRP, SRPMixins and vanilla classes, including those applied during `postApply`. Your `Target Blocks` setting stays the same.
- 只关寻光优化时，保留 `B:srpPatches=true`，设置 `B:srpLightSearch=false` 并重启。Lycanites、OTG 等也有各自的分组开关。<br>
  To disable only the light search optimization, keep `B:srpPatches=true`, set `B:srpLightSearch=false` and restart. Lycanites, OTG and several other mods also have their own switches.
- 可从 1.4.3 直接升级。本版包含 1.4.4 的专服寻光崩溃修复，感谢 Nischhelm 的反馈！ICE 已内置用到的两个 ASMUtil 方法，无需额外安装。<br>
  You can upgrade directly from 1.4.3. This release includes the 1.4.4 fix for a dedicated server crash during parasite light searches. Thanks to Nischhelm for reporting it! ICE includes the two ASMUtil methods it uses, so there’s nothing extra to install.

## 1.4.4 - 2026-12-30 · 本地版本，未单独发布 / Local build, never released separately

修复了寄生虫寻找光源时可能导致专服崩溃的问题。感谢 [Nischhelm](https://github.com/Nischhelm/RLCraftParasited/issues/50#issuecomment-8217376986) 的反馈！

如果之前关掉了 ICE 的 `srpLightSearch`，更新后就可以重新打开了。

Fixed a crash that could happen on dedicated servers when parasites searched for light sources. Thanks to [Nischhelm](https://github.com/Nischhelm/RLCraftParasited/issues/50#issuecomment-8217376986) for reporting it!

If you turned off `srpLightSearch` as a workaround, you can turn it back on now.

[1.4.4 本地记录 / Local build notes](docs/ICE-1.4.4-RELEASE-NOTES.md)

## 1.4.3 - 2026-12-30

从 1.4.1 可以直接升级。本版包含 1.4.2 测试版的全部改动，自动为 Voxtavium 和 Celeritas 让出地形渲染，并在检测到 ThalliumFixes 存档补丁时让出自动保存和区块写入队列。<br>
You can update directly from 1.4.1. This release includes the 1.4.2 test build changes for Voxtavium, Celeritas and ThalliumFixes.

- 如果 Voxtavium 已提供寄生虫模型合批，ICE 会自动跳过自己的静态网格优化（`srp-static-mesh`）。CeleritasUnofficial 2.5.0-dev 继续使用原来的 `srpStaticMesh` 设置。寄生虫姿态缓存不受影响。<br>
  ICE skips `srp-static-mesh` when it detects Voxtavium's built-in parasite model batching. With CeleritasUnofficial 2.5.0-dev, ICE keeps your `srpStaticMesh` setting. SRP pose caching stays unchanged.
- 使用这两种渲染器时，ICE 会跳过 Lycanites OBJ 显示列表补丁（`lycanites-obj-display-list`）和原版纹理参数检查（`vanilla-texture-parameters`），保留 FoamFix 的 PBO 上传补丁（`foamfix-pbo-upload`）。<br>
  With either renderer, ICE skips its Lycanites OBJ display list patch and vanilla texture parameter checks. The FoamFix PBO upload patch remains available.
- F6 恢复优化时仍遵循启动时的兼容设置。ICE 不改写配置，移除外部渲染器并重启游戏后即可恢复原设置。<br>
  Resuming with F6 keeps the startup compatibility decisions in place. ICE leaves your configuration intact. Remove the external renderer and restart to use your original settings again.

[1.4.3 说明 / Release notes](docs/ICE-1.4.3-RELEASE-NOTES.md)

## 1.4.2 - 2026-12-29 · 测试版 / Test build

- 启动时检测到 Voxtavium 或 Celeritas，ICE 会自动关闭自己的地形渲染器和相关区块渲染补丁。Rustic 格栅缓存和 OTG 仍按原配置运行。检测到 ThalliumFixes 存档补丁后，ICE 会让出自动保存分片和区块压缩队列，保留 1.4.1 的计划刻修复和保存失败告警。<br>
  ICE turns off its terrain renderer and related chunk rendering patches when it detects Voxtavium or Celeritas at startup. Rustic lattice caching and OTG keep your existing settings. When ICE detects the ThalliumFixes save patches, it leaves autosaves and the chunk write queue to ThalliumFixes. The 1.4.1 scheduled tick fix and save warnings stay active.
- 如果装了多个外部地形渲染器，启动日志会提醒你只保留一个。ICE 不改写配置，移除外部渲染器并重启即可恢复原设置。<br>
  ICE warns you in the startup log if it finds more than one external terrain renderer. Your settings stay intact. Remove the external renderer and restart to use your original setup again.
- 保留 Nothirium 适配，以及 1.4.1 针对 Worldgen Mixins 1.0.5 的区块保存修复、兼容性日志和保存失败告警。<br>
  This version keeps Nothirium support and includes the 1.4.1 chunk save fix for Worldgen Mixins 1.0.5, the compatibility log entry and warnings for repeated save failures.
- 升级前请备份存档。联机时，所有客户端和服务端都要升级到 1.4.2。<br>
  Back up your worlds before updating. For multiplayer, update the server and all clients to 1.4.2.

[1.4.2 说明 / Release notes](docs/ICE-1.4.2-RELEASE-NOTES.md)

## 1.4.1 - 2026-12-29

- 修复 ICE 1.4 与 Worldgen Mixins 1.0.5 同时启用计划刻索引时的区块保存失败。该冲突可能导致重进后方块消失、箱子回档或已探索的区块重新生成。
- 保存时检查待执行队列和当前刻列表。任一集合由其他模组接管时，保留整合包原有的查询逻辑，每次启动首次切换时记录两种集合的实际类型。
- 新增区块保存失败告警。日志记录异常和区块位置。10 秒内检测到 3 次失败会提醒在线玩家，提醒间隔至少 30 秒。单人退出时未送达的提醒会在返回菜单后显示。
- 联机时客户端和服务端一起升级到 1.4.1。此前为规避冲突而关闭的 `vanillaSaveTickIndex` 可以重新开启。升级前请备份存档，已丢失的内容需要从备份恢复。

[下载与实测结果](https://github.com/5Mr-Liu/iceoptimizer/releases/tag/v1.4.1) · [升级说明](docs/ICE-1.4.1-RELEASE-NOTES.md)

## 1.4 - 2026-12-26

- 修复区块写盘期间可能漏掉后续更新的问题，正常退出世界时等待待写区块保存完成。
- 兼容 FermiumMixins 的 MC-119971 补丁，合并重复压缩任务，按需分配和复用缓冲区。
- 按每个维度的耗时分批执行自动保存，手动保存和正常退出仍执行完整保存。
- 改善高空飞行、快速移动和资源重载时的地形显示，减少区块重复重建。
- 减少 OptiFine 动态光和 OTG 地形生成的重复计算，切换 F6 时保留 Quark 掉落物的寿命同步记录。
- 客户端和服务端联机版本设为 1.4。

## 1.3 - 2026-12-13

- 开启 OptiFine 光影时沿用其区块可见性判断，切换阴影和主画面时刷新绘制队列。
- OpenGL 2.1 地形着色器编译或链接失败时，使用固定功能顶点数组绘制地形，避免残留的顶点属性干扰纹理。
- 调整 OreLib 在 GL4ES 上查询纹理启用状态的方式。
- 增加 OTG 岛屿生物群系候选索引，保持原判定顺序和随机数调用顺序。`otgIsleIndex` 默认开启。
- 增加实验性的动画纹理批量上传和帧缓冲绑定复用，默认关闭。
- 客户端和服务端联机版本设为 1.3。

## 1.20.5 - 2026-12-03

- 地形缓冲区改为按需分页分配，修复持续跑图时因单次申请过大显存而触发的崩溃。
- 区块渲染层变空或渲染槽复用时，及时回收旧网格占用的显存。
- 支持持久映射的显卡会使用新的地形上传路径。绘制时按页和材质合并连续命令，保留半透明地形的绘制顺序。

## 1.20.4 - 2026-12-03

- 修复 Dregora Parasited 中 Mo’ Bends 与 ArrowAccuracy 的启动冲突。在箭矢绘制挂钩生效时，ICE 可以独立缓存父部件变换。
- SRPMixins 2.10.2.1 的数量统计共用一次实体遍历，覆盖末地 Feral Enderman 和 SRPExtra 水生类别。整合包脚本可继续修改原刷怪过滤方法中的维度和寄生虫判断。
- OTG v9.7-indev 接入函数名缓存和 BO4 加载时的回写开关。BO3/BO4 数据布局、列查询与结构保存使用该版 OTG 的原生实现。验证范围见 [1.20.4 发布说明](docs/ICE-1.20.4-RELEASE-NOTES.md)。

## 1.20.3 - 2026-11-07

- 将用户已实机确认效果的 `slim-20261107` 候选发布为 1.20.3，保留其运行逻辑；统一模组、元数据和联机版本，启动标识为 `release-1.20.3-20261107`。Minecraft 仍为 1.12.2，沿用 1.20 系列预发布渠道。
- GL43 网格替换恢复旧显存区间复用，减少同尺寸区块重建触发的不必要扩容和复制；补齐失败后绘制失效及重建处理，GL21 固定页保留延迟释放。
- 撤下 Capability NBT 序列化结果比较、Trinkets 标量缓存和差量同步的生产接入；旧配置 true 也不会重新启用这两项 Trinkets 功能。保留原装备 NBT、已知 Capability 状态比较、QualityTools 属性复用、Lycanites 单次解析和 Recurrent 清理优化。
- 相对远程 v1.20.2，纳入自动 OpenGL 4.3/2.1 后端选择、固定缓冲页、OptiFine G5 多重纹理及透明排序/F6 配套、顺序索引和命令部分上传，以及空 VBO 和资源代次处理。
- 保留既有物品动画、世界切换、光影兼容修复。实机反馈来自用户测试精简候选，不作为所有硬件的 FPS 保证；其他设备尚缺启动日志的 `TerrainVisibilityAccessor` 注入失败不在已确认修复范围。
- 发布范围和验证记录见 `docs/ICE-1.20.3-RELEASE-NOTES.md`。以下未发布候选记录用于保留开发历史，不代表所有实验功能在 1.20.3 中启用。

## 1.20.2 slim playtest - 2026-11-07 (local, unreleased)

- GL43 网格替换恢复先释放旧区间再申请新区间，避免同尺寸重建因新旧网格并存而触发存储扩容；提前失效绘制队列，上传失败时不保留已释放的几何并标记重建。GL21 固定页继续完整上传后发布，避免提前释放最后一个网格导致页反复销毁。
- 撤下新增的 Capability NBT 结果比较、Trinkets 标量缓存和差量同步启动接入；不注册差量网络通道。旧配置即使仍保存 true 也不启用这两项 Trinkets 功能，保留原装备 NBT 与已知 Capability 状态优化。
- 保留空 VBO、世界生命周期、物品动画、资源代次修复及既有渲染兼容。构建标识 `slim-20261107`，实机卡顿改善待用户对照验证；不宣称修复尚未取得启动日志的接口注入失败。

## 1.20.2 NBT state and sync - 2026-11-06 (local, unreleased)

- Trinkets 原 writer 读取实时状态，复用未变的标量标签；每次仍独立生成可变子树，覆盖计时器、元素和饰品状态。
- Bountiful Baubles 飞轮能量与 Spartan Weaponry 箭袋能力采用等价的运行态比较；未知 provider、嵌套能力及 NormalASM 延迟能力数据保留原序列化路径。复制继续执行原初始化/反序列化，复用不可变叶子编码。
- Trinkets 远程物品同步使用按连接管理的有界字节差量；通过 Forge 原有通道注册识别对端支持情况，恢复原消息后交回原处理器，每次回调均保留。本地内存连接和小包沿用原协议。
- 连同之前的装备读取与 NBT 补丁构成 `nbt-complete-20261106` 候选；实现、兼容边界和验证见 `docs/NBT-COMPLETE-20261106.md`。

## 1.20.2 equipment NBT reads - 2026-11-06 (local, unreleased)

- Lycanites 装备在一次主手属性或说明计算中复用部件解析；显式局部视图随调用释放，保留原属性逻辑及 feature 回调顺序。
- 新增 `lycanitesEquipmentRead` 独立开关；子类及非主手属性保留原调用。没有跨帧缓存、逐部件扫描或新增同步协议。
- 构建标识 `nbt-equipment-20261106`；实现范围和验证见 `docs/NBT-EQUIPMENT-20261106.md`。

## 1.20.2 NBT processing - 2026-11-06 (local, unreleased)

- Capability 序列化结果在双方使用 NormalTagMap 时接入直接遍历比较，保留 provider 序列化次数、顺序和动态变化；其他容器使用原比较。
- QualityTools 在小候选集合中直接保留已有品质属性，减少重复 UUID/AttributeModifier 构造；保留原属性协调、饰品槽位和嵌套 NBT 修改语义。
- Recurrent Complex 世界加载清理省去马上会被丢弃的结构记录与区块坐标标签构建，保留自定义记录和原读回/索引重建流程。
- 性能测量未支持的通用 NBT 深复制改动已撤出；实际范围、验证和限制见 `docs/NBT-OPTIMIZATION-20261106.md`。构建标识为 `nbt-20261106`，尚无整局 FPS 实测。

## 1.20.2 OptiFine G5 multi-texture compatibility - 2026-10-31 (local, unreleased)

- 修复 AF/AA 开启多重纹理后 ICE 地形 VBO 入口拒绝启动的问题；保留全局 OptiFine 判断，只在 ICE 地形入口确认 G5 材质结构后接管。
- 上传前保存四边形材质范围，使用 OptiFine 已上传的独立纹理及单纹理 UV；4.3 合并相邻同纹理间接绘制，2.1 保持固定缓冲页与原透明顺序。
- 透明四边形排序同步置换 quadSprites，防止顶点与材质错位；F6 暂停路径也保存并按材质绘制普通 VBO。
- F6 区域绘制判断与 OptiFine ViewFrustum 的区域分配条件一致；重载后通过代次检查丢弃旧上传任务，避免继续引用旧纹理编号。
- 保留自动 OpenGL 选择、空 VBO 清理修复、双截棍动画修复。构建标识为 optifine-multitexture-20261031。

## 1.20.2 automatic OpenGL selection and fixed pages - 2026-10-30 (local, unreleased)

- 保留原有 OpenGL 4.3 后端，增加 OpenGL 2.1/gl4es 兼容实现；共用区块构建、网格缓存、可见性和上传调度。
- 根据实际上下文在地形初始化前固定选择 4.3 或 2.1 后端，低于 2.1 明确报错；旧 `nativeTerrainOpenGl21` 配置不再读取，没有逐帧能力检测或运行中切换。
- 2.1 使用共享固定容量顶点/索引页，空洞合并、空页释放；新增页不读回或迁移旧网格，大网格分段保持透明顺序，全部上传完成后发布。
- VBO 接管限定到 ICE 地形构造、上传、绘制入口，保留全局 useVbo、天空/星星状态和 OptiFine 多重纹理/区域渲染保护条件；保留下面的空 VBO 修复。
- 详见 `docs/OPENGL-21-COMPATIBILITY.md`；桌面离屏验证不等同于 Android/gl4es 实机或 FPS 验证。

## 1.20.2 null VBO hotfix 1 - 2026-10-30 (local, unreleased)

- 修复世界切换/F6/光影切换清理网格时，无条件访问不存在的区块 VBO 导致的空指针。非 VBO 模式跳过空缓冲区，仍失效编译状态并标记重建；已有 VBO 照常清空。
- 新增真实 RenderChunk 在 VBO 禁用时的回归，以及部分层为空的回归；旧代码均可复现空指针。
- 此空 VBO 补丁本身不改变 OpenGL 要求；后续新增的兼容实现及启用方式见上方条目。

## 1.20.2 nunchaku animation and world lifecycle fixes - 2026-10-30

- 发布新的体验用预发布，合并下述物品动画与联机世界生命周期修复，保留 1.20.1 的透明排序、光影和 GPU 兼容处理。
- OptiFine 关闭“地形动画”时，双截棍旋转及其他标准物品路径的动态贴图继续更新；地形贴图仍遵循原选项。此启动兼容补丁不随 F6 暂停。
- 客户端在渲染帧开始前识别世界切换，取消并排空旧区块任务后重建网格，修复生命周期清理顺序缺陷。具体联机透明现象仍需实机复验。
- 统一版本、JAR 元数据和联机版本要求为 1.20.2；Minecraft 仍为 1.12.2，仅发布 Optimizer。构建和验证范围见 `docs/ICE-1.20.2-RELEASE-NOTES.txt`。

## 1.20.1 OptiFine item animation compatibility - 2026-10-30 (local playtest)

- 关闭 OptiFine“地形动画”后，继续更新 `items/`、`item/` 路径下的武器及物品贴图动画；普通地形贴图仍遵循原设置，水、岩浆、火、传送门等独立开关保持原逻辑。
- 补丁独立于地形渲染后端；未安装 OptiFine 时跳过，无法识别的方法结构保留原实现。此启动兼容补丁不随 F6 暂停。
- 确认 Better Survival 双截棍的攻击旋转依赖动态贴图；新增真实 OptiFine G5 方法执行回归，验证 32 种动画开关组合、23 种双截棍旋转资源及与现有纹理流补丁的组合。游戏内表现和帧率尚待验证，见 `docs/ICE-1.20.1-OPTIFINE-ITEM-ANIMATIONS.txt`。

## 1.20.1 multiplayer world lifecycle hotfix 1 - 2026-10-24 (local playtest)

- 世界对象变化同时在客户端 Tick 和渲染帧开始时检查，覆盖联网消息创建世界后、尚未运行客户端 Tick 就先渲染的时序；同一个世界只失效一次。
- 自有地形在世界切换时先取消并排空区块任务，再清理网格并标记重新构建，修复只释放 GPU 存储却保留“已编译”区块状态的问题。
- 新增 4 项生命周期回归；启动日志增加 `multiplayer-lifecycle-20261024` 标识，模组与联机版本保持 1.20.1。未改动服务端协议或存档格式。
- 这是对已确认代码缺陷的本地修复包；用户所报联机全透明尚缺对应客户端/服务端日志和实机复验，不将其视为已完全归因。记录见 `docs/ICE-1.20.1-MULTIPLAYER-WORLD-LIFECYCLE.txt`。

## 1.20.1 transparent terrain sort playtest - 2026-10-20

- 发布为 `v1.20.1` 预发布，合并修订 8–10 的光影、切换和核显兼容修复。整理项目目录，保留历史实验结论及未提交开发代码的本地归档；发布制品与归档不加入源码仓库。

- 基于已核验哈希的 1.20 修订 10 完整源码，合入冰面、水面等透明几何的排序坐标修复；保留光影切换任务屏障、GPU 实际存储检查和核显稳定命令缓冲区。
- 透明排序先按原版精度将世界摄像机坐标转换到 BufferBuilder 顶点坐标系，修复漏加区块/region 偏移造成的排序错误；F6 暂停时仍向原方法传入未经转换的世界坐标。
- 新增执行真实包装器并与 Minecraft 原版排序逐字节比较的回归，覆盖 28/56 字节布局、非零区块坐标、区域坐标、大坐标和排序分支边界。
- 模组、JAR 元数据及联机版本要求统一为 1.20.1；游戏仍为 Minecraft 1.12.2。本次游戏画面由用户实机验证，构建记录见 `docs/ICE-1.20.1-RELEASE-NOTES.txt`。

## 1.20 revision 10 GPU storage compatibility playtest - 2026-10-16

- 地形缓冲区扩容检查实际 64 位存储大小，不再将上下文中此前遗留的 OpenGL 错误误判为本次分配失败；保留真正分配失败的检查。
- 修复 Intel 核显上重复替换间接绘制缓冲区存储后出现的 1282 和地形空白：命令使用常驻存储，经暂存缓冲更新，扩容更换对象并刷新实例属性绑定；继续批量绘制四边形，不按显卡品牌停用优化。
- 扩容失败时清理新对象并保留旧存储；扩容成功后避免恢复已删除的旧缓冲区绑定。使用通用 OpenGL 功能，不按显卡品牌关闭优化。
- 新增独立驱动探针与分配失败回归；验证范围和 Intel 核显实测记录见 `docs/ICE-1.20-GPU-STORAGE-COMPATIBILITY.txt`。

## 1.20 revision 9 shader switch playtest - 2026-10-16

- 光影切换在改变顶点格式前取消并排空旧区块任务，清理旧网格并标记重新构建，保持 F6 开关状态。
- 修复隔离压力测试抓到的切换卡死：8 个逻辑处理器配置下关闭光影时，旧任务在模型重新烘焙期间生成非完整四边形，工作线程异常退出后客户端一直等待其构建器。
- 新增外部 75 步 F6/光影/区块重建交叉检查和日志收集工具；不向正式渲染热路径添加诊断扫描。验证和原始 PjoRmwt 报告的对应范围见 `docs/ICE-1.20-PJORmwt-SWITCH-AUDIT.txt`。

## 1.20 revision 8 shader compatibility playtest - 2026-10-14

- ICE 自有地形保留 OptiFine G5 的完整 56 字节光影顶点，使用光影包原程序和顶点属性设置；无光影时继续使用原 28 字节批量间接绘制。
- 光影按原顺序索引绘制 ICE 持有的网格，保留区块矩阵；分别刷新阴影和主相机队列，不对光影可变形几何应用静态 CPU 面剔除。
- 在整合包隔离副本复现修订 7 的进入世界崩溃，无 ICE 对照正常；修订 8 已完成同光影进入世界、F6 关闭/恢复、菜单光影关闭/恢复和正常退出检查。
- 28 项 NativeTerrain 回归通过。实机范围为 Complementary v4.6 - RLCraft Edit v1.0 / OptiFine G5 / 本机；未进行正式 FPS 对比或多光影包、多硬件验证。
- 测试工具增加可操作菜单的交互模式，不参与性能采样；测试夹具和只读类转储 agent 不随优化器安装包分发。详见 `docs/ICE-1.20-SHADER-COMPATIBILITY.txt`。

## 1.20 revision 7 pre-release - 2026-10-14

- 发布默认开启的 ICE 自有地形路径，保留画面内容与透明顺序；F6 可关闭/恢复当前已启用优化。
- 修复 F6 构建器等待死锁、空透明层旧缓冲误用、非驻留层网格崩溃；切换复用区块对象。
- 合并索引上传和四边形索引写入；区块重建提交到原后台队列，正常帧上传采用有限时间片。
- 将复杂区块面分类提前到现有工作线程，保留原可取消任务和构建器生命周期。
- 修订 7 恢复 Phosphor 压缩邻居坐标解码，修复高度边界负数区段下标崩溃。
- 版本精确为 ICE 1.20，游戏仍为 Minecraft 1.12.2；自有地形要求 OpenGL 4.3。
- 本次发布复用已编译的修订 7 JAR；没有运行自动测试、启动检查或游戏。新增回归源码未执行，不声称实机验证通过或达到性能目标。详见 `docs/ICE-1.20-RELEASE-NOTES.md`。

## 1.0.25 world-entry crash fix - 2026-10-10

- 修复 1.0.24 的 Recurrent Complex 字节码改写错误：进入世界时 MapGenStructureHook 的多异常捕获栈帧被错误合并成 Object，JVM 抛 VerifyError。保留原有精确栈帧，只为新增入口分支补帧，反射缓存优化继续生效。
- RC 两个目标新增完整 JVM 类校验及原始栈帧对照；负对照确认旧写法通过 ASM BasicVerifier 却会被 JVM 拒绝，补上此前验证缺口。
- 修复 NuclearCraft 区块快照接入遗漏：支持真实 Forge ChunkProviderServer 的 Long2ObjectOpenHashMap(8192) 构造，保留原容量，验证与自动保存适配器串联后的真实类。
- 没有新增运行时校验、收益门禁或自动停用策略。记录见 `docs/ICE-1.0.25-CRASH-FIX.txt`。

## 1.0.24 remaining stutter test build - 2026-10-10

- 修复物品头颅资料补全漏接入口，复用现有非阻塞资料策略；保留明确选择的同步模式。
- BO3 使用配置数组与可重入索引工作区；OTG 对象注册预读文本/NBT，修复列缓存的键、值与生命周期；RC 复用方法绑定。
- 增加光照 opacity 直接虚调用，Phosphor 复用当前位置和邻居局部坐标，保留实时 section/光照回调。
- 优化 Lycanites 刷怪内循环、SRP Architect 稀疏类桶查询、LibrarianLib/LevelUp 能力与处理器遍历、NuclearCraft 区块快照、FMB 生物群系查询和 NBT 常量键。
- FoamFix CPU 动画上传接入整 atlas 批次与可见性追帧；复制可变插值数据，保持实际 mip 像素及 OptiFine 滤波规则，多个命令共用 fence。
- 计划刻改为增量区块索引；普通自动保存分散到最多 100 个可保存 tick，显式完整保存、卸载、退出保留完整保存。该调度会改变区块快照和保存事件的具体 tick，不声称减少全部保存工作。
- SoundFilters 使用整数坐标成员索引、复用搜索工作区并省略重复 EFX 标量提交；保留必要的效果提交与声音队列锁。
- F6 保留已有地形网格，暂停时逐块绘制；去掉整体 loadRenderers 重建。可见性遍历使用字节方向并移除已经建立的不变量的重复检查。
- 没有增加运行时收益试跑、静止条件、冷却或自动关闭。实现范围、与原提案的调整及验证见 `docs/ICE-1.0.24-STUTTER-FIXES.txt`。

## 1.0.23 entity and NBT test build - 2026-10-10

- 碰撞辅助函数只为命中的标准碰撞箱分配对象；RLT 最近查询复用可重入候选工作区，保留完整筛选后再选择距离的顺序。
- SRP、Lycanites 与 IceAndFire 寻路使用线程内搜索工作区，只清理本次占用的槽；SRP 寻光按区块容器维护候选位集，随实际状态变化更新，移动时仍可使用。
- SRPMixins 刷怪列表直接持有编译数据，列表修改时失效，移除逐次列表核对和 Caffeine 维护；生物上限分类使用 ClassValue 位掩码。
- 装备 NBT 同序树采用单遍比较；PotionCore 数字读取减少重复查表；QualityTools 马甲直接读槽、普通装备逐槽保存必要字段，取消整个 ItemStack 快照和无关 Capability 序列化。
- 保存任务先登记再发布，撤销原队列已覆盖的旧任务；输出配额在压缩前取得，F6 暂停保留已接受任务，复用 zlib 与线程缓冲。NBT 编码直接遍历 Entry，OTG 减少输出预分配及复制。
- 未新增运行时收益自测、静止条件、冷却或自动停用。验证与实施边界见 `docs/ICE-1.0.23-ENTITY-NBT.txt`；不将局部微基准换算为游戏 FPS。

## 1.0.14 render test build - 2026-10-09

- 地形新增 GPU 平移流和跨 region MDI 提交，吸收 ChunkAnimator 平移；已知 SOLID 单面矩形按朝向分组，减少背面顶点处理，透明层保持顺序。
- 修复 OptiFine Render Regions 的源顶点坐标差异，以及 ICE/原生混合列表中原生 region 队列的就地提交。
- 支持的实体模型新增静态合并网格、GPU 姿态调色板、范围内 CPU 矩阵栈和材质边界提交，沿用原贴图、光照和雾效果；固定至少 8 部件使用新路径，小模型保留原合批。
- 新增当前视图 CPU 软件遮挡，使用成功上传的真实不透明面；完整相邻矩形合并但不填补孔洞，原生 OptiFine 地形列表同样可用。启用时替代历史 HZB，避免同时维护 GPU 深度回读。
- 新地形/模型批处理在所需 GL 操作可用时按配置直接启用，移除额外输出试跑、上传校验读回、预热和在线 ABBA 收益试用；提供四个重启生效的独立比较开关，已有 F3/诊断中增加实际使用计数。
- 运行时精简：移除显式地形覆盖率/region 重复扫描及地形/模型收益场景指纹、HUD 模型灯光重复查询、模型计时查询资格和合批内部重复检查；软件遮挡取消精确列表类型/atlas 总 sprite 数限制，单次上传失败不再清空全部缓存。
- 版本与精确联机握手更新为 1.0.14。实机测试说明与验证范围见 `docs/ICE-1.0.14-RENDER-TEST.md`，本版本不承诺固定游戏 FPS 增幅。

## 1.0.13 exploration performance fixes - 2026-10-02

- 地形后端区分模型捕获和区块上传，等待数据时由真实冷上传恢复原验证/测量状态；沿用有界重试，父后端恢复时同步恢复确因父暂停的上传子后端。
- 动画可见性观察资格按帧缓存，休眠且无待上传数据时停止区块反射/扫描；本帧新产生待上传像素时直接恢复观察并在绘制前追帧。
- OTG 配置改为流式解析，去掉整文件 byte-array 复制；普通文件变化只失效该文件，目录替换、别名变化、watch 丢失仍重新认证。结构保存只为非空单元创建坐标、只为新分组创建列表；压缩复用输出 scratch 并释放原生 Deflater，保持原压缩设置及日志/写盘顺序。
- 原版区块 NBT 按每次保存的局部调色板解析直接注册 ID，打包同样的 Blocks/Data/Add 数组；自定义容器/调色板/注册映射或 Forge 需元数据转换的状态保留原方法。NBT gzip 输出缓冲扩大，保留压缩字节、关闭和异常语义。
- Profiler 合并事件不再复制无用预窗口；已确认的主线程卡顿样本在固定预算内优先保留。混合 CLIENT/SERVER/GC 分开诊断，严格匹配真实触发区间，缺样标记未识别，聚类展示证据跟随最大峰值；原生 IO/压缩由实际调用方归因，不因 ICE 桥接祖先误判优化器自身。
- 版本及精确联机握手更新为 1.0.13。Optimizer 与 Profiler 继续各一个安装 JAR；验证记录见 `docs/ICE-1.0.13-LIVE-PERFORMANCE-FIXES.md`。


## 1.0.12 single Profiler JAR - 2026-10-02

- Profiler Main/Core 合并为 `ice-rlcraft-profiler-1.0.12.jar`，普通记录器入口和启动探针使用同一安装文件。Profiler 运行时独立重混淆，原始 hooks 字节码随后合并；中间 JAR 归入 `build/intermediates/profiler`，不再输出可安装 Core 包。采样、命令、报告、配置格式和探针协议保留，游戏热路径未增加检查。
- 优化器和 Profiler 仍可分别独立使用。最终产物测试扩展为 CLIENT/SERVER 的优化器独装、Profiler 独装和两者同装，检查真实 Forge 插件发现、普通模组候选与探针注册。Profiler 迁移脚本及夹具覆盖旧双包升级、幂等和精确回滚。
- 统一版本和优化器精确握手更新为 `1.0.12`；构建与安装说明见 `docs/ICE-1.0.12-PROFILER-SINGLE-JAR-BUILD.md`。

## 1.0.11 particle submission and mip parameter reuse - 2026-10-02

- 接入 FBP 实际 `FBPRenderUtil` 两种立方体 helper，删除第二组重复空 flush/图集绑定/begin。无光影、已知固定管线且使用标准 FBP 31 字节单纹理布局时直接设置客户端数组，省去 OptiFine Reflector/Forge 格式遍历；真实 draw、几何、灯光和混合粒子顺序保留。独立 `fbpCubeSubmission` 开关不依赖现代粒子后端的测量或休眠，未知状态、公开格式突变和 OptiFine MultiTexture 使用原上传器。
- 通过已有 TextureMap sprite 边界和新的 TextureUtil 目标处理实际 FoamFix 慢上传路径。已审查的 FastTextureAtlasSprite 类定义只在冷端核对一次，连续 mip 复用相同 filter/wrap 参数；每个新区间首层完整设置，像素、动画和可变插值数组继续上传。异常、换 sprite、绑定边界、嵌套和模块关闭使复用失效。保留 FoamFix 自己的加载排除和原 PBO 大批门槛。
- 保持优化器单 JAR，版本与精确握手更新为 `1.0.11`。干净构建及真实 Forge 启动检查通过，897 项测试中 874 通过、23 跳过、零失败；真实 FBP 与 FoamFix/OptiFine 离屏对照通过。验证范围、参数/边界调用数和安装方式见 `docs/ICE-1.0.11-FPS-RENDER-BUILD.md`，不将局部调用数减少换算为游戏 FPS 增幅。

## 1.0.10 live hitch fixes and model qualification recovery - 2026-10-02

- 根据 DregoraRL2 的 1.0.9 实际记录修复一次编译的模型在初始化/暖机期间漏捕获。实体/TESR 无候选测量进入休眠后，新的模型缓存发布可恢复未完成的验证/ABBA 测量，待发布队列能够唤醒帧基础设施；成功发布时清理旧 GPU 测量关联。已经实测无收益或正确性失败的后端不被重新开启，收益门槛保留。
- OTG 冷加载复用目录监听已有的父真实路径；文件链接单独解析，目录变更和文件创建继续使缓存失效。删除未使用的内容 SHA、重复文件属性读取、缓存命中的第二次目录轮询和元数据解析后多余的临时对象树。
- Profiler 正常帧只记录历史窗口，长帧再计算自适应阈值并复用工作数组；HUD 与诊断摘要按内容更新，网络计数器按 Channel 安装一次并保留失败重试和移除后重装。
- 修正栈字典溢出后的误归因：相同前三帧只导出已确认的顶部方法和截断标记，不再借用历史栈的完整调用者。精确栈与 v4 报告格式保留；同一栈的分类缓存改为复用纯栈分析，按各样本角色/状态判断隐式 sleep，避免分类依赖采样顺序。
- 优化器继续单 JAR，版本与精确握手提升到 `1.0.10`。现场证据、验证和局部对照见 `docs/ICE-1.0.10-LIVE-HITCH-BUILD.md`；局部基准不代表游戏 FPS 提升或瞬卡全部解决。

## 1.0.9 model batch coverage and shared VBO pages - 2026-10-02

- 双足/四足模型的类加载证明限定为动画之后的完整部件绘制区间，批次在 LLibrary 尾部回调之前恢复客户端数组。保留外部回调的原位置；区间内部新增回调、状态改写或跨区间控制流仍沿用原绘制路径。适配证明只在类转换时执行。
- 将已审查的 LLibrary `AdvancedModelRenderer` 和 Mo’ Bends 普通 `ModelPart` 接入模型树状态批次。Mo’ Bends 复用预扫描的父链；包含未知 render 覆盖或 extension 回调的子树继续使用原有即时路径。
- 模型部件的独立 VBO 改为有界共享页，各部件保留独立顶点范围、身份和生命周期。连续绘制同一页时只绑定一次并设置一组数组指针，矩阵、绘制顺序和 draw 数保持原语义；已提交范围等待零超时 Fence 确认后复用，查询仅在冷路径执行。
- 诊断新增共享页数、批次缓冲绑定数和指针设置组数。优化器保持单 JAR，版本与精确握手提升到 `1.0.9`。构建、真实模组契约、原生 GL 等价和局部性能对照见 `docs/ICE-1.0.9-MODEL-SUBMISSION-BUILD.md`。

## 1.0.8 single optimizer JAR and renderer structure - 2026-10-02

- 优化器 Main/Core 合并为 `ice-rlcraft-optimizer-1.0.8.jar`；原始启动/早期字节码与已重混淆、重定位的运行时组成一个正式安装包。Profiler 保持可选，仍使用其 Main/Core 两包；优化器精确握手同步为 `[1.0.8]`。
- 将 24 个早期 ABI/状态源文件和 Profiler 源码分别归入 early、profiler 源集，保留 Java 包名、ASM owner 与公开入口。hooks 独立编译且不依赖 main。根构建脚本拆成五个职责脚本，打包从源集读取 early 清单，中间 JAR 归入 `build/intermediates`。
- 抽出渲染诊断、组件图/工厂、OptiFine Shader 协调和 CPU/GPU 测量。组件状态只由 `RendererComponents` 持有；移除旧 Runtime 的组件镜像和私有转发空壳，保留公开桥接 API、原始算法、状态失效与资源释放次序。
- 启动注册由 Plugin/Transformer 的真实生命周期共同记录，替代类存在判断；只在初始化时读取。新增最终单 JAR 的早期加载隔离、版本/元数据检查以及双包升级、幂等和回滚夹具。验证结果见 `docs/ICE-1.0.8-REFACTOR-BUILD.md`。

## 1.0.7 renderer overhead reduction - 2026-10-01

- 2026-10-02 冗余审查：删除模型批次预检后逐部件重复的线程、资源存活/代次、网格认证和固定管线状态检查；绘制统计按成功部件数每批一次汇总，动态矩阵与异常恢复保留。HZB 视图匹配合并、不可变金字塔首次验证后复用；Mo’ Bends 姿态命中省去 GL 缓冲区读取/重置和重复类型转换，模块开关省去字符串查表。新增 8 项回归，完整构建 202 类、810 项，780 通过、30 跳过、零失败；离屏 GL 等价及矩阵失效拒绝通过。姿态局部基准差异处于噪声范围，无实际游戏 FPS 增幅结论。
- 后续渲染器测试包：Forge/OptiFine G5 标准模型子树和 Biped/Quadruped 多根部件接入即时状态批次，N 部件原生提交由 10N 次降为 5N+5 次；动画/回调和矩阵顺序保留，GPU 部件 draw 数不变。Mo’ Bends CPU/GL 共用四元数旋转转换，重复旋转分配 432→144 B。HZB 未确认候选取得独立新证据后复用，修复复用样本丢弃、两臂 GPU 区间不对称及重复 oracle 晋级。扩展真实 JAR 检查后完整构建通过：201 类、802 项，772 通过、30 跳过、零失败；离屏 GL 对比通过。详见 `docs/ICE-1.0.7-RENDERER-TEST-BUILD.md`。
- 后续实体场景精简：原 Mesh 已上传的 Lycanites VBO 命中省去完整索引检查和签名对象；删除或替换立即失效。模型部件成功恢复客户端数组状态后省去重复原生绑定。单位轴旋转减少归一化计算并保持浮点原始位一致。完整构建与真实 Lycanites 契约通过：197 个测试类、778 项测试，718 通过、60 跳过、零失败；离屏 GL 像素及状态恢复一致。详见 `docs/ICE-ENTITY-RENDER-CLEANUP.md`。
- 汇总两轮渲染热路径精简：绘制统计复用帧内对象并使用原始类型累计；稳定后端每 16 帧进行一次收益监测，首次配对测量保持逐帧；分位数计算只排序一次，减少不参与训练的地形层扫描和重复 GL 状态读取。
- 矩阵捕获后复用不可变快照；地形转换消除逐顶点缓冲区视图分配，并让测试直接覆盖生产转换函数；字体入缓存只复制有效前缀一次，缓存回放复用构造时的内容校验；删除矩阵读取和帧缓存中的冗余操作。
- Optimizer/Profiler Main/Core 统一更新为 `1.0.7`，Optimizer 客户端/服务端握手要求 `[1.0.7]`。局部 CPU 微基准与回归覆盖见两份精简报告；实际游戏 FPS 尚未测量。
- 本地重新构建的 19 个任务全部执行，196 个测试类、770 项测试中 708 项通过、62 项跳过，0 failure、0 error；重混淆、Main/Core 分包检查、四包版本元数据与 bundle 内嵌 JAR 哈希核对通过。

## 1.0.6 player-skull lookup isolation and renderer idle-path recovery - 2026-08-26

- 新增默认关闭的玩家头颅资料查询门 `allowIncompletePlayerSkullProfileLookup`，并把策略下沉到所有方块、物品栏/JEI、快捷栏、手持/掉落及佩戴头颅共用的 `TileEntitySkullRenderer` 皮肤缓存入口：已有 `textures` 的资料继续正常渲染，不完整资料在进入 `SkinManager`/CustomSkinLoader 前直接使用默认皮肤，且不调用 `TileEntitySkull.updateGameProfile`、不创建 resolver worker、不提交后台任务。显式允许查询后，现有 `skullProfileAsync` 仍可选择有界异步或原版同步行为。Optimizer/Profiler Main/Core 版本提升为 `1.0.6`，拒绝与正式 1.0.5 混装。
- 修复 1.0.5 稳定阶段的现代渲染负优化：OptiFine Region、pass 与 program 桥在后端休眠后直接零 token 旁路，正常路径保留并复用预分配的 ThreadLocal 状态；Particle、FBP、RenderLib、HUD、模型捕获、动画纹理及 Terrain 热钩子同样在终态停止候选工作。全部后端休眠时不再建立 FrameCoordinator、FrameStamp、逐帧 Query 或 Legacy GL island。
- GPU Query 环改为 O(1) 空闲槽栈与活动队列；环满后整帧退避，不再为每次失败扫描 64 槽。每个 `frame + pass + backend` 最多发出一个 Query，profile 淘汰改为固定帧桶；HZB 的地形提交与深度捕获合并为一个跨区间 Query，避免 tuple 去重后第二个 Query 被必然拒绝而使认证永久停滞。
- `WARMUP`、`OUTPUT_VALIDATE` 与 `PAIRED_MEASURE` 增加 600 帧无进展超时，现代测量臂连续 8 个不同帧没有候选工作时立即回到休眠 Legacy；严重中位数/P95 回归永久禁用更重负载重测，普通拒绝负载只在 600 帧冷却到期探测一帧，避免稳定 Legacy 仍永久进入热钩子。移除 ICE 对区块编译线程的硬编码双 Worker 和 `workers * 4` builder 限制，并让队列诊断同时统计 Dispatcher 与 `RenderGlobal.chunksToUpdate` 上游积压。
- 修正根级运行配置忽略规则误伤 Java `config` 包的问题，将此前只存在于本地构建树的 `IceConfig` 及其测试正式纳入版本控制，保证干净克隆可直接编译。隔离发布树的 20 个任务全部执行，195 个测试类、758 项测试为 0 failure、0 error；48 skipped 仅对应未提供的可选真实模组 JAR 或运行期样本。五个发布归档与前一轮构建逐字节一致。

## 1.0.5 ChunkAnimator-safe HZB visibility - 2026-08-22

- **兼容范围变更：** 从 1.0.5 起仅支持 RLCraft Dregora，不再支持原版 RLCraft。原版 RLCraft 用户请继续使用 1.0.4 或更早版本；由原版 RLCraft 模组组合引起的启动或注入冲突不属于 1.0.5 的支持范围。
- 修复 Dregora `ChunkAnimator-1.12.2-1.2.1` 与 HZB 静态区块边界的坐标冲突：`timeStamps` 中仍在动画的区块强制保持可见，Arena 将其从 multi-draw/MDI run 拆出并调用真实 `ChunkRenderContainer.preRenderChunk`，再补偿 region-local 原点；稳定区块继续批处理。模组不存在时零影响，实际 ABI 或运行探针异常时 fail-open。
- 普通 HZB 遮挡必须在连续两个独立深度发布中获得同一区块身份见证，同一发布的 SOLID/CUTOUT 多层不会重复累计；场景/几何换代会清空证据。确认表使用固定预算、无逐区块分配的身份表，预算不足时逐级缩容或只停止剔除，不再使整个现代渲染器初始化失败。
- HZB 对真实 `VboRenderList` 的压缩现在具有提交事务：只有 Arena 已接管或 GPU 提交已经开始才 commit；所有提交前拒绝和异常均恢复原对象身份、顺序与长度。新增回滚快照预算、异常契约与 `hzb_filter_rollbacks`、`hzb_filter_transaction_deferrals/failures` 等诊断。
- 新增真实 ChunkAnimator 1.2.1 JAR ABI 回归、动画兼容绘制字节码契约、稳定遮挡见证与列表事务测试。optimizer/profiler Main/Core 和 Forge 精确握手版本提升为 `1.0.5`，禁止与 1.0.4 混装。
- 连续两次 `clean build optimizerBundleZip` 的六个归档逐字节一致；每轮 20 个发布任务实际执行，194 个测试类、740 项测试为 0 failure、0 error。1.0.5 四包/optimizer 两包固定哈希脚本通过 PowerShell 语法、隔离旧版升级和第二次幂等复验。随后四包部署到真实 Dregora 客户端并以 `modernVisibilityHzb=true` 完成新 Session 验证：区块生成与远处闪烁恢复正常，ChunkAnimator 探针、运行失败和 HZB 列表事务失败均为零；实测同时确认旧 HZB 尚未测试真实候选、Terrain 所有权受固定 Arena 限制，后续进入独立 ICE 2.0 架构重构。

## 1.0.4 renderer qualification recovery and actionable diagnostics - 2026-08-22

- 修复真实 1.0.3 Session 中 Terrain 资格认证被固定 128 MiB Arena 饥饿的问题：无 ShaderPack 时只有认证工作负载 `SOLID` 能建立 Legacy twin 并竞争影子 Arena，CUTOUT/TRANSLUCENT 不再先占满预算；ShaderPack 顶点布局认证仍保留全部实际图层的严格双副本。新增 `terrain_shadow_qualification_skips` 以区分策略跳过与容量拒绝。
- 修复 TESR 被错误永久隔离：模型重认证只需要固定管线模型绘制状态和矩阵状态，旧代码却用还要求无关 FBO/PBO 全局状态的完整 snapshot 检查发布，导致三次合法重认证被误报为 `model GL state publication incomplete`。实体/TESR 现在按真实模型提交契约认证，仍不放松 draw-time 状态等价要求。
- 移除首次实机粒子遍历中会链接整套可选 CoreMod 依赖的合成 `Particle` 子类；运行期验证只检查真实实例提交所需的 BufferBuilder/VBO 字节边界，完整 vanilla billboard 等价性移入隔离测试。报告新增粒子直接异常及根异常的类型与紧凑消息，若仍有可选类缺失会给出具体类名而非只有 `NoClassDefFoundError`。
- 修复 HZB 几何代际与视图稳定性误耦合：区块上传仍严格淘汰旧/在途深度并以 scene serial 拒绝陈旧完成，但不再清空独立的连续精确视图历史。带源深度 oracle 的 GPU 缩减一旦成功发布便按每帧一次推进输出认证，不再额外等待下一帧相机与几何身份完全相同。新增 oracle 发布量及 `FIRST_OBSERVATION/VIEW_CHANGED/DUPLICATE_FRAME/FRAME_GAP/CAPTURE_ALLOWED` 逐原因计数。
- Entity 与 HUD 在本次实机中分别慢 11.483% 与 30.888%，因此保留收益门主动 Legacy，没有通过降低正确性或强制 GPU 接管掩盖反优化。版本提升为 `1.0.4`，禁止与已部署 1.0.3 使用相同版本号混用不同字节码。
- 连续两次 `clean build optimizerBundleZip` 的六个归档逐字节一致；每轮 20 个发布任务实际执行，189 个测试类、724 项测试为 0 failure、0 error。1.0.4 四包/optimizer 两包固定哈希脚本均通过 PowerShell 语法、真实 1.0.3 输入的隔离升级和第二次幂等复验；未部署到真实客户端或服务端。

## 1.0.3 early matrix Core ABI and mixed-version recovery - 2026-08-22

- 修复 1.0.2 启动画面崩溃：Core transformer 已经把 `GlStateManager` 的矩阵包装器改为调用 `EarlyMatrixStateTracker`，但该类仍只存在于尚未暴露给 LaunchWrapper 的普通 Main JAR，首次 `matrixMode` 因而触发 `NoClassDefFoundError`。矩阵跟踪器及全部内部类现在只位于 optimizer Core，并移除对 Main `FatalErrors` 的早期链接依赖。
- 新增真正隐藏 Main 运行时的 Core 隔离回归：在子加载器中定义并执行改写后的合成 `GlStateManager.matrixMode`，同时由发布分包检查硬性要求矩阵 ABI 的五个类只存在于 Core。版本提升为 `1.0.3`，禁止与已发布的 1.0.2 相同版本号混用不同字节码。
- 真实崩溃包还确认实例同时安装了 1.0.1 与 1.0.2 的 optimizer/profiler Main/Core 八个 JAR，造成重复模组入口和 transformer。1.0.3 客户端部署脚本会统一备份并替换全部 ICE 四包，避免只覆盖新文件却保留旧版本。
- 两次独立 `clean build optimizerBundleZip` 的六个归档逐字节一致；每轮 20 个发布任务实际执行，186 个测试类、701 项测试为 0 failure、0 error。真实混装八包的隔离部署、旧包备份、最终四包哈希和第二次幂等复验均通过。经用户明确授权，四个 1.0.3 JAR 已部署到真实 Dregora 客户端，四个 1.0.2 原件保存在 `rollback/client-Dregora-before-1.0.3-20260822-094517283`；其他模组、配置、Session 和存档未修改。

## 1.0.2 load-profiled renderer recovery and HZB preflight - 2026-08-22

- 实体与 TESR 收益认证不再由启动早期一个普通场景永久决定：按实体/方块实体数量建立 8 个对数负载桶，同一桶连续暖机 30 帧后才进入 ABBA；已拒绝桶保持 Legacy，只允许未见过且更高的负载桶在 600 帧冷却后重测，单代际最多 3 次。安全收益阈值仍为中位数至少提升 5%、p95 回退不超过 2%，没有把实测更慢的路径强行打开。
- Legacy/隔离后的 RenderLib 遍历不再让每个 ModelRenderer 部件进入缓存、状态重认证与逐原因计数；终态在遍历入口发布零分配快速门。Terrain 父后端回退时，MDI 与 Persistent Mapping 子认证立即暂停为明确 Legacy，避免长期饥饿与无效样本。
- HZB 在任何同步 GL 状态补查前先执行纯 CPU 连续视角预检；已有历史、捕获待完成或移动视角均不会查询驱动。地形上传失效在同帧且捕获边界之前安全合并，捕获后的变化仍严格推进 scene serial；新增几何变化、合并、场景失效及过期完成量诊断。
- Particle 实例着色器为支持 `GL_EXT_gpu_shader4` 的兼容驱动增加 GLSL 1.20 变体，避免 NVIDIA 对带旧固定管线 varyings 的 vertex-only GLSL 1.30 程序在链接阶段拒绝；最终是否启用仍由离屏像素等价自测决定。着色器/程序日志保留上限由 256 字符扩展为 4096，失败继续独立隔离。
- optimizer/profiler Main 与 Core、Forge 精确握手和发布文件统一提升为 `1.0.2`。连续两次空目录 `clean build optimizerBundleZip` 的六个归档逐字节一致；第二轮 186 个测试类、701 项测试为 0 failure、0 error，重混淆、Main/Core 分包、bundle 与固定 SHA-256 部署夹具均通过。

## 1.0.1 entity-density recovery and bounded path reuse - 2026-08-22

- 修复真实实体密集 Session 暴露的二次瓶颈：HZB 只有连续两个相同视角帧才捕获并在 Legacy terrain 下也能推进输出验证，避免移动时反复 reduction/readback；实体/TESR 将 GL 与矩阵状态分开重认证，同帧同失效序号只探测一次，提交前瞬时认证失败不再立即永久切回 Legacy；TESR 的 ABBA 指纹允许实体与方块实体计数的自然小幅抖动，但仍严格锁定维度、区域、视角、分辨率、天气、配置代际与纹理负载。
- 新增 `iceandfire-path-node-cache`：对 Dregora Ice and Fire 2.0.9 的 `ExperimentalWalkNodeProcessor` 严格验证 2 个 raw-node 与 12 个 block-state 调用点，只在一次同步 PathFinder 生命周期内用 primitive long key 复用结果；处理器/世界身份不匹配、调用图变化、缓存异常或生命周期异常均独立 fail-open，不跨 Tick、不缓存整条路径，也不把服务端权威世界读取异步化。
- 新增 Ice and Fire 合成调用图、搜索生命周期、嵌套处理器、世界身份隔离、实机 2.0.9 JAR 与 Core-only ABI 回归；注入接口只位于 Core，运行期桥只位于 Main，分包任务硬性禁止缺失或重复。optimizer 精确握手版本提升为 `1.0.1`，避免已部署 `1.0` 与本次不同字节码被误判为同版；两次独立 clean 发布构建逐字节一致，固定哈希部署脚本的首次与幂等夹具通过。

## 1.0 modern OpenGL hybrid renderer and audited release pipeline - 2026-08-21

- 将正式发布版本从已使用过的 `0.10.0` 提升为 `1.0`；optimizer/profiler Main 与 Core、Forge 精确握手范围、Gradle 产物名、部署脚本和安装文档统一使用同一版本，禁止 0.10 与 1.0 混装。
- 完整接入 FrameCoordinator、PassGraph、Legacy GL Island、能力自测、输出验证、在线 ABBA/收益回归状态机，以及 `OF_COMPAT_REGION`/`ICE_NATIVE` 双地形后端、保守 HZB、实体/TESR、粒子、动画纹理、HUD/字体与 ShaderPack 认证路径。
- hooks fatal、提交状态不确定时禁止 Legacy GL 重放、Context-loss 资源 abandon、Fence/Query/VBO/PBO/Display List 所有权和 ChunkSave Deflater native 生命周期均完成故障注入与尾审。
- 完成中断后的发布尾审：`ReportWriter` 的目录发布、ZIP/流关闭和原子移动现在保留 primary failure，并在 cleanup 中出现 `ThreadDeath`/`VirtualMachineError` 时正确提升 fatal；Profiler 统计窗口冻结完整字典，栈字典达到上限时稳定折叠而不越界。
- `CapabilityReport` 与 `optimizer-renderer.txt` 改为逐能力记录准备、认证、提交、回退及明确原因；FBO、MultiDraw/MDI、FBP、HZB 与生产 HZB 路径隔离并恢复 draw/read framebuffer、draw buffers、VAO/PBO、固定功能纹理单元、alpha/fog/stencil/dither/sRGB/rasterizer 等状态，无法精确恢复时拒绝候选路径。
- 修复真实 Session 暴露的现代渲染零命中：LWJGL 2 的 `glGetIntegerv/glGetBooleanv/glGetFloatv` 生成包装器统一要求缓冲区至少剩余 16 个元素；FBO 状态沙箱与启动/HUD 状态工作区现在为三类查询提供相互隔离的 16 元素视图，不会在 viewport、颜色掩码或颜色值捕获阶段被错误隔离。
- 修复能力自测通过后仍无法实际下放的三条链：MDI 的瞬时失败不再永久封死后续提交，HZB 在固定功能状态镜像缺口时进行有界重新认证，实体/TESR 的 `ModelRenderer` 捕获在后端完成决策前允许有界延迟发布；两个模型后端都不可用时立即丢弃待发布网格，避免只增加 CPU/内存而 GPU 零命中。
- 模型 VBO 缓存明确按资源/GL 上下文而非世界代际归属：换世界或维度保留暖缓存，资源包重载和 Context loss 清除。`optimizer-renderer.txt` 新增模型捕获/逐原因拒绝、Heap/Direct/GPU 预算、ResourceLedger 存活/退休/超时，以及 Legacy、ICE Native、OptiFine Region 的累计 CPU/GPU 时间与查询覆盖量。
- Profiler Core 新增低频常驻的首次喝药精确边界，无需开启全局深度模式即可分别记录 `item_use_finish`、`potion_item_finish` 及其间每个 Forge 事件监听器；它只观测原版同步语义，不把药水效果、实体状态、事件或网络同步错误地异步化/GPU 化。
- Timer Query 能力自测保留通用 8 ms 上限，但 Timestamp Query 单独允许最多 250 ms 让已排队 GPU 工作退休；轮询仍有严格边界，避免把正常异步结果误报为 `timer query timeout`。
- ShaderPack 只有在 program/permutation、顶点格式、状态捕获和输出验证全部认证后才接管；fatal 验证路径先释放 retained prepared state。HUD 的空提交或提交前安全失败回到原提交，提交结果不确定时禁止重复 Legacy 重放。
- OTG BO3/BO4 同步解析缓存以 canonical path、file key、size、mtime、SHA-256 和配置代际共同认证文件；首次或目录变更后才解析真实路径、读取属性与摘要，稳定热命中只规范化逻辑路径、排空 WatchService 并比较内存中的目录序列/配置代际，不再执行 canonical/toRealPath/readAttributes 或打开文件。缺失/稳定解析失败具有负缓存，命中返回深复制，反射构造 fatal 继续传播，发布前在同一代际锁内再次认证；WatchService 不可用时拒绝复用摘要并保留原 Map fail-open 行为。
- 区块 churn 报告补齐加载、卸载、保存和计划刻来源归因；增量卸载保存覆盖计划刻索引路径，避免把保存风暴笼统归为区块生成。
- ChunkSave 固定从一个安全 Worker 启动，只按实际队列、FILE_IO 等待与结果压力迟滞调节；不按处理器数、最大堆、CPU/GPU 型号或核类型静态分档。
- 修复真实 Dregora 启动画面加载 `FontRenderer` 时的 Core/Main 类加载边界崩溃：`FontRenderCacheAccess` 以及粒子、OptiFine VboRegion、Lycanites、Mo' Bends 的全部注入 ABI 现在只由 Core JAR 提供；新增无父加载器回归，证明改写后的字体类在 ABI 缺失时必然失败、Core ABI 可见时能够完成链接。
- reobf 后统一规范化 JAR entry 顺序和时间戳，manifest 时间从 `SOURCE_DATE_EPOCH` 派生；相同输入连续两次独立 `clean` 构建的 optimizer/profiler Main、Core、optimizer bundle 和 combined-dev 六个产物均逐字节一致，部署脚本固定校验最终 SHA-256。
- 使用 OptiFine G5、OTG 9.7、Forge SRG/Minecraft 映射和 Dregora 真实只读依赖执行完整矩阵：181 个测试类、674 项测试、0 failure、0 error、1 skipped（未额外提供 Better Foliage 运行期改写单类样本）；发布任务链、独立 manifest/重复 entry/类交集/早期 ABI/依赖重定位/bundle 哈希审计及临时隔离 `mods` 的首次与幂等部署均通过。
- 上述零命中与喝药探针修复后的当前 Dregora 实例矩阵为 182 个测试类、682 项测试、0 failure、0 error、8 skipped；跳过项只对应当前机器没有的 Xaero/Better Foliage 运行时单类，以及不能用 Dregora 新版 JAR 冒充的六项普通 RLCraft 旧版精确基线。两次独立 `clean` 发布构建的六个归档逐字节一致。
- 经用户明确批准，optimizer/profiler Main/Core 四个新 JAR 已原子部署到真实 Dregora 客户端；旧四包保存在 `rollback/client-Dregora-before-1.0-20260821-234005394`，其他模组、存档、配置与历史 Session 未修改。真实 OpenGL 画面 A/B、ShaderPack 实机图像认证、随机化 ABBA、new-chunk Frame/GPU P95/P99/1% low 与长时间 Fence/Query/RAM/VRAM soak 仍须在真实游戏环境验收，不能由自动回归结果替代。

## 0.10.0 portable compression, render guards and low-overhead recording - 2026-08-16

- 修正 0.9.4 的主要反优化：最新实际 Session 中动画纹理链出现数百次 `glFenceSync`，通用单级 `TextureUtil` PBO 会为小纹理反复进入驱动。该入口现在始终执行原上传；FoamFix 只有完整 mip 批次达到 256 KiB 才尝试 PBO，小批次和忙槽立即回退。区块 VBO 同样增加 256 KiB 下限，每次最多探测两个 Fence 槽，GPU 落后时不再遍历六槽。
- 所有注入热路径改用稳定 `OptimizationModule.ordinal()` 与单次 volatile operational bit mask；`ModuleCircuitBreaker` 的成功、失败和拒绝计数改用 `LongAdder`/CAS，状态真正变化时才重发 mask。客户端纯计算 Worker 改为 Agrona 有界 MPMC 专用线程，渲染队列降低对象与 `nanoTime` 检查频率。
- 新增 `vanilla-chunk-compression`：主线程仍生成完全相同的区块 NBT 快照，1–4 个按 CPU/堆自适应的有界 Worker 只负责序列化与 zlib Deflate，原 FILE_IO 线程按原 pending Map 顺序写 RegionFile。队列满、结果过大、世界代际变化、Accessor 缺失、关闭取消或异常时执行原压缩；取消排队任务会立即释放等待者，避免世界关闭死锁，并按实际 backing buffer 容量执行内存硬预算。
- 新增 `konkrete-locale-lookup`：`LocaleUtils.getKeyForString` 按语言 Map 身份建立资源代际反向索引，重复翻译值仍返回源 Map 的第一个 key；未知实现、重载竞争或异常调用保留的原反射与线性扫描方法。
- 新增 `forge-blockstate-direct-calls`：只在 OptiFine `ReflectorForge` / `StateImplementation` 的参数、Reflector 调用数量和控制流完全匹配时，以等价 Forge 虚调用处理区块光照与侧面遮挡。普通 Forge 已经直调时主动跳过，原方法被重命名保留为逐调用 fallback。
- 新增 SRPMixins 刷怪过滤连续编译路径与 Lycanites 方块成员索引；两者都保留原列表顺序、动态世界/配置读取和修改代际，未知结构只回退当前能力。
- Profiler 深度采样始终优先客户端/服务端主线程，Worker 每批最多四个并轮询；线程描述符与 ID 数组复用，CPU/分配统计使用 primitive counter table，并在 HotSpot 上按 ID 数组批量读取 CPU 时间与 allocated bytes。新增 GPU 驱动/同步、主动限帧、ICE 自身和世界生命周期归因，持续帧税、连续尖峰和单次尖峰分开报告，`SmoothSync -> sleep` 不再误判成计算热点。
- 实体范围查询与通用 Capability 缓存未强行上线：现有 RLTweaker/FoamFix 容器改写和 Forge 动态 attach/clone/换维度生命周期无法用一个通用 Hook 严格证明一致；在可验证生命周期出现前继续执行原逻辑，避免改变实体顺序或 capability 结果。
- 正式发布仍为四个互不重叠的 JAR：optimizer Main/Core 与 profiler Main/Core。Profiler 保持完全独立；optimizer 不建立 Session、不注册记录按键，profiler 不包含任何优化实现。
- 使用普通 RLCraft 与 Dregora 的实际 Forge SRG、OptiFine、FoamFix、Konkrete、SRPMixins、SRP、Lycanites、RenderLib、Better Foliage、Ice and Fire、Better Caves、OTG 等样本执行 `176` 项测试：`0` 失败、`0` 错误，`1` 项仅因没有额外传入运行期已改写的 Better Foliage 单类样本而跳过；`verifySplitJars`、重混淆与四 JAR 干净构建全部通过。

## 0.9.4 early texture bridge crash fix - 2026-08-16

- 修复 Dregora 客户端在初始化帧缓冲时崩溃：`TextureUtil` 已被 Core 转换，但当时普通 Forge 模组尚未进入 pre-init，旧注入会直接解析只存在于主 JAR 的 `FoamFixUploadBridge`，从而触发 `NoClassDefFoundError`。这不是显卡驱动、内存不足或 FoamFix 自身崩溃。
- 新增只随 optimizer Core JAR 加载的 `TextureUploadBootstrap`。Minecraft/FoamFix 在主运行时尚不可见时只会收到 `false` 并执行原上传；客户端 pre-init 完成运行时初始化后，再原子安装主 JAR 的两个 MethodHandle 委托。稳定热路径没有类名扫描或逐次反射调用。
- Core 缺失、主/Core 版本混装、委托签名不兼容或运行期异常时，该纹理能力只回退原版/FoamFix 路径，不再让 `TextureUtil.<clinit>` 失败；纹理参数、像素、mip 顺序、PBO 能力判断与最终画面保持不变。
- 新增 Core-only 隔离类加载回归：测试环境完全隐藏主 optimizer JAR 后定义并执行转换后的 FoamFix 上传类，确认启动期仍进入未修改的原实现；分包校验同时要求早期引导桥及其委托容器确实位于 Core JAR。
- optimizer / profiler 产物与 Forge 握手常量统一为 `0.9.4`。
- 使用普通 RLCraft 旧版目标、Dregora 新版目标、Forge 1.12.2 SRG 与 Core-only 启动夹具执行 `155` 项测试：`0` 失败、`0` 错误，`1` 项仅因没有额外传入运行期改写后的 Better Foliage 单类样本而跳过；正式重混淆、主/Core 分包、bundle 和早期桥归属校验全部通过。

## 0.9.3 portable Better Caves hot-gate fix - 2026-08-16

- 普通 RLCraft 新采样确认稳定阶段约 248–313 FPS、GPU 用时约 1.66–2.14 ms，卡顿主体位于单人集成服务器的 Better Caves、Recurrent Complex、Dynamic Trees、Lycanites 与区块保存链路，不是持续 GPU 饱和。进入世界时的 `Display.sync` 是客户端等待集成服务器；同期仍可出现数秒 GC 与大量新区块生成/保存。
- 修复 ICE 自身的热路径回退：`OptimizationModule.byId` 不再在每次模块开关检查时调用 `values()` 分配枚举数组并逐项执行 `equals/equalsIgnoreCase`，改为启动期构建的 O(1) 精确 ID 表与兼容枚举名表。规范模块 ID 的大小写语义、旧枚举名兼容和未知 ID 回退保持不变。
- Better Caves 的 `NoiseTuple`、`NoiseColumn`、`NoiseGen` 与 `CaveCarver` 共享门现在缓存稳定的 `ModuleCircuitBreaker` 引用，热循环只读取实时熔断状态，不再解析字符串模块 ID 或二次查询注册表。缓存的不是永久 boolean，因此配置关闭、结构不兼容或运行时熔断仍会立即回退原模组实现。
- 新增字节码性能回归测试，禁止模块查找重新引入 `values()`/`equalsIgnoreCase` 线性扫描，并禁止 Better Caves 热路径门重新调用字符串版 `OptimizerBridge.isEnabled`；普通 RLCraft Better Caves 2.0.4 真实 JAR 的 primitive 存储、深复制隔离和关闭回退测试通过。
- optimizer / profiler 产物与 Forge 握手常量统一为 `0.9.3`；这次只减少 ICE 状态检查开销，不更改洞穴噪声、随机数、结构生成、区块内容、保存顺序或画面结果。
- 使用普通 RLCraft Better Caves/Better Foliage/RenderLib/SRP 等样本、Dregora 目标 JAR 与 Forge 1.12.2 SRG 执行 `150` 项测试：`0` 失败、`0` 错误，`1` 项仅因没有额外传入运行期改写后的 Better Foliage 单类样本而跳过。

## 0.9.2 measured chunk-worker hotspots - 2026-08-16

- 最新采样显示稳定阶段约 34–38 FPS，GPU 用时约 14–15 ms，而整帧约 27–32 ms，瓶颈仍在 CPU 区块重建；Chunk Worker 中 OptiFine 动态光约占 24.2%，AO 调用链约占 55.4%，Rustic 扩展状态约占 17.6%，因此本版直接处理这些实测热点，不采用预生成、降画质或减少游戏逻辑。
- 新增 `optifine-dynamic-lights`：在 OptiFine 原有 50 ms 动态光更新边界复制不可变 primitive 快照，区块工作线程不再持有全局 `DynamicLightsMap` 锁，也不再为每个 AO 采样重复调用五个虚方法；96 个以上光源自动建立 8 方块空间索引。距离公式、15 级亮度、水下衰减、Clear Water 和更新时序与 OptiFine G5 保持一致，结构不兼容时调用保留的原方法。
- 新增 `rustic-lattice-state`：六方向邻居查询和 `canConnectTo` 判定仍由 Rustic 1.1.7 原方法执行，只把重复的不可变 `withProperty` 转换规范化，并复用 64 个与原坐标完全相同的 `AxisAlignedBB`。渲染、碰撞、粒子和寻路共同受益，模块也通过物理服务端分侧检查。
- Fermium/NormalASM 兼容从“检测到便整体跳过线程限制”改为后置限制：ICE 在 Fermium 的 worker 局部变量改写之后读取最终结果，并在其 builder 字段赋值之后收紧池大小；不替换 Fermium 的优先级或数量算法。典型 16 逻辑线程、足够堆内存的 `10 Worker / 100 Builder` 收敛为 `8 / 32`，其他 CPU/堆配置继续使用同一通用分档。
- FoamFix 动画纹理上传增加可靠的原版 `TextureUtil` 单级入口，避免 FoamFix 类在 ICE 晚期转换器注册前已加载时完全失效；可用时仍优先保留 FoamFix 批量 mip 入口。三槽 PBO 同时支持 OpenGL 3.2 核心 Sync 和 `GL_ARB_sync` 扩展，PBO 不支持、槽位忙、预算不足、数据过大或异常时立即执行原上传。
- 目标目录由 56 个唯一类、57 个能力项增至 61 个唯一类、62 个能力项；新增真实 OptiFine G5、Rustic 1.1.7、FoamFix 0.10.15、Forge SRG `TextureUtil`、Fermium 后置策略、核心/ARB PBO 后端、光照公式快照和 64 包围盒回归。所有新目标按方法签名和调用图放行，不要求特定电脑、CPU 核心数、显卡厂商、整合包名称或 JAR SHA-256。
- optimizer / profiler 产物与 Forge 握手常量统一为 `0.9.2`；客户端与服务端仍只要求 ICE optimizer 主 JAR 版本一致，不要求两端安装相同的客户端模组。
- 使用 Forge 1.12.2 SRG 与当前 Dregora 的真实 OptiFine/Rustic/FoamFix/SRP/Lycanites/Mo' Bends/RenderLib/RLFoliage/Ice and Fire/Better Caves/Quality Tools/Quark/Dynamic Trees/OTG 样本执行 `146` 项测试：`0` 失败、`0` 错误，`9` 项仅因未提供普通 RLCraft 旧版或 Xaero 可选 JAR 而跳过；正式重混淆、四 JAR 分包、optimizer bundle 和 `verifySplitJars` 全部通过。

## 0.9.1 capability-local compatibility - 2026-08-16

- `ChunkRenderDispatcher` 不再由一个原子适配器同时承担线程策略和 VBO 上传：目标目录现在允许同一类注册多个有序能力，转换器逐项串联；某一项结构失配只回退该项，后续独立能力继续尝试。Dregora/Fermium 改写构建器策略时，ICE 会保留其线程策略，同时仍可安装兼容的 VBO 上传 wrapper。
- 区块线程适配不再依赖固定的 `j * 10` 指令片段，也移除了 `availableProcessors()` 后最多 16 条指令的机器化距离限制；改为验证唯一构建器字段写入、初始化先后关系与 worker 局部变量。完整类 SHA-256 继续只作为审计信息，不参与放行。
- Chunk Worker 从固定最多 8 个改为 CPU 与 JVM 堆双重自适应：1–2 逻辑处理器使用 1 个，24–31 线程平台可到 12 个，32+ 可到 16 个；低内存 JVM 会进一步收紧，且永远不超过原实现算出的 worker 数。
- 区块 VBO staging 除 OpenGL 3.1 核心 `glCopyBufferSubData` 外，新增 `GL_ARB_copy_buffer` 后端；同步仍可使用 OpenGL 3.2 或 `GL_ARB_sync`。F3 会区分 `GL31-COPY` / `ARB-COPY`，任何能力缺失、槽位忙、预算不足或异常仍立即执行原 `glBufferData`。
- F3 `ICE Opt` 新增 `MISS`，显示已经观察到但至少有一项结构能力未安装的模块，避免不同电脑上把“Core 已加载”误认为全部补丁都生效。
- 目标目录为 56 个唯一类、57 个独立能力项；新增未知 SHA、无害指令距离变化、同类首项失败但后项成功、CPU/堆分档以及核心/ARB GPU 后端回归。
- 使用 Forge 1.12.2 SRG、Dregora 实际捕获类及当前 SRP/Lycanites/RenderLib/RLFoliage/Ice and Fire/Better Caves/Quality Tools/Quark/Dynamic Trees/OTG 夹具执行 `135` 项测试：`0` 失败、`0` 错误，`6` 项仅因未提供普通 RLCraft 旧版或 Xaero 可选 JAR 而跳过；重混淆、主/Core 分包和 bundle 校验通过。

## 0.9.0 portable vanilla chunk pipeline - 2026-08-16

- 新增 `vanilla-chunk-dispatch`：原版 `ChunkRenderDispatcher` 不再把全部逻辑处理器都交给 Chunk Worker；按 2/4/8/16+ 线程规模为客户端与单人集成服务器保留处理能力，最多启用 8 个 Worker。默认 `RegionRenderCacheBuilder` 队列从每 Worker 十个限制为四个，16 逻辑线程、约 9 GiB 堆的典型配置由 `16 Worker / 160 Builder` 收敛为 `8 / 32`，显著降低线程争用与 Direct Buffer 常驻量；原优先队列、区块任务与结果不变。
- 新增 `vanilla-chunk-sort`：`BufferBuilder.sortVertexData` 的 `Integer[]`、Comparator、TimSort 与循环切片改为 Chunk Worker 私有的 primitive 稳定归并排序和可复用原始顶点备份。距离公式、`Float.compare`/NaN 语义、相等四边形先后与最终顶点位逐 bit 保持一致；任何结构或运行条件不满足时调用保留的原方法。
- 新增 `vanilla-chunk-vbo-upload`：支持 OpenGL 3.1 + Sync 时，区块 VBO 使用六槽、每槽最多 16 MiB、受 GPU 硬预算约束的 staging buffer；CPU 上传到空闲槽后由 `glCopyBufferSubData` 在 GPU 命令队列复制到目标 VBO，并以 Fence 防止槽位提前复用。槽位忙、扩展缺失、数据过大、预算不足或异常时不等待，立即执行原 `glBufferData`。
- F3 将 `PATCH`（字节码已安装）和 `HIT`（优化分支确实运行）分开；`CORE` 明确显示 Core JAR 是否缺失，新增区块 Worker/Builder、已排序四边形、GPU 后端与上传/回退计数。缺少 Core JAR 时进入世界只提示一次，不再让用户把主 JAR 正常加载误认为底层补丁已生效。
- `ModuleCircuitBreaker.patchInstalled` 不再提前标记 `ACTIVE`；首次 `activate` 或 `recordSuccess` 后才进入实际命中状态。发布新增 bundle ZIP，内含主 JAR、Core JAR 与中英文安装说明，降低只下载一个 JAR 的误安装概率。
- 目标目录由 53 个增至 56 个，新增原版 `ChunkRenderDispatcher`、`BufferBuilder` 和 `VertexBuffer`；两个 CoreMod ABI 继续只存在于 Core JAR，并由分包检查阻止主/Core 重复类。
- 实际 Forge 1.12.2 SRG、Dregora SRP/Lycanites/RenderLib/RLFoliage/Ice and Fire、Better Caves、Quality Tools、Quark、Dynamic Trees 与 OTG 夹具共执行 `129` 项测试：`0` 失败、`0` 错误、`9` 项因未提供普通 RLCraft 旧版或 Xaero 可选 JAR 而跳过；三发布优化产物、重混淆、JVM 类定义与分包验证通过。

## 0.8.0 structural compatibility and measured world/combat hotspots - 2026-08-15

- 新增 `vanilla-save-tick-index`：只在一次同步 `ChunkProviderServer.saveChunks(true)` 内，按 WorldServer 计划刻集合的变更版本建立临时只读分区索引。每个区块得到的条目仍保持原 `TreeSet → pendingThisTick` 顺序，边界仍使用原版两格扩展；保存、事件、NBT 和世界写入顺序均不变，集合变更会在下一次查询前重建，重入或异常立即回退逐区块原扫描。
- 新增 `lycanites-spawn-scan`：真实 2.0.8.10 `BlockSpawnLocation` 保留原 Y/X/Z 扫描、流体判定、排序/RNG 和虚方法顺序；方块计数表按需分配并使用 primitive 值，只有精确基类、原版 World、双 surface/underground、标准 ArrayList 和非流体方块同时满足时，才复用同一位置刚读取的只读方块状态，其余情况执行原读取。
- Profiler 根因归因改为实际触发区间，并按服务端 Tick/客户端帧优先使用对应主线程；Netty selector、Windows selector native poll 和 `ThreadedFileIOBase + Thread.sleep` 明确识别为空闲旁证，不再压过真正的主线程 NBT、世界生成或渲染栈。
- 移除 RLCraft 2.9.3、Dregora 3.9、组件版本和 JAR SHA-256 运行门禁；旧 `strictPackLock` 配置字段只为配置兼容保留，不再拒绝补丁。已知类 SHA 仅用于审计，真正放行条件改为每个适配器的字段、方法描述符和精确指令图。
- 未审查 SHA 但结构兼容的目标类现在会正常转换；结构变化、桥接能力不完整或适配器异常时只保留该目标原字节码，不会全局关闭其他优化。开发磁盘输出仍默认关闭，组件诊断文件改为 `components-observed.properties` / `components-observed-server.properties`。
- Better Caves `NoiseTuple` 热存储从装箱 `ArrayList<Double>` 改为 `double[]` 并保留实时 `List<Double>` 兼容视图；`NoiseColumn` 的正常高度改用连续数组并提供深复制隔离，公开 Map 只在需要时物化。
- Better Caves `NoiseGen` 增加 64 槽完整坐标/高度角点列缓存，命中返回深复制；四组 `times + times + plus` 中间对象合并为一次等价 blend。Tuple/Column 任一 ABI 未成功安装时，整个噪声流水线自动回退原实现，避免部分转换导致链接错误。
- Better Caves `CaveCarver` 的逐列 `HashMap<Integer, Float>` 阈值改为连续 Map，阈值公式保持逐 bit 相同；不改变随机数调用、区块内容或世界写入顺序。
- Better Foliage + OptiFine 的自定义颜色开关读取由逐方块 Kotlin/Java Field 反射改为 `ClassValue` 缓存访问器；普通 Better Foliage 与 Dregora RLFoliage 的真实 JAR 均通过结构转换和 JVM 定义回归。
- Quality Tools 对普通非玩家、非马生物只在装备实际改变时重算属性，并每 140 Tick 强制复核；首次处理、玩家、马和装备变化时仍执行原逻辑。
- Quark 掉落物 age/lifespan 检测将两个装箱 `WeakHashMap` 合并为单个可变弱状态，同时保留异常 age/lifespan 变化后持续同步的原状态机。
- 目标目录由 43 个增至 53 个；新增 7 个 Better Caves、Better Foliage、Quality Tools、Quark 目标，以及 2 个原版同步保存目标和 1 个 Lycanites 刷怪扫描目标，并补充原始类型等价、深复制隔离、float 位等价、保存索引顺序/失效、主线程归因和未知 SHA 兼容回归。
- optimizer / profiler 发布版本统一为 `0.8.0`，客户端与服务端仍要求安装相同的 ICE optimizer 主 JAR；该握手只约束 ICE 自身版本，不限制 RLCraft 或其他模组版本。
- 本次构建以实际 Forge 1.12.2 SRG 和 Dregora Lycanites 2.0.8.10 执行 `123` 项测试：`0` 失败、`0` 错误，`19` 项仅因未传入其他可选模组 JAR 而跳过；重混淆、四发布 JAR 分包与 `verifySplitJars` 全部通过。

## 0.7.0 required dual-side optimizer runtime - 2026-08-15

- 移除 optimizer 的 `clientSideOnly` 声明，Forge 版本握手改为精确 `[0.7.0]`；客户端与专用服务端必须安装同一主 JAR 版本。
- 新增完全不引用 Minecraft 客户端类的 `OptimizerServerProxy` 与 `ServerOptimizerRuntime`，专服 preInit 会回放 CoreMod 补丁日志、检查服务端包锁并启动独立模块熔断。
- 模块目录增加物理 side 能力声明：专服只允许 CORE、SRP 寻路/目标搜索、Lycanites 寻路/注册表/效果、Ice and Fire 粒子暂存及三项 OTG/BO4 优化；全部渲染、GPU、区块网格、Xaero、Mo' Bends 与头颅模块强制关闭。
- 普通 RLCraft 与 Dregora 新增独立服务端包锁，只固定服务端真实目标所有者 3/5 个 JAR，避免把 Entity Culling、RenderLib、Mo' Bends、RLFoliage 等客户端组件误要求到专服；完整目标类 SHA-256 与精确调用图仍是最终安全门。
- `IceOptimizerLoadingPlugin` 改为注册双端 `IceOptimizerTransformer`；旧 `IceClientOptimizerTransformer` 仅作为测试与开发工具兼容代理保留。
- 服务端停止时显式关闭模块注册表；optimizer 仍不启动 profiler、不创建 Session、不逐 Tick 写盘，开发观察文件在专服使用独立 `pack-observed-server.properties`。
- 新增双端握手、分侧模块、服务端入口/公共桥无客户端类引用、四套 profile 选择和真实 Dregora 服务端目标 JAR 包锁回归；全部 `116` 项测试在真实目标参数下 `0` 失败、`0` 跳过。

## 0.6.5 Dregora OTG generation and async skull profiles - 2026-08-15

- Dregora 严格包锁新增实际 `OpenTerrainGenerator-1.12.2-v9.7.jar`：ModContainer 版本 `1.12.2-v9.5-R2`、JAR SHA-256 `099661c…9d3c`；锁定组件由 21 增至 22，精确目标类由 38 增至 43。
- `BO4.onEnable` 在模块可运行时跳过已解析 BO4 的冗余 `WriteWithoutComments` 回写；关闭、包锁失败或运行时桥接不可用时继续执行原 writer。
- `BO4.trySpawnAt` 在一次生成内复用第一份 `getBlocks()` 结果，消除第二套完整方块函数对象；不跨生成缓存会被随机方块选择修改的对象，保持 RNG、材质、元数据和生成顺序。
- `BO4Config.loadBlockArrays` 将逐方块 16×16 列前缀扫描替换为线程局部、按精确 `short[][]` 身份失效的 256 项前缀表。
- OTG 配置函数参数使用结果等价的低分配解析器；函数名 lowercase 使用最大 128 项、默认 Locale 变化即清空的 Caffeine 缓存。
- `LayerCustomHead` 的不完整玩家头颅资料改由单线程有界队列解析；渲染立即使用原输入/default skin，正负缓存、in-flight 和队列均有上限，断网不会退回渲染线程同步 Authlib 联网。
- 头颅解析器新增配置代际隔离：旧 executor 中未结束的网络结果不能污染重配置后的缓存，也不能移除新请求标记。
- 新增真实 OTG JAR、Forge 生产 SRG `LayerCustomHead`、解析等价性、BO4 列偏移、异步去重/负缓存/重配置代际和完整 22 组件 Dregora 包锁回归。

## 0.6.1 RLCraft Dregora compatibility and zero-development-write default - 2026-08-15

- 修复 optimizer CoreMod 将 `dev.rlcraft.ice.optimizer.*` 错误加入 transformer exclusion 导致 FermiumASM/Dregora 启动时找不到 `OptimizerRegistry` 的崩溃；CoreMod 现在只排除自己的 hooks 包。
- 新增 RLCraft Dregora 3.9 独立严格包锁，精确固定 DregoraRL、FermiumBooter、FermiumASM/FermiumMixins、EagleMixins、SRPMixins、Entity Culling、Phosphor 和全部已优化组件，共 21 个 JAR。
- 用真实 Dregora 运行时捕获类和 SRP 1.9.21、Lycanites 2.0.8.10、RenderLib 1.4.5、RLFoliage 2.4.2、Ice and Fire 2.0.9 原始 JAR 验证并加入精确类 SHA-256 白名单。
- Lycanites `ObjectManager` 适配器同时支持普通版 getter 的 lowercase 语义与 Dregora getter 的精确、区分大小写语义；两者都只消除重复 `containsKey + get` 探测。
- Ice and Fire 海蛇粒子适配器同时支持旧版 `new int[]{0}` 和 Dregora 2.0.9 的 `new int[0]` 拍击粒子调用图，不改变粒子参数或数量。
- 优化器开发磁盘输出默认关闭：不再自动创建/更新 `ice-optimizer/discovery` 或 `pack-observed.properties`。只有显式开启 `settings.developmentDiskOutput` 或 JVM 参数后才导出适配样本；已有文件保留但不会继续增长。
- 修正 optimizer 与 profiler 模组入口版本常量，全部发布产物统一为 `0.6.1`；构建校验额外要求 optimizer 主 JAR 包含 `OptimizerRegistry` 和两套包锁资源。

## 0.6.0 full client combat/entity optimization - 2026-08-15

- 将战斗优化从 SRP 扩展到 Lycanites、Mo' Bends 与 Ice and Fire；严格包锁由 14 个组件增至 16 个，精确目标类由 23 个增至 38 个。
- 为 Lycanites `TessellatorModel` 与 `VBOModel` 增加有界稳定分组 GPU 批处理；完整 key 包含网格身份、数组身份/长度、VBO、颜色/UV 原始位和 `VertexFormat`，三次热身、每组最多 8 个变体、全局最多 1024 个 Display List，并接入 GPU 硬预算与资源/GL 代际释放。
- 为 Lycanites Animator、`ModelObjPart`、`ModelObjAnimationFrame` 和三个模型基类消除恒等 GL 调用、Iterator 分配、重复字符串类型分派与 10 个逐帧 lowercase 调用；公开可变字段仍逐次验证，父级/offset/中心变换与动画调用顺序保持不变。
- 将 Lycanites `PotionEffects` 的 35 个常量效果查询映射为 20 个原子槽，并按目标实体类型复用附近实体 Predicate；不减少事件、实体 Tick、效果检查或附近实体扫描。
- 优化 Mo' Bends 公共 `ModelPart`，覆盖其接管的玩家、原版怪物和动物：缓存并逐次验证父链拓扑、按索引遍历子模型，并保持 `当前 pre → 父链 pre → 根到当前 local` 与原绘制顺序。
- 为 Mo' Bends Quaternion 增加按 x/y/z/w raw float bits 验证的实例矩阵缓存；Java 8 JVM 已实际定义改写类并执行缓存命中/变化重算回归。`LivingEntityData.calcClimbing` 在非梯子或已落地时避免三个无用方块状态读取，真正攀爬仍调用完整原判定。
- Ice and Fire Tabula 姿态循环把每部件五次 `getCube` 收敛为两个局部查询；海蛇粒子路径复用两个只读语义参数数组，不减少粒子数量、类型或顺序。
- 新增三组真实 RLCraft JAR 回归，覆盖 15 个新增目标的 SHA-256、ASM 调用图、Java 8 类定义和 Mo' Bends 四元数实际执行；全套回归为 `OK (81 tests)`。
- 所有模块可独立关闭并 fail-open；不删实体、不跳 Tick、不降 AI 频率、不改变碰撞、寻路、事件、动画、绘制顺序或画面内容。

## 0.5.0 SRP/Lycanites combat and model batching - 2026-08-15

- 将 SRP 静态网格优化从 `ModelKirin` 扩展到 13 个真实热点模型；逐类锁定 SHA-256、渲染入口和精确 `ModelRenderer.render` 调用数。
- SRP 批处理改为自适应动态关节模型：每个批次根关节的实时位移、旋转点和旋转角仍由原动画驱动，只合并连续稳定至少四次且不少于三个可见节点的分支。
- 每次 GPU 提交前验证全部批处理后代的原始 float 位、显隐、compiled、Display List ID、子节点身份/顺序和 scale；任一漂移当次立即精确遍历原树，并冷却 40 次调用后重试，避免战斗动画反复编译。
- SRP `EntityParasiteBase` 注入行为等价的 ground navigator，在单次 `PathFinder` 生命周期内复用 `WalkNodeProcessor` 节点分类；缓存不跨寻路、不跨 Tick、不保存路径结果。
- SRP `EntityAINearestAttackableTargetStatus` 将只为读取第一个元素而进行的完整排序替换为稳定线性最小值选择，相等候选仍保留原列表先后语义。
- Lycanites `CreatureNodeProcessor` 在一次搜索内缓存 2 个原始节点类型调用和 14 个方块状态调用；支持嵌套上下文，生命周期失配或缓存错误时独立回退。
- Lycanites `ObjectManager.getEffect/getBlock` 消除 `containsKey + get` 的重复 HashMap 探测；模块关闭时仍执行原双探测逻辑。
- 严格包锁新增 Lycanites Mobs `2.0.8.9`，锁定组件增至 14 个、精确目标类增至 23 个；新增真实 SRP/Lycanites JAR 的 SHA、ASM、调用图和 JVM 定义回归。
- 所有新增优化不删实体、不跳 Tick、不降低 AI 频率、不改变寻路结果或模型画面；远程服务器 AI 不在客户端模组作用范围内。

## 0.4.0 split runtime and hidden optimizer UI - 2026-08-15

- 将旧合并版拆成 `iceoptimizer` 与 `iceprofiler` 两个 Forge 模组，版本统一为 `0.4.0`。
- 构建现在生成 optimizer main/core 与 profiler main/core 四个正式 JAR；发布校验会拒绝重复 class、越界包、错误入口或混装 transformer。
- `IceProfilerLoadingPlugin` 只注册只读性能探针，新增 `IceOptimizerLoadingPlugin` 独立注册 RLCraft 精确优化 transformer 与发现目录。
- 优化器主 JAR 不再包含采样、报告、命令、F8/F9/F10、诊断 HUD 或 Dashboard；只安装 optimizer 两个 JAR 时不会启动记录器或创建 Session。
- 优化器常规画面保持完全隐藏，只在打开原版 F3 时于右侧显示两行包锁、可运行模块数和有界队列占用；可通过 `display.showF3Summary` 关闭。
- Profiler Dashboard 和客户端命令移除全部 optimizer 链接，客户端主命令更名为 `/iceprofilerclient`，兼容别名保留 `/iceclient` 与 `/icec`。
- 服务端/集成服务器记录器命令更名为 `/iceprofiler`，保留 `/iceperf` 与 `/iceprofile` 别名。
- 新增 F3 摘要、独立配置默认值、双 LoadingPlugin 隔离与四 JAR 内容验证测试；真实 Better Foliage 2.3.3 回归通过。

## 0.3.0 runtime hardening - 2026-08-15

- 修复单次捕获被触发前样本直接填满 12000 容量的问题：触发前最多占 40%，优先保留最接近触发时刻的样本，剩余容量保证触发后窗口。
- 新增按线程角色加权的有界样本保留，客户端/服务端主线程不会再被大量 Chunk Worker 样本挤出；报告同时记录前后样本数、实际时间覆盖与丢弃数。
- 根因分析与 `stacks.folded` 排除处于 `WAITING/TIMED_WAITING` 且停在 park、队列 take/poll、select 等路径的空闲 Worker，原始二进制捕获仍保留这些样本。
- JVM 堆、GC 与 `getProcessCpuLoad` 改由独立最低优先级线程缓存采集，客户端/服务端游戏线程每秒只读取不可变快照；GC 增量保持单消费者语义。
- 区块渲染队列指标改为优先解析 `ChunkRenderDispatcher.getDebugInfo()`，并对变换后的字段层级与任意 `size()` 队列提供重试式反射回退，不再因一次失败永久显示 `-1`。
- 严格包锁增加独立、不可逆的本次启动拒绝状态；晚加载的 `targetObserved`、`patchInstalled`、`activate` 与 `recordSuccess` 均不能重新启用外部补丁。
- 包锁版本比较规范化 Minecraft `1.12.2-` 前缀，并按目标 JAR 实际元数据修正 OreLib、Dynamic Surroundings、DSHuds 与 RLMixins 版本；13 个锁定组件仍必须全部通过 JAR SHA-256。
- 审查并接纳 Better Foliage 经当前 CoreMod 链变换后的 `AoFaceData` SHA-256，同时加强 AO 参数数据流校验；真实运行时 class 已通过 ASM 变换与 JVM 定义测试。

## 0.3.0 - 2026-08-14

- 将工程扩展为 `ICE RLCraft Client Runtime`，保留全部自动诊断功能。
- 新增客户端专用工作池、世界/资源/GL 代际取消和有界 Agrona MPSC 渲染提交队列。
- 新增堆、Direct、GPU 硬预算，接入 Caffeine、Agrona 与 LZ4，并在最终 JAR 中私有重定位。
- 新增 RLCraft 组件版本/JAR SHA-256 包锁、完整类指纹目录和未知目标发现导出。
- 新增每模块状态机、错误熔断和 F10 优化状态面板。
- 新增独立 `IceClientOptimizerTransformer`；实际目标 JAR 缺失时严格保持原字节码。
- 新增优化内核、包锁、压缩、预算、队列和转换器回退测试。
- 固化当前 RLCraft 客户端的 SRParasites、FoamFix、RenderLib、XaeroLib、Xaero Minimap、Xaero World Map、RLTweaker、OreLib、Dynamic Surroundings、Dynamic Surroundings HUDs、RLMixins、Better Foliage 与 Dynamic Trees 版本/JAR SHA-256。
- 新增 SRParasites 1.9.11 `ModelKirin` 精确适配器：把 144 节点静态后代树的 Java/JNI 矩阵与 `glCallList` 提交合并为一个外层 Display List，同时保留根节点逐实体动画。
- SRP 路径逐次校验后代变换、可见性、子节点顺序、原 Display List ID 与 scale 原始位；任一状态漂移、预算拒绝、类哈希变化或异常都回退原 `ModelRenderer.render`。
- 新增 SRP 合成调用图、真实 JAR SHA/ASM/JVM 定义和纯树快照回归测试；两个渲染入口必须各有且仅有一个根调用。
- 代际计数读取改为零分配原子直读，避免 SRP、FoamFix 和 Xaero 热路径仅为读取 GL 代际反复创建 `EpochToken`。
- 新增 FoamFix `uploadTextureMaxMips` 精确适配器：每次调用只设置一次纹理参数，合并 mip 暂存，使用三槽 PBO + Fence；槽位忙或预算不足时无等待回退 Direct Buffer。
- FoamFix 优化在红蓝立体模式、未知类/JAR、预算拒绝和运行时错误时完整回退原方法，并增加合成字节码测试及真实 JAR 可选集成验证。
- 新增 Xaero World Map `TextureUploader` 精确适配器：保留原上传对象、池化、预算、队列和顺序，将初始化 2560 次 `glFinish` 同步基准替换为 32 对非阻塞 GPU Timestamp Query。
- Xaero 只读取已经 available 的查询结果，保留原 512/256 样本目标、默认估计和同步原版回退，并验证真实 JAR 调用图及 JVM 类定义。
- 新增 RenderLib `processTileEntities` 精确适配器：用受 Heap 硬预算约束的可复用 Agrona 成员表消除批量方块实体合并中的 `pending × loaded` 扫描。
- RenderLib 对自定义相等语义、小列表、预算拒绝、重入和列表异常变化保留原 `List.contains`，同时保持原方块实体注册、区块更新和位置读取顺序。
- 新增 OreLib 3.6.0.1 `OpenGlState` 精确适配器：Dynamic Surroundings 常规状态快照由 16 次同步驱动查询降为 3 次，其余 13 项读取 `GlStateManager` Java 缓存。
- OreLib 路径始终保留 blend、blend equation 与当前纹理单元三个驱动哨兵，并在首次及每 32 次快照执行完整真值校验；任何缓存不一致或反射映射失败立即永久回退该模块的原 16 次查询。
- 新增 OreLib 合成调用图、真实 JAR/类 SHA、ASM/JVM 定义、缓存映射、模块关闭、真值失配与反射失败回归测试。
- 新增 Better Foliage `AoFaceData` 精确适配器：复用每个 Chunk Worker 私有六面 AO 对象中的 `float[12]` 与 `BitSet(3)` 暂存，不改 vanilla AO 调用、数值、方向与写入顺序；关闭模块时保留原分配。
- 新增 Dynamic Trees `pollConnections` 精确适配器：同一线程对同一 baked model、半径和不可变扩展状态进行重复面查询时复用只读 `int[6]`，首次查询仍完整读取六个连接属性。
- 新增两条区块网格路径的类/JAR SHA、调用图变化拒绝、配置关闭、复用/清空语义、真实 JAR ASM 与 JVM 定义测试。
- 修复独立 CoreMod 在 Forge 启动早期直接链接主 JAR `ProbeBridge` 导致的 `NoClassDefFoundError`；两个转换器现在可在主运行时尚不可见时独立初始化。
- CoreMod 使用本地 SHA/探针 ABI 和可重放补丁日志，主运行时初始化后再反射同步模块状态；构建脚本禁止 hooks 源集重新依赖 main 输出，并增加隔离类加载回归测试。

## 0.2.2 - 2026-08-14

- 自动卡顿捕获默认静默，不再向聊天框反复发送捕获完成提示。
- 新增 `client.silentAutomaticRecording` 配置；旧配置升级后也会默认静默。
- F8/F9 主动操作反馈、HUD、F10 Dashboard 和后台导出保持不变。

## 0.2.1 - 2026-08-14

- 默认改为自动卡顿事件会话，无需手动按 F9。
- 自动回填触发前 15 秒的时间线与线程栈，并记录触发后 5 秒。
- 后置窗口安静 2 秒后自动关闭并后台导出。
- 自动报告最短间隔 30 秒，冷却期间的新卡顿继续聚类，避免报告文件爆发增长。
- F8 改为可选事件备注，F9 保留为手动长录制，F10 实时面板及最近根因在自动导出后继续保留。

## 0.2.0 - 2026-08-14

- 将工程从主动区块优化器完整重构为只读的 ICE Profiler。
- 删除区块提前生成、地区文件预热、卸载节流和客户端线程优先级修改。
- 加入固定内存预算、每秒聚合、环形缓冲、调用栈字典去重和重复卡顿聚类。
- 加入客户端帧/Tick、服务端 MSPT、维度 Gauge、区块事件、JVM/GC/CPU、线程 CPU/分配、渲染队列、GPU timer query 和 Netty 旁路计数。
- 加入绝对阈值与中位数/MAD/倍率组合的自动卡顿触发，以及前 15 秒、后 5 秒捕获窗口。
- 加入世界生成、区块 I/O、实体、方块实体、AI、碰撞、事件、网络、渲染、GC 和锁竞争根因分析。
- 加入 Forge 模组/JAR 归属、中文证据、置信度与针对性建议。
- 加入 `.icecap`、中文摘要、CSV、JSON、folded stacks、自包含 HTML 和 ZIP 报告，以及 Session 自动清理和报告对比。
- 加入 F8/F9/F10、HUD、Dashboard、服务端命令和客户端命令。
- 加入独立可选 `ice-profiler-hooks` CoreMod，提供签名/指纹校验和 fail-open 精确计时探针。
- 加入核心数据结构、分析、探针、报告和 ASM 转换测试。

## 0.1.0 - 2026-08-10

- 初始主动优化器实验版本；相关主动行为已在 0.2.0 中移除。
