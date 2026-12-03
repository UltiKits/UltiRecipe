# UltiRecipe 6.x to 7.x message migration

Back up the UltiRecipe module directory first. UltiRecipe no longer reads `lang/`; it does not convert edited text automatically.
Copy only your customized entries into `plugins/UltiTools/pluginConfig/UltiRecipe/messages/<locale>.yml` (for example `en.yml` or `zh.yml`).
Use the dotted key in this table and keep the named arguments shown in the bundled `messages/<locale>.yml` lookup or `messages/reference/<locale>.yml` on the server.
Convert formatting codes to MiniMessage tags (for example, `§a` becomes `<green>`). Do not edit the JAR or the generated reference catalogue.
Use `/ul reload UltiRecipe` to reread overrides; replacing the module JAR requires a server restart.

| New key | Old Chinese text | Old English text |
| --- | --- | --- |
| `recipe.log.enabled` | `UltiRecipe 已启用！` | `UltiRecipe enabled!` |
| `recipe.log.disabled` | `UltiRecipe 已禁用！` | `UltiRecipe disabled!` |
| `recipe.log.registered_count` | `已注册 %d 个自定义配方` | `Registered %d custom recipes` |
| `recipe.log.reloaded_count` | `配方已重载，共 %d 个配方` | `Recipes reloaded, %d recipes total` |
| `recipe.list.empty` | `§7没有已注册的配方` | `§7No recipes registered` |
| `recipe.list.header` | `§6=== 已注册的配方 ===` | `§6=== Registered Recipes ===` |
| `recipe.list.total` | `§7共 §f%d §7个配方` | `§7Total §f%d §7recipes` |
| `recipe.reload.success` | `§a配方已重载！共 %d 个配方` | `§aRecipes reloaded! %d recipes total` |
| `recipe.reload.partial` | `§e配方只重载了一部分，共 %d 个配方：%s` | `§eRecipes reloaded only in part, %d recipes total: %s` |
| `recipe.reload.partial_config` | `无法重新读取 config/recipes.yml（%s），之前加载的配方继续有效` | `config/recipes.yml could not be read again (%s); the recipes loaded before stay registered` |
| `recipe.count.current` | `§7当前已注册 §f%d §7个配方` | `§7Currently §f%d §7recipes registered` |
| `recipe.help.header` | `§6=== UltiRecipe 帮助 ===` | `§6=== UltiRecipe Help ===` |
| `recipe.help.list` | `§e/recipe list §7- 列出所有配方` | `§e/recipe list §7- List all recipes` |
| `recipe.help.reload` | `§e/recipe reload §7- 重载配方配置` | `§e/recipe reload §7- Reload recipe config` |
| `recipe.help.count` | `§e/recipe count §7- 显示配方数量` | `§e/recipe count §7- Show recipe count` |
| `recipe.command.description` | `管理自定义配方` | `Manage custom recipes` |
| `recipe.log.none_configured` | `未配置任何自定义配方` | `No custom recipes configured` |
| `recipe.log.skipped` | `已跳过配方 '%s'：%s` | `Skipped recipe '%s': %s` |
| `recipe.log.register_failed` | `注册配方失败：%s - %s` | `Failed to register recipe: %s - %s` |
| `recipe.log.invalid_definition` | `配方定义无效：%s` | `Invalid recipe definition for: %s` |
| `recipe.log.invalid_output` | `配方产出无效：%s - %s` | `Invalid output for recipe: %s - %s` |
| `recipe.log.refused_output_material` | `配方 '%s' 未注册：产出材料 '%s' 不存在` | `Recipe '%s' not registered: unknown output material '%s'` |
| `recipe.log.refused_shape_rows` | `配方 '%s' 未注册：形状必须恰好为 3 行，实际为 %s` | `Recipe '%s' not registered: the shape must have exactly 3 rows, found %s` |
| `recipe.log.refused_ingredient_key` | `配方 '%s' 未注册：材料键 '%s' 不是单个字符` | `Recipe '%s' not registered: ingredient key '%s' is not a single character` |
| `recipe.log.refused_ingredient_material` | `配方 '%s' 未注册：材料键 '%s' 对应的材料 '%s' 不存在` | `Recipe '%s' not registered: ingredient '%s' names an unknown material '%s'` |
| `recipe.log.refused_shape_letter` | `配方 '%s' 未注册：形状字母 '%s' 没有对应的材料` | `Recipe '%s' not registered: shape letter '%s' has no ingredient` |
| `recipe.log.registered` | `已注册配方：%s` | `Registered recipe: %s` |
| `recipe.log.removed` | `已移除配方：%s` | `Removed recipe: %s` |
| `recipe.log.config_reload_failed` | `无法重新读取 config/recipes.yml，因此重新注册之前已加载的配方：%s` | `Could not read config/recipes.yml again, so the recipes loaded before are registered again: %s` |
| `recipe.reason.entry_expected_mapping` | `应为映射，实际为%s` | `expected a mapping, found %s` |
| `recipe.reason.expected_mapping` | `%s：应为映射，实际为%s` | `%s: expected a mapping, found %s` |
| `recipe.reason.expected_number` | `%s：应为数字，实际为%s` | `%s: expected a number, found %s` |
| `recipe.reason.not_whole_number` | `%s：应为整数，实际为%s` | `%s: expected a whole number, found %s` |
| `recipe.reason.expected_list` | `%s：应为列表，实际为%s` | `%s: expected a list, found %s` |
| `recipe.reason.expected_text` | `%s：应为文本，实际为%s` | `%s: expected text, found %s` |
| `recipe.reason.empty_entry` | `%s：含有空条目` | `%s: contains an empty entry` |
| `recipe.reason.no_value` | `%s：没有值` | `%s: has no value` |
| `recipe.reason.out_of_range` | `%s：值 %s 超出范围 [%s, %s]` | `%s: value %s is out of range [%s, %s]` |
| `recipe.reason.must_not_be_empty` | `%s：不能为空` | `%s: must not be empty` |
| `recipe.found.nothing` | `空值` | `nothing` |
| `recipe.found.mapping` | `映射` | `a mapping` |
| `recipe.found.list` | `列表` | `a list` |
| `recipe.found.number` | `数字` | `a number` |
| `recipe.found.boolean` | `真假值` | `a true/false value` |
| `recipe.found.text` | `文本 '%s'` | `the text '%s'` |
| `recipe.config.recipes.enabled` | `是否启用自定义配方功能` | `Whether the custom recipe feature is enabled` |
| `recipe.config.recipes.recipes` | `自定义配方列表` | `List of custom recipes` |

New keys in 7.x (no 6.x entries to migrate):

- `recipe.list.entry`: Formats one name in `/recipe list`.
- `recipe.log.refused_output_not_item`: The output material exists but cannot be used as an item.
- `recipe.log.refused_ingredient_not_item`: The ingredient material exists but cannot be used as an item.
