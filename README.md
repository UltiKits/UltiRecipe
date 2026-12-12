# UltiRecipe

**Minecraft 服务器自定义配方插件** - 通过 YAML 配置轻松创建自定义合成配方，无需编写代码。

[![UltiTools-API](https://img.shields.io/badge/UltiTools--API-7.1.0%2B-blue.svg)](https://github.com/UltiKits/UltiTools-Reborn)

## ✨ 功能特性

### 🔧 核心功能

- **YAML 配置** - 使用简单的 YAML 格式定义配方，无需编写 Java 代码
- **有序配方** - 支持 3x3 工作台有序合成配方 (ShapedRecipe)
- **自定义物品** - 支持自定义产出物品的名称、描述和数量
- **颜色代码** - 支持 `&` 颜色代码，让物品名称和描述更加个性化

### 🚀 易用性
- **热重载** - 使用 `/recipe reload` 无需重启服务器即可重载配方
- **配方列表** - 使用 `/recipe list` 查看所有已注册的配方
- **First-run example** - A fresh `config/recipes.yml` includes a complete, commented-out `example_egg`
  recipe to copy or edit. The effective defaults stay `enabled: true`, `recipes: {}`: no custom recipe
  is craftable until you opt in. Existing configuration files are never replaced with the template.
  **首启示例** - 首次生成的配置附带注释形式的 `example_egg` 示例；默认不注册任何配方，不覆盖已有配置。

### 🔒 兼容性

- **UltiTools 生态** - 支持 UltiTools-API 7.1.0 或更高版本
- **原版物品** - 配方原料和产物必须是原版物品；空气和没有对应物品的方块不能用于配方

## 📦 安装

1. 确保已安装 [UltiTools-API](https://github.com/UltiKits/UltiTools-Reborn) 7.1.0 或更高版本。本模块声明 `api-version: 710`，
   更早的框架会拒绝加载它
2. 下载最新版本的 UltiRecipe
3. 将 JAR 文件放入 `plugins/UltiTools/plugins/` 目录
4. 重启服务器（`/ul reload` 重载配置和文案，不会加载新的模块 JAR）
5. 编辑 `plugins/UltiTools/pluginConfig/UltiRecipe/config/recipes.yml` 添加自定义配方

### 从 6.x 升级

先备份服务器配置、模块 JAR 和数据，再升级 UltiTools-API、替换 UltiRecipe JAR 并重启。配方文件不需要迁移；
物品名称和 lore 仍支持 `&` 颜色码。旧 `lang/` 的自定义文案不会自动导入：按[旧文案对照表](docs/migration-6x-to-7x.md)
将自定义条目改成 MiniMessage、填入 `plugins/UltiTools/pluginConfig/UltiRecipe/messages/<locale>.yml`，然后执行 `/ul reload UltiRecipe`。
框架的 `config.yml` 设为 `language: auto` 时，命令回复按玩家客户端语言发送。若升级前固定为 `language: zh` 或 `language: en`，升级不会改动该设置；要跟随客户端，请改为 `auto` 并执行完整的 `/ul reload`。控制台使用框架的 `fallback-language`。

## 🎮 命令

| 命令 | 权限 | 描述 |
|------|------|------|
| `/recipe list` | `ultirecipe.admin` | 列出所有已注册的配方 |
| `/recipe reload` | `ultirecipe.admin` | 重载配方配置 |
| `/recipe count` | `ultirecipe.admin` | 显示已注册的配方数量 |

> `/recipe` deliberately takes over the vanilla `/recipe` command of the same name (the maintainer's
> decision); the vanilla command that grants and takes recipes stays reachable as `minecraft:recipe`.
> `/ultirecipe` is the same command as `/recipe`.
>
> `/recipe` 有意接管同名的原版 `/recipe` 命令（维护者的决定）；用于授予和收回配方的原版命令仍可通过 `minecraft:recipe` 调用。
> `/ultirecipe` 与 `/recipe` 是同一个命令。

## ⚙️ 配置

### 配置文件结构

配置文件位于 `plugins/UltiTools/pluginConfig/UltiRecipe/config/recipes.yml`：

```yaml
enabled: true  # 是否启用自定义配方

recipes:
  # 配方名称（唯一标识符）
  golden_egg:
    # 产出物品配置
    output:
      material: EGG           # 物品材料
      amount: 1               # 产出数量
      name: "&e&l金苹果蛋"     # 自定义名称（支持颜色代码）
      lore:                   # 自定义描述
        - "&7由苹果和木头合成的神奇蛋"
    
    # 配方形状（3行，每行3个字符）
    shape:
      - "xxx"
      - "xyx"
      - "y y"
    
    # 材料映射（字符 -> 材料名称）
    ingredients:
      x: APPLE
      y: DARK_OAK_WOOD
```

### 配方形状说明

- 形状由 3 行字符串组成，每行 3 个字符
- 空格 ` ` 表示该位置不需要放置物品
- 其他字符在 `ingredients` 中定义对应的材料；形状里用到、却没有在 `ingredients` 中定义的字母会让该配方不注册，控制台警告会点名配方和这个字母（Every other character must be defined under `ingredients`; a shape letter with no entry there keeps the recipe unregistered, and a console warning names the recipe and the letter.）

### First-run example / 首启示例

A new `config/recipes.yml` contains an optional `example_egg` recipe in comments. Replace
`recipes: {}` with the entire commented `recipes:` block, removing the leading `# ` from each
line; keep only one top-level `recipes` key. Run `/recipe reload` to activate it. Its three rows
are `AAA`, `AWA`, `W W`: `A` is `APPLE`, `W` is `DARK_OAK_WOOD`, and the result is one ordinary
`EGG`. No custom name or lore is set, so the item's name follows the player's client language.
Remove the entry (or set `recipes: {}`) and reload to disable it again. The file's instructional
comments are English; the framework still localizes the comments directly above `enabled` and
`recipes`. Existing installations keep their file, including an intentionally empty recipe map;
they can copy the template from `config/recipes.yml` inside the module JAR instead
(for example `unzip -p UltiRecipe-<version>.jar config/recipes.yml`, or open the JAR with any ZIP tool).

首次生成的文件包含注释形式的示例。用去掉每行开头 `# ` 的完整 `recipes:` 示例块替换
`recipes: {}`（不要重复保留两个 `recipes` 键），执行 `/recipe reload` 后才可合成。
五个苹果与三个深色橡木方块产出一个普通鸡蛋，不附带固定语言的名称或描述。
删除该条目并重载即可停用；已有配置不会自动补入或覆盖，可从模块 JAR 内的 `config/recipes.yml` 复制示例（JAR 可用任意 ZIP 工具打开）。

### 示例配方

The following recipes are additional documentation examples, not automatically enabled content.

A custom recipe with the same ingredients and pattern as a vanilla recipe can take precedence
and change the crafting result. If you copied the old `compressed_iron` example, remove it and
run `/recipe reload` to restore vanilla iron crafting. Existing files are unchanged.

**钻石剑配方：**
```yaml
recipes:
  custom_sword:
    output:
      material: DIAMOND_SWORD
      amount: 1
      name: "&b&l神圣之剑"
      lore:
        - "&7传说中的神器"
        - "&7攻击力 +100"
    shape:
      - "D D"
      - " S "
      - "D D"
    ingredients:
      D: DIAMOND
      S: STICK
```

**Optional egg recipe**
```yaml
recipes:
  example_egg:
    output:
      material: EGG
      amount: 1
    shape:
      - "AAA"
      - "AWA"
      - "W W"
    ingredients:
      A: APPLE
      W: DARK_OAK_WOOD
```

## 🛠️ 开发者信息

UltiRecipe 使用 UltiTools-API 框架开发，充分利用了以下特性：

- `@UltiToolsModule` - 模块自动扫描和注册
- `@Service` - IoC 容器管理的服务类
- `@ConfigEntity` - 配置文件自动加载和保存
- `@CmdExecutor` - 命令自动注册
- `@Autowired` - 依赖自动注入

### 项目结构

```
UltiRecipe/
├── pom.xml
├── README.md
└── src/main/
    ├── java/com/ultikits/plugins/recipe/
    │   ├── UltiRecipe.java         # 主类
    │   ├── config/
    │   │   └── RecipeConfig.java   # 配置实体
    │   ├── service/
    │   │   └── RecipeService.java  # 配方服务
    │   └── commands/
    │       └── RecipeCommand.java  # 命令
    └── resources/
        ├── plugin.yml
        └── messages/
            ├── zh.yml              # 中文语言文件
            └── en.yml              # 英文语言文件
```

## 📄 许可证

本项目是 UltiKits 生态系统的一部分，遵循 [MIT 许可证](LICENSE)。

## 🤝 贡献

欢迎提交 Issue 和 Pull Request！

- 报告问题：[GitHub Issues](https://github.com/UltiKits/UltiTools-Reborn/issues)
- 参与开发：Fork 仓库并提交 PR

## 📞 支持

- 文档：[UltiKits Wiki](https://wiki.ultikits.com)
- QQ 群：`246078389`
- Discord：[UltiKits Server](https://discord.gg/ultikits)
