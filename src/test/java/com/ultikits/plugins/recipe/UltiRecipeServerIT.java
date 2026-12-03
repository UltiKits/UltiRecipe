package com.ultikits.plugins.recipe;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsServerTest
class UltiRecipeServerIT {
    @Test
    void packagedModuleLoadsAndOwnsRecipeCommand(RealServer server) {
        server.assertModuleLoaded("UltiRecipe");
        server.assertCommandRegistered("recipe");
        server.assertCommandRegistered("ultirecipe");
        server.assertCommandRegistered("minecraft:recipe");
        assertThat(server.console("recipe count")).containsAnyOf("Currently 0 recipes registered", "当前已注册 0 个配方");
        assertThat(server.console("ultirecipe count")).containsAnyOf("Currently 0 recipes registered", "当前已注册 0 个配方");
        server.assertNoErrors();
    }
}
