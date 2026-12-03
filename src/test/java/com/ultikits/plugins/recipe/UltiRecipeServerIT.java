package com.ultikits.plugins.recipe;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsServerTest
class UltiRecipeServerIT {
    @Test
    void packagedModuleLoadsAndOwnsRecipeCommand(RealServer server) throws IOException {
        server.assertModuleLoaded("UltiRecipe");
        server.assertCommandRegistered("recipe");
        server.assertCommandRegistered("ultirecipe");
        server.assertCommandRegistered("minecraft:recipe");
        assertThat(server.console("recipe count")).containsAnyOf("Currently 0 recipes registered", "当前已注册 0 个配方");
        var config = server.directory().resolve("plugins/UltiTools/pluginConfig/UltiRecipe/config/recipes.yml");
        assertThat(config).isRegularFile();
        Files.writeString(config, """
                enabled: true
                recipes:
                  paper_egg:
                    output:
                      material: EGG
                    shape: ["AAA", "AAA", "AAA"]
                    ingredients: {A: APPLE}
                """);
        assertThat(server.console("recipe reload")).containsAnyOf("Recipes reloaded! 1 recipes total", "配方已重载！共 1 个配方");
        assertThat(server.console("ultirecipe count")).containsAnyOf("Currently 1 recipes registered", "当前已注册 1 个配方");
        assertThat(server.console("recipe list"))
                .containsAnyOf("=== Registered Recipes ===", "=== 已注册的配方 ===")
                .contains("- paper_egg")
                .containsAnyOf("Total 1 recipes", "共 1 个配方");
        server.assertNoErrors();
    }
}
