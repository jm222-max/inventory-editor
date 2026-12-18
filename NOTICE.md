# NOTICE — 来源与致谢

本模组（Inventory Editor）是面向 **Minecraft 26.1.2 / NeoForge 26.1.2.130** 的独立实现，
以 MIT 许可证发布（见 [LICENSE](LICENSE)）。

## 灵感来源

功能与交互思路参考了早期 Minecraft 1.7.10 模组 **All-U-Want 2.1**（作者 mister_person）：

- 原帖：<https://www.minecraftforum.net/forums/mapping-and-modding-java-edition/minecraft-mods/1288788-all-u-want-create-and-edit-items-entities-spawners>

本项目**没有使用** All-U-Want 的源代码、字节码、语言文件、贴图、模型或其它资源，
也没有把它的代码片段移植进来。两者的实现基于完全不同的 Minecraft / Forge 版本
（1.7.10 Forge vs 26.1.2 NeoForge），API、类结构、界面绘制与数据组件均为重新编写。
参考的只是“物品编辑器应该有哪些功能”这一类思想，例如：

- 可编辑物品类型、名称、Lore、数量、修复成本、不可破坏、染色
- 可编辑附魔、药水效果、属性修饰符、烟花
- 物品 / 附魔 / 药水效果 / 属性的可搜索列表、收藏与最近使用

本项目与 All-U-Want 的作者没有任何隶属或背书关系，也未使用其名称作为模组名。

## 关于示例模组的授权条款

All-U-Want 原帖的授权条款中写明（意译）：

- 允许为私人用途反编译或修改本 MOD；
- 公开分发修改版本（modified versions）需要事先取得作者书面许可。

本项目不是 All-U-Want 的修改版：它不包含对方的代码或资源，是为新版本 Minecraft 从零编写的
独立实现。如果你是该作品的作者并认为本项目的任何表述不妥，请通过 issue 联系我们，
我们会及时调整。

## 第三方组件

编译与运行依赖 Minecraft、NeoForge、FancyModLoader、Mixin 等第三方组件，
它们各自遵循自身的许可证；本仓库不包含这些组件的二进制文件（构建时从本地游戏安装读取）。
