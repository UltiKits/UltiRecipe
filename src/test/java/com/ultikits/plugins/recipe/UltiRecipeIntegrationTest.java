package com.ultikits.plugins.recipe;

import java.util.Locale;

import com.ultikits.plugins.recipe.config.RecipeConfig;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.text.MessageAssertions;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(UltiRecipe.class)
class UltiRecipeIntegrationTest {
    @Autowired
    private RecipeConfig config;

    @Autowired
    private Messages messages;

    @Test
    void bindsDefaults() {
        assertThat(config.isEnabled()).isTrue();
        assertThat(config.getRecipes()).isEmpty();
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
            var key = messages.key("recipe.count.current");
            var count = Arg.number("count", 0);
            assertThat(PlainTextComponentSerializer.plainText().serialize(messages.render(key, player, count))).isEqualTo(
                    locale.equals(Locale.US) ? "Currently 0 recipes registered" : "当前已注册 0 个配方");
            new MessageAssertions(messages).assertMessage(player, key, count);
        }
    }
}
