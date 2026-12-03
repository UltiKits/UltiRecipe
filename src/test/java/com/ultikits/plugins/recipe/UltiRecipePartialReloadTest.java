package com.ultikits.plugins.recipe;

import com.ultikits.plugins.recipe.config.FrameworkRecipeConfig;
import com.ultikits.plugins.recipe.config.RecipeConfig;
import com.ultikits.plugins.recipe.service.RecipeService;
import com.ultikits.plugins.recipe.text.RecipeMessages;
import com.ultikits.ultitools.abstracts.ReloadReport;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.exceptions.ConfigurationException;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import com.ultikits.ultitools.testkit.text.MessageAssertions;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.logging.Level;

import static com.ultikits.ultitools.text.Arg.number;
import static com.ultikits.ultitools.text.Arg.string;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@UltiToolsTest(value = UltiRecipe.class, config = @ConfigOverride(
        module = UltiRecipe.class, file = "config/recipes.yml", key = "recipes",
        value = "{gem: {output: {material: DIAMOND}, shape: [DDD, DDD, DDD], ingredients: {D: DIAMOND}}}"))
class UltiRecipePartialReloadTest {
    @Autowired
    private UltiRecipe module;
    @Autowired
    private RecipeConfig config;
    @Autowired
    private RecipeService service;
    @Autowired
    private Messages messages;

    @Test
    void checkedReadFailureReportsPartialAndNamesTheFileAndError() throws Exception {
        FrameworkRecipeConfig.setFallbackLanguage("en");
        RecipeConfig unreadable = new RecipeConfig("config/recipes.yml") {
            @Override
            public void reload() throws IOException {
                throw new IOException("disk gone");
            }
        };
        unreadable.setRecipes(config.getRecipes());
        // The real 7.1.0 binder wraps read refusals, and BeanOverrides cannot replace a config entity.
        UltiRecipeTestHelper.setField(service, "config", unreadable);
        try (var log = new RecipeTestLog()) {
            ReloadReport report = new ReloadReport();
            module.onReload(report);

            assertThat(report.isPartial()).isTrue();
            assertThat(report.getPartialReasons()).containsExactly(
                    "config/recipes.yml could not be read again (disk gone); the recipes loaded before stay registered");
            assertThat(log.messages(Level.WARNING)).containsExactly(
                    "Could not read config/recipes.yml again, so the recipes loaded before are registered again: disk gone");
            assertThat(Bukkit.getRecipe(recipeKey("gem"))).isNotNull();
        } finally {
            UltiRecipeTestHelper.setField(service, "config", config);
        }
    }

    @Test
    void malformedFileKeepsTheRecipeAndReportsPartialToThePlayer(ServerMock server) throws Exception {
        FrameworkRecipeConfig.setFallbackLanguage("en");
        var file = FrameworkRecipeConfig.file(FrameworkRecipeConfig.moduleDirectory()).toPath();
        var original = Files.readAllBytes(file);
        var player = server.addPlayer();
        player.setLocale(Locale.SIMPLIFIED_CHINESE);
        player.setOp(true);
        while (player.nextComponentMessage() != null) {
            continue;
        }
        try (var log = new RecipeTestLog()) {
            // A syntactically broken document written after startup cannot be staged by @ConfigOverride.
            Files.writeString(file, "recipes: [unterminated\n");
            String error = assertThrows(ConfigurationException.class, config::reload).getMessage();
            assertThat(error).contains("config/recipes.yml");
            ReloadReport report = new ReloadReport();
            module.onReload(report);
            assertThat(report.isPartial()).isTrue();
            assertThat(report.getPartialReasons()).containsExactly(
                    "config/recipes.yml could not be read again (" + error + "); the recipes loaded before stay registered");
            assertThat(log.messages(Level.WARNING)).containsExactly(
                    "Could not read config/recipes.yml again, so the recipes loaded before are registered again: " + error);
            assertThat(log.messages(Level.INFO)).contains("Recipes reloaded, 1 recipes total");

            String reason = RecipeMessages.plain(messages, player, "recipe.reload.partial_config", string("reason", error));
            assertThat(reason).contains("无法重新读取 config/recipes.yml", error, "之前加载的配方继续有效");
            assertThat(player.performCommand("recipe reload")).isTrue();
            new MessageAssertions(messages).assertMessage(player, messages.key("recipe.reload.partial"),
                    number("count", 1), string("reason", reason));
            assertThat(player.nextComponentMessage()).isNull();
            assertThat(Bukkit.getRecipe(recipeKey("gem"))).isNotNull();
        } finally {
            Files.write(file, original);
            config.reload();
        }
    }

    @Test
    void successfulHookReadsTheNewFileAndReplacesTheRecipe() throws Exception {
        FrameworkRecipeConfig.setFallbackLanguage("en");
        var directory = FrameworkRecipeConfig.moduleDirectory();
        var file = FrameworkRecipeConfig.file(directory).toPath();
        var original = Files.readAllBytes(file);
        try (var log = new RecipeTestLog()) {
            // The scenario is a change on disk after the startup override, not another startup value.
            FrameworkRecipeConfig.write(directory, """
                    enabled: true
                    recipes:
                      revised:
                        output: {material: EGG}
                        shape: [AAA, AAA, AAA]
                        ingredients: {A: APPLE}
                    """);
            ReloadReport report = new ReloadReport();
            module.onReload(report);

            assertThat(report.isPartial()).isFalse();
            assertThat(Bukkit.getRecipe(recipeKey("gem"))).isNull();
            assertThat(Bukkit.getRecipe(recipeKey("revised"))).isNotNull();
            assertThat(log.messages(Level.INFO)).containsExactly(
                    "Removed recipe: ultirecipe_gem", "Registered recipe: revised", "Recipes reloaded, 1 recipes total");
        } finally {
            Files.write(file, original);
            service.reloadRecipes();
        }
    }

    @Test
    void successfulReloadOfAnEmptiedFileIsComplete() throws Exception {
        FrameworkRecipeConfig.setFallbackLanguage("en");
        var directory = FrameworkRecipeConfig.moduleDirectory();
        var file = FrameworkRecipeConfig.file(directory).toPath();
        var original = Files.readAllBytes(file);
        try (var log = new RecipeTestLog()) {
            // Emptying the on-disk map after startup must not retain the configured startup recipe.
            FrameworkRecipeConfig.write(directory, "enabled: true\nrecipes: {}\n");
            ReloadReport report = new ReloadReport();
            module.onReload(report);

            assertThat(report.isPartial()).isFalse();
            assertThat(Bukkit.getRecipe(recipeKey("gem"))).isNull();
            assertThat(log.messages(Level.INFO)).containsExactly("Removed recipe: ultirecipe_gem",
                    "No custom recipes configured", "Recipes reloaded, 0 recipes total");
        } finally {
            Files.write(file, original);
            service.reloadRecipes();
        }
    }

    private static NamespacedKey recipeKey(String name) {
        return new NamespacedKey("ultitools", "ultirecipe_" + name);
    }
}
