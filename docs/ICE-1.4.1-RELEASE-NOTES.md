# ICE 1.4.1 · 区块保存兼容性修复与告警

**使用 ICE 1.4 和 Worldgen Mixins 1.0.5 的玩家，建议在下次进入世界前升级。** 两者同时启用计划刻索引时，ICE 1.4 可能无法保存区块，导致重进后方块消失、箱子回档或已探索的区块重新生成。

[下载优化器 JAR](https://github.com/5Mr-Liu/iceoptimizer/releases/download/v1.4.1/ice-rlcraft-optimizer-1.4.1.jar) · [下载含安装说明的 ZIP](https://github.com/5Mr-Liu/iceoptimizer/releases/download/v1.4.1/ice-rlcraft-optimizer-bundle-1.4.1.zip) · [SHA-256 校验值](https://github.com/5Mr-Liu/iceoptimizer/releases/download/v1.4.1/SHA256SUMS.txt)

## 本次修复

- 保存区块时，ICE 会检查待执行队列和当前刻列表。只要其他模组替换了其中一个集合，ICE 就使用整合包原有的查询逻辑，避免类型转换异常。其他优化继续生效。
- 每次启动首次切换时，日志会记录“ICE 检测到外部计划刻集合”和两个集合的实际类型。这条信息表示兼容查询已生效，无需关闭优化。
- 新增区块保存失败告警。服务器在 **10 秒内检测到 3 次失败**时，会向在线玩家发送红色提醒，两次提醒至少间隔 30 秒。单人退出时未能发出的提醒会在返回菜单后显示。

## 升级

1. 完全退出游戏和服务端，**备份存档与配置**。将旧版优化器移出 `mods`，放入 `ice-rlcraft-optimizer-1.4.1.jar`。如下载 ZIP，请先解压。联机时客户端和服务端都升级到 1.4.1。
2. 保留现有配置。如果曾为规避该冲突而关闭 `vanillaSaveTickIndex`，现在可以恢复为 `true`。Worldgen Mixins 的 `pending_tick_lookup` 可保持开启。
3. 在存档副本中放置方块、修改箱子内容，正常保存退出后重进核对。升级无法补回此前未写入磁盘的内容。已丢失的建筑或物品请从正常备份中恢复。

## 收到保存失败告警时

先暂停建设和探索，保留最近一次正常备份及 `logs/latest.log`、`logs/debug.log`。在日志中搜索“ICE 区块保存失败”查看区块坐标。首次失败和达到提醒阈值时会附带异常堆栈，可据此排查磁盘空间、写入权限或模组冲突。

## 得雷演化实测

在 [Dregora Parasited Dec29-2026#2](https://github.com/Nischhelm/RLCraftParasited/releases/tag/Dec29-2026%232) 单人世界中同时开启两个索引，正常测试记录到 **0 次区块保存失败**。村庄生成完成后，卸载区块、返回村庄并保存重进，检查范围内的 81 个区块均保留，箱内 13 颗钻石及标记方块均在。

在独立存档副本中模拟 3 次保存失败，第三次触发 1 条聊天告警。恢复保存后重进，箱内 23 颗钻石和新增的青金石块均保留。故障副本中另有 4 列村外石质地表高度下降，原因未确认。本轮未复现整座村庄变平，也未单独实测多人专用服务器。

[源码与测试记录](https://github.com/5Mr-Liu/iceoptimizer/releases/download/v1.4.1/ice-rlcraft-optimizer-1.4.1-source-and-build.zip) 中的 `evidence/TEST-REPORT.md` 包含存档对比、故障注入结果和测试范围。
