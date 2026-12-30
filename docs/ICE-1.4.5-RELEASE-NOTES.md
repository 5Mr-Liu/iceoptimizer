# ICE 1.4.5 · 按模组开关补丁与专服寻光修复

现在可以按模组关闭 ICE 补丁了。在 `config/ice-optimizer.cfg` 里把 `B:srpPatches` 改成 `false`，重启后 ICE 就会跳过所有寄生虫相关补丁，包括 SRPMixins。只想关掉寻光优化的话，单独设置 `B:srpLightSearch=false` 就行。

这次也修复了寄生虫寻找光源时可能导致专服崩溃的问题。感谢 Nischhelm 的反馈和建议！

从 1.4.3 升级，客户端和服务端都换上新版 JAR 即可。用到的 ASMUtil 方法已内置，不用额外安装。

---

You can now turn off ICE patches by mod. Set `B:srpPatches=false` in `config/ice-optimizer.cfg` and restart to skip all SRP patches, including SRPMixins. To turn off just the light search optimization, use `B:srpLightSearch=false` instead.

This update also fixes a dedicated server crash that could happen when parasites searched for light sources. Thanks to Nischhelm for the report and suggestions!

To upgrade from 1.4.3, replace the JAR on both the client and server. ICE includes the ASMUtil methods it uses, so there’s nothing extra to install.
