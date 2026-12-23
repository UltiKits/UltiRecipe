package com.ultikits.plugins.recipe;

import com.ultikits.plugins.recipe.config.FrameworkRecipeConfig;
import com.ultikits.plugins.recipe.config.RecipeConfig;
import com.ultikits.plugins.recipe.service.RecipeService;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@UltiToolsTest(value = UltiRecipe.class, config = @ConfigOverride(
        module = UltiRecipe.class, file = "config/recipes.yml", key = "recipes",
        value = "{egg: {output: {material: EGG}, shape: [AAA, AAA, AAA], ingredients: {A: APPLE}}}"))
class UltiRecipeTest {
    private static final NamespacedKey EGG = new NamespacedKey("ultitools", "ultirecipe_egg");

    @Autowired
    private UltiRecipe module;
    @Autowired
    private RecipeService service;
    @Autowired
    private RecipeConfig config;

    @Test
    void registerAndUnregisterReachTheServerRegistry() {
        FrameworkRecipeConfig.setFallbackLanguage("zh");
        assertThat(service.getRecipeCount()).isOne();
        assertThat(Bukkit.getRecipe(EGG)).isNotNull();
        try (var log = new RecipeTestLog()) {
            module.onUnregister();
            assertThat(Bukkit.getRecipe(EGG)).isNull();
            assertThat(service.getRecipeCount()).isZero();
            assertThat(module.registerSelf()).isTrue();
            assertThat(Bukkit.getRecipe(EGG)).isNotNull();
            assertThat(log.messages(Level.INFO)).containsExactly("已移除配方：ultirecipe_egg", "UltiRecipe 已禁用！",
                    "已注册配方：egg", "已注册 1 个自定义配方", "UltiRecipe 已启用！");
        }
    }

    @Test
    void registrationWithAnEmptyRecipeMapReportsZero() {
        FrameworkRecipeConfig.setFallbackLanguage("zh");
        var previous = config.getRecipes();
        service.removeRecipes();
        config.setRecipes(Map.of());
        try (var log = new RecipeTestLog()) {
            assertThat(module.registerSelf()).isTrue();
            assertThat(log.messages(Level.INFO)).containsExactly("未配置任何自定义配方", "已注册 0 个自定义配方", "UltiRecipe 已启用！");
        } finally {
            config.setRecipes(previous);
            service.initRecipes();
        }
    }

    @Test
    void unassembledModuleCannotRegister() throws Exception {
        var context = module.getBeanRegistry();
        UltiRecipeTestHelper.setField(module, "context", null);
        try {
            assertThatThrownBy(module::registerSelf).isInstanceOf(NullPointerException.class);
        } finally {
            UltiRecipeTestHelper.setField(module, "context", context);
        }
    }
}
