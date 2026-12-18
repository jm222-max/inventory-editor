# Inventory Editor — Minecraft 26.1.2 / NeoForge 26.1.2.130

在物品栏或任意容器界面**右键槽位**，即可在物品栏保持开启的情况下打开物品编辑器：
修改物品类型、显示名称、Lore、数量、修复成本、不可破坏、染色，
并编辑附魔、药水效果、属性修饰符与烟花。

面向 **Minecraft 26.1.2 / NeoForge 26.1.2.130 / Java 25**，模组版本 1.3.0。

> 本仓库是 Inventory Editor 的 26.1.2 版本（独立实现）。
> 功能与交互设计参考了 All-U-Want 2.1，未包含其代码或资源，详见 [NOTICE.md](NOTICE.md)。

## 功能

- **右键槽位打开编辑器**：物品栏 / 容器界面均可；**手持物品时右键回归原版**（放下 / 拆分），不误触发
- **物品 ID 实时检索**：下拉候选带 **16×16 物品图标 + 本地化名称**，支持 ↑↓ / Tab / Enter
- **物品浏览**：关键字过滤、滚轮翻页，左键选中、右键收藏，带「全部 / 收藏 / 最近」页签
- **附魔 / 药水效果 / 属性可检索列表**：可按注册名、名称、中文解释检索；附带中文解释
- **附魔 / 存储附魔**（附魔书）双目标，等级 1–255
- **药水效果**：`potion_contents` 自定义效果（ID / 时长 / 等级），保留原有基础药水与颜色
- **属性修饰符**：属性 + 数值 + 运算方式（加算 / 乘算）+ 生效槽位
- **烟花**：`fireworks`（火箭：飞行时长 + 多个爆裂）与 `firework_explosion`（之星）双模式
- **显示名称**（`&` 颜色代码）、**Lore**（`|` 分隔多行）、**数量** 1–99、**修复成本**、
  **不可破坏**、**染色**（十六进制或 16 种预设色）
- **清空槽位**；收藏与最近使用记录持久化到 `config/inveditor/`
- **物品栏全程开启**：编辑器与所有子界面都通过 NeoForge 的 `pushGuiLayer` / `popGuiLayer`
  叠加在物品栏 / 容器界面之上；应用、清空、取消、Esc 只弹出编辑层，回到仍开启的物品栏

## 操作方式

| 操作 | 效果 |
| --- | --- |
| 物品栏 / 容器界面**右键**格子 | 打开该格子的物品编辑器（图层叠加，物品栏保持开启） |
| 右键**空格子** | 打开编辑器，物品 ID 框留空；填入有效 ID 后点「应用」即在该格生成物品 |
| 鼠标上**拿着物品**时右键格子 | 放行给原版：放下 / 拆分物品，不触发编辑器 |
| 点击「应用」/「清空」/「取消」/ Esc | 只关闭编辑层，回到仍然开启的物品栏 / 容器界面 |

主编辑界面字段：

| 控件 | 说明 |
| --- | --- |
| **物品 ID** | 实时检索全部物品，带图标 + 名称下拉；支持中文名搜索 |
| **浏览** | 物品检索界面（关键字过滤 / 滚轮 / 左键选中 / 右键收藏 / 全部·收藏·最近） |
| **☆ / ★** | 收藏当前物品 ID |
| **显示名称** | 支持 `&` 颜色代码（例：`&c&l超强剑`） |
| **说明** | 用 `\|` 分隔多行，灰色样式 |
| **数量** | 1–99，右侧实时预览物品图标与名称 |
| **修复成本** | `repair_cost`，留空表示移除 |
| **不可破坏** | `unbreakable` 开 / 关 |
| **染色** | `dyed_color`：十六进制输入或 16 个染料预设色 |
| **附魔 / 药水 / 属性 / 烟花** | 各子编辑器，均支持 `浏览` 可检索列表（附魔 / 药水 / 属性） |
| **应用 / 清空 / 取消** | 写回服务端 / 清空槽位 / 放弃 |

## 目标版本

| 组件 | 版本 |
| --- | --- |
| Minecraft | **26.1.2** |
| NeoForge | **26.1.2.130** |
| Java | 25 |
| 模组版本 | 1.3.0 |

## 构建

**本仓库不使用 Gradle / ModDevGradle**，而是用本地已安装的 26.1.2 运行库直接 `javac` 编译：

1. 需要本机有 **PCL2**（或其它启动器）安装的 **Minecraft 26.1.2 + NeoForge 26.1.2.130** 实例
   （即 `versions\<实例名>\<实例名>.json` 以及 `libraries\net\neoforged\...`）。
2. 需要 **JDK 25**。
3. 本机网络无法访问 `maven.neoforged.net`，且 bmclapi 镜像缺少 neoform 26.1.2-1 数据，
   ModDevGradle 无法生成 minecraft-patched；因此脚本直接读取本地运行库。

```powershell
# 在仓库根目录
powershell -ExecutionPolicy Bypass -File .\build.ps1

# 指定 PCL2 的 .minecraft 目录 / 版本实例名 / JDK
powershell -ExecutionPolicy Bypass -File .\build.ps1 `
    -PclMcDir 'D:\PCL2\.minecraft' `
    -VersionId  '26.1.2-NeoForge_26.1.2.130' `
    -NeoForgeVersion '26.1.2.130' `
    -JdkHome 'C:\Program Files\Java\jdk-25.0.5.1'
```

- `-VersionId` 留空时，脚本会在 `versions\` 下自动查找 `--fml.neoForgeVersion` 等于
  `-NeoForgeVersion` 的实例（例如 `26.1.2-mod测试_26.1.2.130`）。
- 产物：`build/libs/inveditor-1.3.0-mc26.1.2.jar`。
- **注意**：`build.ps1` 带 UTF-8 BOM，供 Windows PowerShell 5.1 正确识别中文
  （默认版本 ID 可能含中文）。修改脚本后请保持 BOM。
- 生成的 `neoforge.mods.toml` 必须是无 BOM 的 UTF-8，否则 FML 会报
  `Invalid bare key: '?license'`；脚本已处理。

### 编译 classpath

- `libraries\net\neoforged\minecraft-client-patched\26.1.2.130\minecraft-client-patched-26.1.2.130.jar`
  （Mojang 名称、已应用 NeoForge 补丁的 Minecraft 类）
- `libraries\net\neoforged\neoforge\26.1.2.130\neoforge-26.1.2.130-universal.jar`（NeoForge API）
- 版本 JSON `libraries` 里列出的全部库（取 `libraries\` 下已存在的 jar）

## 安装

把 `build/libs/inveditor-1.3.0-mc26.1.2.jar` 放进你的 26.1.2 实例的 `mods` 目录，例如：

```
<你的 PCL2>\.minecraft\versions\<26.1.2 实例>\mods\
```

**注意**：同一个实例的 `mods` 目录里不能同时存在两个 `inveditor` 的 jar（modId 相同会报重复）。

## 源码结构

```
├── build.ps1                    # 编译 + 打包脚本（javac，无 Gradle）
├── java/com/inveditor/          # 21 个源文件
│   ├── InventoryEditorMod.java
│   ├── client/                  # 9 个 Screen + 事件/客户端代理/收藏
│   ├── client/ui/               # Catalog（条目/解释/检索）、SuggestBox 等
│   ├── network/                 # 3 个 payload + 网络注册
│   └── server/PermissionHelper.java
├── resources/
│   ├── META-INF/neoforge.mods.toml   # 目标 26.1.2 / 26.1.2.130
│   └── assets/inveditor/lang/{zh_cn,en_us}.json
├── templates/META-INF/neoforge.mods.toml  # 仅参考的占位符模板（build.ps1 不读取）
├── LICENSE                      # MIT
├── NOTICE.md                    # 来源与致谢
└── .gitignore
```

## 与 26.1 版（inventory-editor-26.1）的差异

本版本是从 26.1 版（1.2.0）适配而来的独立目录，仅两处源码/配置改动：

1. `InventoryClickHandler` 改用 26.1.2 的 public getter，去掉对 protected 字段的依赖：

   ```java
   int originX = screen.getLeftPos();
   int originY = screen.getTopPos();
   ```

   因此不再需要 `META-INF/accesstransformer.cfg`（已移除）。
2. `META-INF/neoforge.mods.toml` 依赖范围：`minecraft` → `[26.1.2]`，
   `neoforge` → `[26.1.2.130,)`。

其余 20 个 `.java` 文件与 26.1 版逐字节一致。

> 之前放在 26.1.2 实例里的旧 `inveditor-1.0.0.jar` 启动时报
> `Mod inveditor requires minecraft 26.1 (Expected range: '[26.1,26.1]', Actual version: '26.1.2')`；
> 本版本把范围改成 `[26.1.2]` 后即可加载。

## 验证（2026-12-18，在 26.1.2.130 上实测）

- **编译**：21 个源文件对 26.1.2.130 的 patched client + universal + 101 个库编译通过。
- **启动**：以 PCL2 同款生产模式 classpath 启动 `26.1.2-mod测试_26.1.2.130` 实例，日志确认：

  ```
  Starting FancyModLoader version 11.0.15 (CLIENT in PROD)
  Mod List: Inventory Editor 1.3.0 (inveditor) / Minecraft 26.1.2 / NeoForge 26.1.2.130
  [Inventory Editor] loaded
  Sound engine started
  ```

- **功能自检**：在 26.1.2 实例中用临时客户端自检类进入单人世界，走真实右键流程，全部通过：
  - 右键槽位 → 打开 `ItemEditScreen` 图层（底层物品栏仍在），物品 ID 下拉带图标展开
  - 附魔 `minecraft:sharpness`、药水 `minecraft:speed`、属性 `minecraft:max_health` 检索并添加
  - 物品浏览检索并选中 `minecraft:diamond_sword`
  - 点「应用」后槽位同时带附魔 / 药水 / 属性，并回到仍开启的 `InventoryScreen`
  - 手持物品右键：`canceled=false`，不误开编辑器
  - 结果 `SMOKE OK`；自检类、测试世界与临时文件已删除。

## 已知限制

- 仅编辑物品；不包含方块实体（箱子、刷怪笼、告示牌等）或实体的编辑。
- 专用服务器需要 OP 等级 ≥ 2；单机始终允许。
- 附魔等级上限 255（原版 `ItemEnchantments` 数据格式限制）。
- 需要 Java 25。

## 授权

本模组以 **MIT** 许可证发布，见 [LICENSE](LICENSE)。
来源与致谢见 [NOTICE.md](NOTICE.md)：功能设计灵感来自 All-U-Want 2.1（mister_person），
本项目为独立实现，未使用其代码或资源。
