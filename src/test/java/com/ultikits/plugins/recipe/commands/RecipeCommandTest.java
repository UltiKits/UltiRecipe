package com.ultikits.plugins.recipe.commands;

import com.ultikits.plugins.recipe.UltiRecipe;
import com.ultikits.plugins.recipe.service.RecipeService;
import com.ultikits.ultitools.abstracts.ReloadReport;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.beans.BeanOverrides;
import com.ultikits.ultitools.testkit.beans.ConfigureTestBeans;
import com.ultikits.ultitools.testkit.text.MessageAssertions;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Locale;

import static com.ultikits.ultitools.text.Arg.number;
import static com.ultikits.ultitools.text.Arg.string;
import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(UltiRecipe.class)
class RecipeCommandTest {
    @Autowired
    private RecipeCommand command;
    @Autowired
    private RecipeService service;
    @Autowired
    private Messages messages;
    private RecipeReplies replies;
    private PlayerMock player;

    @ConfigureTestBeans
    static void replaceRecipeService(BeanOverrides beans) {
        beans.replace(UltiRecipe.class, RecipeService.class, new RecipeReplies());
    }

    @BeforeEach
    void setUp(ServerMock server) {
        replies = (RecipeReplies) service;
        replies.reset();
        player = server.addPlayer();
        player.setOp(true);
        player.setLocale(Locale.SIMPLIFIED_CHINESE);
        while (player.nextComponentMessage() != null) {
            continue;
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "")
    void emptyOrMissingListHasAnExplicitReply(String list) {
        replies.names = list == null ? null : List.of();
        run("list");
        assertReply("recipe.list.empty", "没有已注册的配方");
        assertThat(replies.listCalls).isOne();
        assertThat(player.nextComponentMessage()).isNull();
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3})
    void listShowsEveryRecipeAndTheTotal(int count) {
        replies.names = List.of("custom_diamond", "golden_egg", "magic_sword").subList(0, count);
        run("list");
        assertReply("recipe.list.header", "=== 已注册的配方 ===");
        replies.names.forEach(name -> assertReply("recipe.list.entry", "- " + name, string("recipe", name)));
        assertReply("recipe.list.total", "共 " + count + " 个配方", number("count", count));
        assertThat(replies.listCalls).isOne();
        assertThat(player.nextComponentMessage()).isNull();
    }

    @Test
    void listShowsAngleBracketsLiterally() {
        player.setLocale(Locale.US);
        replies.names = List.of("<red>x");
        run("list");
        assertReply("recipe.list.header", "=== Registered Recipes ===");
        assertReply("recipe.list.entry", "- <red>x", string("recipe", "<red>x"));
        assertReply("recipe.list.total", "Total 1 recipes", number("count", 1));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 10, 999})
    void reloadRepliesWithTheReturnedCount(int count) {
        replies.reloadCount = count;
        run("reload");
        assertReply("recipe.reload.success", "配方已重载！共 " + count + " 个配方", number("count", count));
        assertThat(replies.reloadCalls).isOne();
        assertThat(replies.reloadSender).isSameAs(player);
        assertThat(player.nextComponentMessage()).isNull();
    }

    @Test
    void partialReloadDoesNotAlsoClaimSuccess() {
        replies.reloadCount = 3;
        replies.failure = "why it failed";
        run("reload");
        assertReply("recipe.reload.partial", "配方只重载了一部分，共 3 个配方：why it failed",
                number("count", 3), string("reason", "why it failed"));
        assertThat(player.nextComponentMessage()).isNull();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 5})
    void countRepliesInChinese(int count) {
        replies.count = count;
        run("count");
        assertReply("recipe.count.current", "当前已注册 " + count + " 个配方", number("count", count));
        assertThat(replies.countCalls).isOne();
        assertThat(player.nextComponentMessage()).isNull();
    }

    @Test
    void countRepliesToBothPlayerAndConsole(ServerMock server) {
        replies.count = 5;
        run("count");
        assertReply("recipe.count.current", "当前已注册 5 个配方", number("count", 5));
        var console = server.getConsoleSender();
        while (console.nextComponentMessage() != null) {
            continue;
        }
        assertThat(server.dispatchCommand(console, "recipe count")).isTrue();
        var expected = messages.render(messages.key("recipe.count.current"), console, number("count", 5));
        assertThat(plain(expected)).isEqualTo("Currently 5 recipes registered");
        assertThat(plain(console.nextComponentMessage())).isEqualTo(plain(expected));
        assertThat(replies.countCalls).isEqualTo(2);
    }

    @Test
    void helpListsAllCommandsWithoutConsultingTheService() {
        command.handleHelp(player);
        assertReply("recipe.help.header", "=== UltiRecipe 帮助 ===");
        assertReply("recipe.help.list", "/recipe list - 列出所有配方");
        assertReply("recipe.help.reload", "/recipe reload - 重载配方配置");
        assertReply("recipe.help.count", "/recipe count - 显示配方数量");
        assertThat(player.nextComponentMessage()).isNull();
        assertThat(replies.listCalls + replies.reloadCalls + replies.countCalls).isZero();
    }

    @Test
    void consecutiveCommandsEachCallTheServiceOnce() {
        replies.names = List.of();
        replies.reloadCount = 2;
        replies.count = 2;
        run("list");
        run("reload");
        run("count");
        assertReply("recipe.list.empty", "没有已注册的配方");
        assertReply("recipe.reload.success", "配方已重载！共 2 个配方", number("count", 2));
        assertReply("recipe.count.current", "当前已注册 2 个配方", number("count", 2));
        assertThat(replies.listCalls).isOne();
        assertThat(replies.reloadCalls).isOne();
        assertThat(replies.countCalls).isOne();
        assertThat(replies.reloadSender).isSameAs(player);
    }

    private void run(String subcommand) {
        assertThat(player.performCommand("recipe " + subcommand)).isTrue();
    }

    private void assertReply(String path, String literal, Arg... args) {
        var key = messages.key(path);
        assertThat(plain(messages.render(key, player, args))).isEqualTo(literal);
        new MessageAssertions(messages).assertMessage(player, key, args);
    }

    private static String plain(net.kyori.adventure.text.Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static final class RecipeReplies extends RecipeService {
        private List<String> names;
        private String failure;
        private int count;
        private int reloadCount;
        private int listCalls;
        private int countCalls;
        private int reloadCalls;
        private Audience reloadSender;

        void reset() {
            names = List.of();
            failure = null;
            count = reloadCount = listCalls = countCalls = reloadCalls = 0;
            reloadSender = null;
        }

        @Override
        public int initRecipes() {
            return 0;
        }

        @Override
        public List<String> getRecipeList() {
            listCalls++;
            return names;
        }

        @Override
        public int getRecipeCount() {
            countCalls++;
            return count;
        }

        @Override
        public int reloadRecipes(ReloadReport report, Audience viewer) {
            reloadCalls++;
            reloadSender = viewer;
            if (failure != null) {
                report.partial(failure);
            }
            return reloadCount;
        }
    }
}
