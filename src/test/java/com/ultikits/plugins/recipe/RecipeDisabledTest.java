package com.ultikits.plugins.recipe;

import com.ultikits.plugins.recipe.config.RecipeConfig;
import com.ultikits.plugins.recipe.config.FrameworkRecipeConfig;
import com.ultikits.plugins.recipe.service.RecipeService;
import com.ultikits.ultitools.abstracts.ReloadReport;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(value = UltiRecipe.class, config = @ConfigOverride(
        module = UltiRecipe.class, file = "config/recipes.yml", key = "enabled", value = "false"))
class RecipeDisabledTest {
    @Autowired
    private RecipeConfig config;
    @Autowired
    private UltiRecipe module;

    @Test
    void disabledConfigKeepsBothCommandAliasesUnregistered(ServerMock server) {
        assertThat(config.isEnabled()).isFalse();
        assertThat(server.getCommandMap().getCommand("recipe")).isNull();
        assertThat(server.getCommandMap().getCommand("ultirecipe")).isNull();
    }

    @Test
    void lifecycleHooksHandleTheAbsentService() {
        FrameworkRecipeConfig.setFallbackLanguage("zh");
        assertThat(module.getBeanRegistry().getBean(RecipeService.class)).isNull();
        try (var log = new RecipeTestLog()) {
            var report = new ReloadReport();
            module.onReload(report);
            module.onUnregister();
            assertThat(report.isPartial()).isFalse();
            assertThat(log.messages(Level.INFO)).containsExactly("UltiRecipe 已禁用！");
        }
    }
}
