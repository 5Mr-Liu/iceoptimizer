# ICE 1.4.4 · 寄生虫寻光修复

修复了寄生虫寻找光源时可能导致专服崩溃的问题。感谢 [Nischhelm](https://github.com/Nischhelm/RLCraftParasited/issues/50#issuecomment-8217376986) 的反馈！

我在得雷演化专服上开了寻光功能，寄生虫自己找到了两块萤石，先拆近的，再拆远的。

客户端和服务端都换上新版 JAR 就行。如果之前关掉了 ICE 的 `srpLightSearch`，现在可以重新打开了。

---

Fixed a crash that could happen on dedicated servers when parasites searched for light sources. Thanks to [Nischhelm](https://github.com/Nischhelm/RLCraftParasited/issues/50#issuecomment-8217376986) for reporting it!

I tested it on a Dregora Parasited server with light targeting enabled. The parasite found and broke two glowstone blocks on its own, starting with the closer one.

Just replace the JAR on both the client and server. If you turned off `srpLightSearch` as a workaround, you can turn it back on now.
