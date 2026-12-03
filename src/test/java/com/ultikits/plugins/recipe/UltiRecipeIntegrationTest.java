package com.ultikits.plugins.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.LogRecord;

import com.ultikits.plugins.recipe.config.RecipeConfig;
import com.ultikits.plugins.recipe.service.RecipeService;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(UltiRecipe.class)
class UltiRecipeIntegrationTest {
    @Autowired
    private RecipeConfig config;

    @Autowired
    private RecipeService service;

    @Test
    void bindsDefaults() {
        assertThat(config.isEnabled()).isTrue();
        assertThat(config.getRecipes()).isEmpty();
    }

    @Test
    void refusesAirAndBlockOnlyInputsAndOutputsWithoutLosingValidRecipes(ServerMock server) {
        var initial = config.getRecipes();
        var framework = server.getPluginManager().getPlugin("UltiTools");
        List<String> warnings = new ArrayList<>();
        Handler log = new Handler() {
            @Override public void publish(LogRecord record) { warnings.add(record.getMessage()); }
            @Override public void flush() { }
            @Override public void close() { }
        };
        framework.getLogger().addHandler(log);
        config.setRecipes(Map.of(
                "good", recipe("minecraft:egg", "STONE"),
                "air_output", recipe("AIR", "STONE"),
                "air_input", recipe("EGG", "AIR"),
                "block_output", recipe("WATER", "STONE"),
                "block_input", recipe("EGG", "WATER"),
                "unknown_output", recipe("NOT_A_MATERIAL", "STONE"),
                "unknown_input", recipe("EGG", "NOT_A_MATERIAL")));
        try {
            service.initRecipes();
            assertThat(service.getRecipeList()).containsExactly("good");
            assertThat(warnings).noneMatch(line -> line.contains("Failed to register recipe"));
            assertThat(warnings).anyMatch(line -> line.contains("Recipe 'air_output' not registered: output material 'AIR' is not an item"));
            assertThat(warnings).anyMatch(line -> line.contains("Recipe 'block_output' not registered: output material 'WATER' is not an item"));
            assertThat(warnings).anyMatch(line -> line.contains("Recipe 'air_input' not registered: ingredient 'A' names a material that is not an item: 'AIR'"));
            assertThat(warnings).anyMatch(line -> line.contains("Recipe 'block_input' not registered: ingredient 'A' names a material that is not an item: 'WATER'"));
            assertThat(warnings).anyMatch(line -> line.contains("Recipe 'unknown_output' not registered: unknown output material 'NOT_A_MATERIAL'"));
            assertThat(warnings).anyMatch(line -> line.contains("Recipe 'unknown_input' not registered: ingredient 'A' names an unknown material 'NOT_A_MATERIAL'"));
        } finally {
            framework.getLogger().removeHandler(log);
            service.removeRecipes();
            config.setRecipes(initial);
        }
    }

    @Test
    void completesLiteralsWithoutAnArgumentSuggestionHook(ServerMock server) {
        var player = server.addPlayer();
        player.setOp(true);
        assertThat(server.getCommandMap().tabComplete(player, "recipe "))
                .contains("list", "reload", "count");
        assertThat(server.getCommandMap().tabComplete(player, "recipe re")).containsExactly("reload");
        assertThat(server.getCommandMap().tabComplete(player, "recipe li")).containsExactly("list");
        assertThat(server.getCommandMap().tabComplete(player, "recipe list")).isEmpty();
        assertThat(server.dispatchCommand(player, "recipe list")).isTrue();
        assertThat(server.getCommandMap().tabComplete(player, "recipe L")).containsExactly("list");
        assertThat(server.getCommandMap().tabComplete(player, "recipe zzz")).isEmpty();
        assertThat(server.getCommandMap().tabComplete(player, "recipe list extra")).isEmpty();
        assertThat(server.getCommandMap().tabComplete(player, "recipe co")).containsExactly("count");
    }

    private static RecipeConfig.RecipeDefinition recipe(String outputMaterial, String ingredient) {
        var definition = new RecipeConfig.RecipeDefinition();
        var output = new RecipeConfig.OutputItem();
        output.setMaterial(outputMaterial);
        definition.setOutput(output);
        definition.setShape(List.of("AAA", "AAA", "AAA"));
        definition.setIngredients(Map.of("A", ingredient));
        return definition;
    }

    @Test
    void dispatchesTheSameLiteralForEnglishAndChinesePlayers(ServerMock server) {
        for (Locale locale : new Locale[]{Locale.US, Locale.SIMPLIFIED_CHINESE}) {
            var player = server.addPlayer();
            player.setOp(true);
            player.setLocale(locale);
            while (player.nextComponentMessage() != null) {
                continue;
            }
            assertThat(server.dispatchCommand(player, "recipe COUNT")).isTrue();
            var reply = player.nextComponentMessage();
            assertThat(reply).isNotNull();
            assertThat(PlainTextComponentSerializer.plainText().serialize(reply)).isEqualTo(
                    locale.equals(Locale.US) ? "Currently 0 recipes registered" : "当前已注册 0 个配方");
        }
    }
}
