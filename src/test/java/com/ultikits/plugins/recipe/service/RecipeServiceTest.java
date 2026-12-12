package com.ultikits.plugins.recipe.service;

import com.ultikits.plugins.recipe.RecipeTestLog;
import com.ultikits.plugins.recipe.UltiRecipe;
import com.ultikits.plugins.recipe.config.FrameworkRecipeConfig;
import com.ultikits.plugins.recipe.config.RecipeConfig;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(value = UltiRecipe.class, config = @ConfigOverride(
        module = UltiRecipe.class, file = "config/recipes.yml", key = "recipes",
        value = """
                {custom_diamond: {output: {material: DIAMOND, name: '&a<green> & chips',
                lore: ['Plain', '&7First', 'Before &BSecond', '&OItalic&RReset', '&LBold', '&X&1&2&A&B&E&FHex']},
                shape: [xxx, xyx, xxx], ingredients: {x: COAL, y: STICK}}}
                """))
class RecipeServiceTest {
    @Autowired
    private RecipeService service;
    @Autowired
    private RecipeConfig config;
    @Autowired
    private UltiRecipe module;
    private Map<String, RecipeConfig.RecipeDefinition> bundledFixture;
    private RecipeTestLog log;

    @BeforeEach
    void setUp() {
        FrameworkRecipeConfig.setFallbackLanguage("en");
        bundledFixture = config.getRecipes();
        service.removeRecipes();
        log = new RecipeTestLog();
    }

    @AfterEach
    void tearDown() {
        log.close();
        service.removeRecipes();
        config.setRecipes(bundledFixture);
    }

    @Test
    void resourceReloadBatchesAvailableKeysAndLeavesConflictsAlone() {
        config.setRecipes(Map.of("first", recipe("EGG", 'A', "APPLE"),
                "second", recipe("BREAD", 'B', "WHEAT"), "taken", recipe("DIAMOND", 'C', "COAL")));
        assertThat(service.initRecipes()).isEqualTo(3);
        for (String name : service.getRecipeList()) {
            assertThat(Bukkit.removeRecipe(key(name))).isTrue();
        }
        var foreign = new ShapedRecipe(key("taken"), new ItemStack(Material.EMERALD));
        foreign.shape("A").setIngredient('A', Material.STICK);
        assertThat(Bukkit.addRecipe(foreign)).isTrue();
        try (var bukkit = org.mockito.Mockito.mockStatic(Bukkit.class, org.mockito.Mockito.CALLS_REAL_METHODS)) {
            Bukkit.getPluginManager().callEvent(new ServerResourcesReloadedEvent(
                    ServerResourcesReloadedEvent.Cause.COMMAND));
            bukkit.verify(() -> Bukkit.addRecipes(org.mockito.Mockito.any()));
            bukkit.verify(() -> Bukkit.addRecipe(org.mockito.Mockito.any()), org.mockito.Mockito.never());
            assertThat(service.getRecipeList()).containsExactlyInAnyOrder("first", "second");
            service.removeRecipes();
            assertThat(Bukkit.getRecipe(key("taken")).getResult().getType()).isEqualTo(Material.EMERALD);
        } finally {
            Bukkit.removeRecipe(key("taken"));
        }
    }

    @Test
    void resourceReloadRetriesUnchangedRecipesAfterManualReloadDuringConflict() throws Exception {
        String egg = "  egg: {output: {material: EGG}, shape: [AAA, AAA, AAA], ingredients: {A: APPLE}}\n";
        withReplacedFile("recipes:\n" + egg + egg.replace("egg:", "removed:") + egg.replace("egg:", "edited:"), 3);
        for (String name : service.getRecipeList()) {
            assertThat(Bukkit.removeRecipe(key(name))).isTrue();
        }
        var event = new ServerResourcesReloadedEvent(ServerResourcesReloadedEvent.Cause.COMMAND);
        try (var ignored = org.mockito.Mockito.mockStatic(Bukkit.class, call -> {
            if (call.getMethod().getName().startsWith("addRecipe")) {
                throw new IllegalStateException("Duplicate recipe key");
            }
            return call.callRealMethod();
        })) {
            Bukkit.getPluginManager().callEvent(event);
            withReplacedFile("recipes:\n" + egg + egg.replace("egg:", "edited:").replace("EGG", "BREAD"), 0);
            assertThat(service.getRecipeList()).isEmpty();
        }
        Bukkit.getPluginManager().callEvent(event);
        assertThat(service.getRecipeList()).containsExactly("egg");
        assertThat(Bukkit.getRecipe(key("egg"))).isNotNull();
    }

    @Test
    void resourceReloadRestoresOnlyLoadedRecipesWithoutReadingPendingEdits() throws Exception {
        assertThat(service.initRecipes()).isOne();
        var diamond = key("custom_diamond");
        withReplacedFile("recipes: {}\n", () -> {
            assertThat(Bukkit.removeRecipe(diamond)).isTrue();
            Bukkit.getPluginManager().callEvent(new ServerResourcesReloadedEvent(
                    ServerResourcesReloadedEvent.Cause.COMMAND));

            assertThat(Bukkit.getRecipe(diamond)).as("restored custom diamond").isNotNull();
            assertThat(service.getRecipeList()).containsExactly("custom_diamond");
            assertThat(service.getRecipeCount()).isOne();
        });
    }

    @Test
    void resourceReloadDropsRejectedKeysAndRetriesOnTheNextReload() {
        assertThat(service.initRecipes()).isOne();
        var diamond = key("custom_diamond");
        assertThat(Bukkit.removeRecipe(diamond)).isTrue();
        var event = new ServerResourcesReloadedEvent(ServerResourcesReloadedEvent.Cause.PLUGIN);
        try (var ignored = org.mockito.Mockito.mockStatic(Bukkit.class, call ->
                call.getMethod().getName().startsWith("addRecipe") ? false : call.callRealMethod())) {
            Bukkit.getPluginManager().callEvent(event);
            assertThat(service.getRecipeList()).isEmpty();
            assertThat(service.getRecipeCount()).isZero();
        }
        Bukkit.getPluginManager().callEvent(event);
        assertThat(Bukkit.getRecipe(diamond)).isNotNull();
        assertThat(service.getRecipeCount()).isOne();
    }

    @Test
    void passesLegacyConfiguredNameAndLoreAsComponents() {
        assertThat(service.initRecipes()).isOne();
        var registered = (ShapedRecipe) Bukkit.getRecipe(key("custom_diamond"));
        assertThat(registered).isNotNull();
        var meta = registered.getResult().getItemMeta();
        assertThat(meta.displayName()).isEqualTo(Component.text("<green> & chips", NamedTextColor.GREEN)
                .decoration(TextDecoration.ITALIC, false));
        assertThat(meta.lore()).containsExactly(
                Component.text("Plain"),
                Component.text("First", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("Before ").append(Component.text("Second", NamedTextColor.AQUA)
                        .decoration(TextDecoration.ITALIC, false)),
                Component.text().append(Component.text("Italic").decorate(TextDecoration.ITALIC),
                        Component.text("Reset").decoration(TextDecoration.ITALIC, false)).build(),
                Component.text("Bold").decorate(TextDecoration.BOLD),
                Component.text("Hex", TextColor.color(0x12ABEF)).decoration(TextDecoration.ITALIC, false));
    }

    @Test
    void noRecipes() {
        config.setRecipes(null);
        assertThat(service.initRecipes()).isZero();
        assertThat(log.messages(Level.INFO)).containsExactly("No custom recipes configured");
    }

    @Test
    void emptyRecipes() {
        config.setRecipes(Map.of());
        assertThat(service.initRecipes()).isZero();
    }

    @Test
    void registersTheExpectedNamespacedKey() {
        assertThat(service.initRecipes()).isOne();
        assertThat(Bukkit.getRecipe(key("custom_diamond"))).isInstanceOf(ShapedRecipe.class);
        assertThat(log.messages(Level.INFO)).containsExactly("Registered recipe: custom_diamond");
    }

    @Test
    void skipNullOutput() {
        config.setRecipes(Map.of("invalid", new RecipeConfig.RecipeDefinition()));
        assertRefused("Invalid recipe definition for: invalid");
    }

    @Test
    void skipNullShape() {
        var recipe = recipe("DIAMOND", 'A', "STONE");
        recipe.setShape(null);
        config.setRecipes(Map.of("invalid", recipe));
        assertRefused("Invalid recipe definition for: invalid");
    }

    @Test
    void skipInvalidMaterial() {
        config.setRecipes(Map.of("invalid", recipe("INVALID_MATERIAL", 'A', "DIAMOND")));
        assertRefused("Recipe 'invalid' not registered: unknown output material 'INVALID_MATERIAL'");
    }

    @Test
    void handlesExceptionsDuringRecipeRegistration() {
        config.setRecipes(Map.of("bad name", recipe("DIAMOND", 'A', "STONE")));
        assertThat(service.initRecipes()).isZero();
        assertThat(log.messages(Level.WARNING)).singleElement().asString().startsWith("Failed to register recipe: bad name - ");
    }

    @Test
    void removeAllRecipes() {
        config.setRecipes(Map.of("test1", recipe("EGG", 'A', "APPLE"), "test2", recipe("EMERALD", 'B', "COAL")));
        assertThat(service.initRecipes()).isEqualTo(2);
        assertThat(Bukkit.getRecipe(key("test1"))).isNotNull();
        assertThat(Bukkit.getRecipe(key("test2"))).isNotNull();

        service.removeRecipes();

        assertThat(Bukkit.getRecipe(key("test1"))).isNull();
        assertThat(Bukkit.getRecipe(key("test2"))).isNull();
        assertThat(service.getRecipeList()).isEmpty();
        assertThat(log.messages(Level.INFO).stream().filter(line -> line.startsWith("Removed recipe")))
                .containsExactlyInAnyOrder("Removed recipe: ultirecipe_test1", "Removed recipe: ultirecipe_test2");
    }

    @Test
    void emptyRegisteredRecipesLeaveUnrelatedRecipeAlone() {
        var unrelated = new ShapedRecipe(new NamespacedKey("fixture", "unrelated"),
                new ItemStack(Material.EGG));
        unrelated.shape("A");
        unrelated.setIngredient('A', Material.APPLE);
        assertThat(Bukkit.addRecipe(unrelated)).isTrue();
        try {
            service.removeRecipes();
            assertThat(Bukkit.getRecipe(unrelated.getKey())).isNotNull();
            assertThat(log.messages(Level.INFO)).isEmpty();
        } finally {
            Bukkit.removeRecipe(unrelated.getKey());
        }
    }

    @Test
    void reloadRemovesOldRecipesAndReadsTheNewOnes() throws Exception {
        assertThat(service.initRecipes()).isOne();
        assertThat(Bukkit.getRecipe(key("custom_diamond"))).isNotNull();
        withReplacedFile("""
                recipes:
                  first: {output: {material: EGG}, shape: [AAA, AAA, AAA], ingredients: {A: APPLE}}
                  second: {output: {material: DIAMOND}, shape: [BBB, BBB, BBB], ingredients: {B: STICK}}
                  third: {output: {material: GOLD_INGOT}, shape: [CCC, CCC, CCC], ingredients: {C: COAL}}
                  fourth: {output: {material: BREAD}, shape: [DDD, DDD, DDD], ingredients: {D: WHEAT}}
                  fifth: {output: {material: EMERALD}, shape: [EEE, EEE, EEE], ingredients: {E: CARROT}}
                """, 5);
        assertThat(Bukkit.getRecipe(key("custom_diamond"))).isNull();
        assertThat(service.getRecipeList()).containsExactlyInAnyOrder("first", "second", "third", "fourth", "fifth");
        assertThat(log.messages(Level.INFO)).containsOnlyOnce("Removed recipe: ultirecipe_custom_diamond");
        for (String name : service.getRecipeList()) {
            assertThat(Bukkit.getRecipe(key(name))).isNotNull();
            assertThat(log.messages(Level.INFO)).containsOnlyOnce("Registered recipe: " + name);
        }
    }

    @Test
    void reloadNoRecipes() throws Exception {
        assertThat(service.initRecipes()).isOne();
        withReplacedFile("recipes: {}\n", 0);
        assertThat(Bukkit.getRecipe(key("custom_diamond"))).isNull();
    }

    @Test
    void getRecipeNames() {
        config.setRecipes(Map.of("custom_diamond", recipe("DIAMOND", 'A', "APPLE"),
                "golden_egg", recipe("EGG", 'B', "GOLD_INGOT")));
        assertThat(service.initRecipes()).isEqualTo(2);
        assertThat(service.getRecipeList()).containsExactlyInAnyOrder("custom_diamond", "golden_egg");
    }

    @Test
    void emptyList() {
        assertThat(service.getRecipeList()).isEmpty();
    }

    @Test
    void getCount() {
        config.setRecipes(Map.of("one", recipe("EGG", 'A', "APPLE"), "two", recipe("EGG", 'B', "COAL"),
                "three", recipe("EGG", 'C', "STICK")));
        assertThat(service.initRecipes()).isEqualTo(3);
        assertThat(service.getRecipeCount()).isEqualTo(3);
    }

    @Test
    void zeroCount() {
        assertThat(service.getRecipeCount()).isZero();
    }

    @Test
    void wrongShapeSize() {
        var recipe = recipe("DIAMOND", 'x', "COAL");
        recipe.setShape(List.of("xxx", "xxx"));
        config.setRecipes(Map.of("wrong_shape", recipe));
        assertRefused("Recipe 'wrong_shape' not registered: the shape must have exactly 3 rows, found [xxx, xxx]");
    }

    @Test
    void multiCharKey() {
        var recipe = recipe("DIAMOND", 'x', "COAL");
        recipe.setIngredients(Map.of("xx", "COAL"));
        config.setRecipes(Map.of("multi_char", recipe));
        assertThat(service.initRecipes()).isZero();
        assertThat(log.messages(Level.WARNING)).contains(
                "Recipe 'multi_char' not registered: ingredient key 'xx' is not a single character");
    }

    @Test
    void unknownMaterial() {
        config.setRecipes(Map.of("unknown_mat", recipe("DIAMOND", 'x', "UNKNOWN_MATERIAL")));
        assertThat(service.initRecipes()).isZero();
        assertThat(log.messages(Level.WARNING)).contains(
                "Recipe 'unknown_mat' not registered: ingredient 'x' names an unknown material 'UNKNOWN_MATERIAL'");
    }

    private void withReplacedFile(String yaml, int count) throws Exception {
        withReplacedFile(yaml, () -> assertThat(service.reloadRecipes()).isEqualTo(count));
    }

    private void withReplacedFile(String yaml, Runnable check) throws Exception {
        var file = FrameworkRecipeConfig.file(FrameworkRecipeConfig.moduleDirectory()).toPath();
        byte[] original = Files.readAllBytes(file);
        try {
            // @ConfigOverride is applied before startup; this fixture is an operator edit before reload.
            Files.writeString(file, yaml);
            check.run();
        } finally {
            Files.write(file, original);
            config.init(module);
        }
    }

    private void assertRefused(String warning) {
        assertThat(service.initRecipes()).isZero();
        assertThat(log.messages(Level.WARNING)).containsExactly(warning);
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey("ultitools", "ultirecipe_" + name);
    }

    private static RecipeConfig.RecipeDefinition recipe(String material, char symbol, String ingredient) {
        var definition = new RecipeConfig.RecipeDefinition();
        var output = new RecipeConfig.OutputItem();
        output.setMaterial(material);
        definition.setOutput(output);
        String row = String.valueOf(symbol).repeat(3);
        definition.setShape(List.of(row, row, row));
        definition.setIngredients(Map.of(String.valueOf(symbol), ingredient));
        return definition;
    }
}
