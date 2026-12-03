package com.ultikits.plugins.recipe.commands;

import com.ultikits.plugins.recipe.UltiRecipe;
import com.ultikits.plugins.recipe.UltiRecipeTestHelper;
import com.ultikits.plugins.recipe.config.RecipeConfig;
import com.ultikits.plugins.recipe.service.RecipeService;
import com.ultikits.ultitools.abstracts.ReloadReport;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.exceptions.ConfigurationException;
import com.ultikits.ultitools.interfaces.impl.logger.PluginLogger;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.beans.BeanOverrides;
import com.ultikits.ultitools.testkit.beans.ConfigureTestBeans;
import com.ultikits.ultitools.text.Messages;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.ArgumentCaptor;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("RecipeCommand Tests")
@UltiToolsTest(UltiRecipe.class)
class RecipeCommandTest {

    private RecipeCommand command;
    @Autowired
    private RecipeService service;
    @Autowired
    private Messages messages;
    private CommandSender sender;
    private CommandSender console;

    @ConfigureTestBeans
    static void replaceRecipeService(BeanOverrides beans) {
        beans.replace(UltiRecipe.class, RecipeService.class, mock(RecipeService.class));
    }

    private static String plain(Component component) {
        return component == null ? "" : PlainTextComponentSerializer.plainText().serialize(component);
    }

    @BeforeEach
    void setUp(ServerMock server) throws Exception {
        reset(service);
        command = new RecipeCommand();
        UltiRecipeTestHelper.setField(command, "messages", messages);
        UltiRecipeTestHelper.setField(command, "recipeService", service);
        var player = server.addPlayer();
        player.setLocale(Locale.SIMPLIFIED_CHINESE);
        sender = spy(player);
        console = spy(server.getConsoleSender());
    }

    @Test
    void listShowsAngleBracketsLiterally(ServerMock server) {
        when(service.getRecipeList()).thenReturn(List.of("<red>x"));
        var player = server.addPlayer();
        player.setOp(true);
        player.setLocale(Locale.US);
        while (player.nextComponentMessage() != null) {
            continue;
        }

        assertThat(server.dispatchCommand(player, "recipe list")).isTrue();
        assertThat(plain(player.nextComponentMessage())).contains("Registered Recipes");
        assertThat(plain(player.nextComponentMessage())).isEqualTo("- <red>x");
    }

    // ==================== listRecipes ====================

    @Nested
    @DisplayName("list command")
    class ListCommand {

        @Test
        @DisplayName("Should display message when no recipes")
        void noRecipes() {
            when(service.getRecipeList()).thenReturn(Collections.emptyList());

            command.listRecipes(sender);

            verify(sender).sendMessage(argThat((Component message) -> plain(message).contains("没有已注册的配方")));
        }

        @Test
        @DisplayName("Should list all recipes")
        void listRecipes() {
            List<String> recipes = Arrays.asList("custom_diamond", "golden_egg", "magic_sword");
            when(service.getRecipeList()).thenReturn(recipes);

            command.listRecipes(sender);

            verify(sender).sendMessage(argThat((Component message) -> plain(message).contains("已注册的配方")));
            verify(sender).sendMessage(argThat((Component message) -> plain(message).contains("custom_diamond")));
            verify(sender).sendMessage(argThat((Component message) -> plain(message).contains("golden_egg")));
            verify(sender).sendMessage(argThat((Component message) -> plain(message).contains("magic_sword")));
            verify(sender).sendMessage(argThat((Component message) -> plain(message).contains("共")));
            verify(sender).sendMessage(argThat((Component message) -> plain(message).contains("3")));
        }

        @Test
        @DisplayName("Should display correct count")
        void correctCount() {
            List<String> recipes = Arrays.asList("recipe1", "recipe2");
            when(service.getRecipeList()).thenReturn(recipes);

            command.listRecipes(sender);

            ArgumentCaptor<Component> captor = ArgumentCaptor.forClass(Component.class);
            verify(sender, atLeast(1)).sendMessage(captor.capture());

            boolean hasCount = captor.getAllValues().stream().map(RecipeCommandTest::plain)
                    .anyMatch(msg -> msg.contains("2") && msg.contains("个配方"));
            assertThat(hasCount).isTrue();
        }
    }

    // ==================== reloadRecipes ====================

    @Nested
    @DisplayName("reload command")
    class ReloadCommand {

        @Test
        @DisplayName("Should reload recipes and display count")
        void reloadSuccess() {
            when(service.reloadRecipes(any(ReloadReport.class), eq(sender))).thenReturn(10);

            command.reloadRecipes(sender);

            verify(service).reloadRecipes(any(ReloadReport.class), eq(sender));
            ArgumentCaptor<Component> captor = ArgumentCaptor.forClass(Component.class);
            verify(sender).sendMessage(captor.capture());

            String message = plain(captor.getValue());
            assertThat(message).contains("配方已重载");
            assertThat(message).contains("10");
        }

        @Test
        @DisplayName("Should handle zero recipes after reload")
        void reloadZero() {
            when(service.reloadRecipes(any(ReloadReport.class), eq(sender))).thenReturn(0);

            command.reloadRecipes(sender);

            verify(service).reloadRecipes(any(ReloadReport.class), eq(sender));
            ArgumentCaptor<Component> captor = ArgumentCaptor.forClass(Component.class);
            verify(sender).sendMessage(captor.capture());

            assertThat(plain(captor.getValue())).contains("0");
        }

        @Test
        @DisplayName("Should handle large recipe count")
        void reloadLarge() {
            when(service.reloadRecipes(any(ReloadReport.class), eq(sender))).thenReturn(999);

            command.reloadRecipes(sender);

            ArgumentCaptor<Component> captor = ArgumentCaptor.forClass(Component.class);
            verify(sender).sendMessage(captor.capture());

            assertThat(plain(captor.getValue())).contains("999");
        }

        /**
         * UltiKits/UltiRecipe#33: a re-read of config/recipes.yml that failed is not a success. The reply
         * says the reload was partial, gives the count still registered and the reason, in the sender's
         * language, against the same contract as /ul reload (UltiKits/UltiRecipe#30).
         */
        @Test
        @DisplayName("a failed re-read is replied as a partial reload with its reason, not as success (#33)")
        void failedReReadIsRepliedAsPartial() {
            when(service.reloadRecipes(any(ReloadReport.class), eq(sender))).thenAnswer(invocation -> {
                invocation.getArgument(0, ReloadReport.class).partial("why it failed");
                return 3;
            });

            command.reloadRecipes(sender);

            ArgumentCaptor<Component> captor = ArgumentCaptor.forClass(Component.class);
            verify(sender).sendMessage(captor.capture());
            assertThat(plain(captor.getValue())).contains("why it failed").contains("3")
                    .doesNotContain("配方已重载！");
        }

        @Test
        @DisplayName("end to end: reload() throwing ConfigurationException gives the partial reply naming the file (#33)")
        void configurationExceptionGivesThePartialReply() throws Exception {
            RecipeService real = new RecipeService();
            RecipeConfig config = UltiRecipeTestHelper.createDefaultConfig();
            ConfigurationException failure = new ConfigurationException("Cannot load config/recipes.yml: AccessDeniedException");
            doThrow(failure).when(config).reload();
            UltiRecipe module = mock(UltiRecipe.class);
            when(module.getLogger()).thenReturn(mock(PluginLogger.class));
            UltiRecipeTestHelper.setField(real, "plugin", module);
            UltiRecipeTestHelper.setField(real, "messages", messages);
            UltiRecipeTestHelper.setField(real, "config", config);
            UltiRecipeTestHelper.setField(command, "recipeService", real);

            command.reloadRecipes(sender);

            ArgumentCaptor<Component> captor = ArgumentCaptor.forClass(Component.class);
            verify(sender).sendMessage(captor.capture());
            assertThat(plain(captor.getValue())).contains("config/recipes.yml").contains(failure.getMessage())
                    .doesNotContain("配方已重载！");
        }
    }

    // ==================== showCount ====================

    @Nested
    @DisplayName("count command")
    class CountCommand {

        @Test
        @DisplayName("Should display recipe count")
        void showCount() {
            when(service.getRecipeCount()).thenReturn(5);

            command.showCount(sender);

            verify(service).getRecipeCount();
            ArgumentCaptor<Component> captor = ArgumentCaptor.forClass(Component.class);
            verify(sender).sendMessage(captor.capture());

            String message = plain(captor.getValue());
            assertThat(message).contains("5");
            assertThat(message).contains("个配方");
        }

        @Test
        @DisplayName("Should display zero count")
        void showZeroCount() {
            when(service.getRecipeCount()).thenReturn(0);

            command.showCount(sender);

            ArgumentCaptor<Component> captor = ArgumentCaptor.forClass(Component.class);
            verify(sender).sendMessage(captor.capture());

            assertThat(plain(captor.getValue())).contains("0");
        }

        @Test
        @DisplayName("Should display correct Chinese text")
        void chineseText() {
            when(service.getRecipeCount()).thenReturn(1);

            command.showCount(sender);

            ArgumentCaptor<Component> captor = ArgumentCaptor.forClass(Component.class);
            verify(sender).sendMessage(captor.capture());

            assertThat(plain(captor.getValue())).contains("已注册");
        }
    }

    // ==================== handleHelp ====================

    @Nested
    @DisplayName("help command")
    class HelpCommand {

        @Test
        @DisplayName("Should display help messages")
        void showHelp() {
            command.handleHelp(sender);

            ArgumentCaptor<Component> captor = ArgumentCaptor.forClass(Component.class);
            verify(sender, atLeast(4)).sendMessage(captor.capture());

            List<String> messages = captor.getAllValues().stream().map(RecipeCommandTest::plain).toList();
            assertThat(messages).anyMatch(msg -> msg.contains("UltiRecipe"));
            assertThat(messages).anyMatch(msg -> msg.contains("/recipe list"));
            assertThat(messages).anyMatch(msg -> msg.contains("/recipe reload"));
            assertThat(messages).anyMatch(msg -> msg.contains("/recipe count"));
        }

        @Test
        @DisplayName("Should include command descriptions")
        void includeDescriptions() {
            command.handleHelp(sender);

            ArgumentCaptor<Component> captor = ArgumentCaptor.forClass(Component.class);
            verify(sender, atLeast(4)).sendMessage(captor.capture());

            List<String> messages = captor.getAllValues().stream().map(RecipeCommandTest::plain).toList();
            assertThat(messages).anyMatch(msg -> msg.contains("列出所有配方"));
            assertThat(messages).anyMatch(msg -> msg.contains("重载配方配置"));
            assertThat(messages).anyMatch(msg -> msg.contains("显示配方数量"));
        }
    }

    // ==================== Integration Tests ====================

    @Nested
    @DisplayName("Integration")
    class Integration {

        @Test
        @DisplayName("Should handle multiple commands in sequence")
        void multipleCommands() {
            when(service.getRecipeList()).thenReturn(Arrays.asList("recipe1"));
            when(service.reloadRecipes(any(ReloadReport.class), eq(sender))).thenReturn(2);
            when(service.getRecipeCount()).thenReturn(2);

            command.listRecipes(sender);
            command.reloadRecipes(sender);
            command.showCount(sender);

            verify(service).getRecipeList();
            verify(service).reloadRecipes(any(ReloadReport.class), eq(sender));
            verify(service).getRecipeCount();
            verify(sender, atLeast(3)).sendMessage(any(Component.class));
        }

        @Test
        @DisplayName("Should work with different sender types")
        void differentSenders() {
            when(service.getRecipeCount()).thenReturn(5);

            command.showCount(sender);
            command.showCount(console);

            verify(service, times(2)).getRecipeCount();
            verify(sender).sendMessage(any(Component.class));
            verify(console).sendMessage(any(Component.class));
        }

        @Test
        @DisplayName("Should handle service returning null gracefully")
        void handleNullService() {
            when(service.getRecipeList()).thenReturn(null);

            // Should not throw exception
            assertThatCode(() -> command.listRecipes(sender))
                    .doesNotThrowAnyException();
        }
    }

    // ==================== Service Interaction ====================

    @Nested
    @DisplayName("Service Interaction")
    class ServiceInteraction {

        @Test
        @DisplayName("list should call getRecipeList exactly once")
        void listCallsOnce() {
            when(service.getRecipeList()).thenReturn(Collections.emptyList());

            command.listRecipes(sender);

            verify(service, times(1)).getRecipeList();
        }

        @Test
        @DisplayName("reload should call reloadRecipes exactly once")
        void reloadCallsOnce() {
            when(service.reloadRecipes(any(ReloadReport.class), eq(sender))).thenReturn(0);

            command.reloadRecipes(sender);

            verify(service, times(1)).reloadRecipes(any(ReloadReport.class), eq(sender));
        }

        @Test
        @DisplayName("count should call getRecipeCount exactly once")
        void countCallsOnce() {
            when(service.getRecipeCount()).thenReturn(0);

            command.showCount(sender);

            verify(service, times(1)).getRecipeCount();
        }

        @Test
        @DisplayName("help should not call service")
        void helpNoService() {
            command.handleHelp(sender);

            verifyNoInteractions(service);
        }
    }
}
