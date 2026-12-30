# Third-party notices

The ICE RLCraft Optimizer main JAR embeds and privately relocates the following libraries:

| Library | Version | License | Upstream |
| --- | --- | --- | --- |
| Agrona | 1.17.1 | Apache License 2.0 | https://github.com/real-logic/agrona |
| Caffeine | 2.9.3 | Apache License 2.0 | https://github.com/ben-manes/caffeine |
| lz4-java | 1.8.0 | Apache License 2.0 | https://github.com/lz4/lz4-java |
| ASMUtil (instruction builders) | 2.8.1 | MIT | https://github.com/Meldexun/ASMUtil |

Their names and package locations may be changed inside the release JAR to avoid conflicts with other Minecraft mods. No ownership of these third-party projects is claimed.

Apache License 2.0: https://www.apache.org/licenses/LICENSE-2.0

ICE includes `listOf(AbstractInsnNode...)` and `listWithLabel` from
[ASMUtil.java at 849ab03](https://github.com/Meldexun/ASMUtil/blob/849ab03066efc6fefc3581c8d082aeebcdc5b227/src/main/java/meldexun/asmutil2/ASMUtil.java).
These two methods are compiled under `dev.rlcraft.ice.hooks.asmutil2` using Forge's ASM.
The [MIT license](src/hooks/resources/META-INF/LICENSE-ASMUtil.txt) is included in the optimizer JAR as `META-INF/LICENSE-ASMUtil.txt`.
