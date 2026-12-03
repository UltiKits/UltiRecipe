package com.ultikits.plugins.recipe.i18n;

import com.ultikits.plugins.recipe.RecipeTestLog;
import com.ultikits.plugins.recipe.UltiRecipe;
import com.ultikits.plugins.recipe.text.RecipeMessages;
import com.ultikits.plugins.recipe.config.FrameworkRecipeConfig;
import com.ultikits.plugins.recipe.config.RecipeConfig;
import com.ultikits.plugins.recipe.service.RecipeService;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import static com.ultikits.ultitools.text.Arg.string;
import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(UltiRecipe.class)
@DisplayName("RecipeService console lines follow the language setting")
class RecipeLogLanguageTest {

    @Autowired
    private RecipeService service;
    @Autowired
    private RecipeConfig config;
    @Autowired
    private UltiRecipe module;
    @Autowired
    private Messages messages;
    private RecipeTestLog log;
    private Path fixture;

    @BeforeEach
    void setUp() throws Exception {
        fixture = FrameworkRecipeConfig.fixtureDirectory();
        FrameworkRecipeConfig.setFallbackLanguage("zh");
        log = new RecipeTestLog();
    }

    @AfterEach
    void tearDown() {
        log.close();
        service.removeRecipes();
        config.setRecipes(Map.of());
    }

    private String render(String key, Arg... args) {
        return RecipeMessages.serverPlain(messages, key, args);
    }

    private String skipped(String recipe, String reason, Arg... args) {
        return render("recipe.log.skipped", string("recipe", recipe),
                string("reason", render("recipe.reason." + reason, args)));
    }

    private Arg foundText(String value) {
        return string("found", render("recipe.found.text", string("value", value)));
    }

    private Arg found(String kind) {
        return string("found", render("recipe.found." + kind));
    }

    private void givenRecipesYml(String yml) throws Exception {
        // The binder diagnostics depend on full documents with missing keys and non-map values.
        FrameworkRecipeConfig.write(fixture, yml);
        config.setRecipes(FrameworkRecipeConfig.load(fixture, "zh", module).getRecipes());
    }

    private static String recipe(String name, String material, String amount, String... shapeAndIngredients) {
        StringBuilder b = new StringBuilder("recipes:\n  " + name + ":\n    output:\n      material: " + material + "\n");
        if (amount != null) {
            b.append("      amount: ").append(amount).append('\n');
        }
        for (String line : shapeAndIngredients) {
            b.append(line).append('\n');
        }
        return b.toString();
    }

    private static final String[] THREE_ROWS_D = {"    shape:", "      - \"DDD\"", "      - \"DDD\"", "      - \"DDD\"",
            "    ingredients:", "      D: DIAMOND"};

    private List<String> warnings() {
        return log.messages(Level.WARNING);
    }

    private List<String> infos() {
        return log.messages(Level.INFO);
    }

    @Test
    @DisplayName("no recipes configured")
    void noneConfigured() {
        config.setRecipes(null);
        service.initRecipes();
        assertThat(render("recipe.log.none_configured")).isEqualTo("未配置任何自定义配方");
        assertThat(infos()).containsExactly(render("recipe.log.none_configured"));
    }

    @Test
    @DisplayName("a recipe that is not a mapping is skipped")
    void skipped() throws Exception {
        givenRecipesYml("recipes:\n  e: hello\n");
        service.initRecipes();
        assertThat(warnings()).containsExactly(skipped("e", "entry_expected_mapping", foundText("hello")));
    }

    @Test
    @DisplayName("a recipe that cannot be registered")
    void registerFailed() throws Exception {
        givenRecipesYml(recipe("bad name", "DIAMOND", null, THREE_ROWS_D));
        service.initRecipes();
        assertThat(warnings()).singleElement().asString().startsWith(render("recipe.log.register_failed", string("recipe", "bad name"), string("reason", "")));
    }

    @Test
    @DisplayName("a definition with no output")
    void invalidDefinition() {
        RecipeConfig.RecipeDefinition definition = new RecipeConfig.RecipeDefinition();
        definition.setOutput(null);
        Map<String, RecipeConfig.RecipeDefinition> recipes = new HashMap<>();
        recipes.put("invalid", definition);
        config.setRecipes(recipes);
        service.initRecipes();
        assertThat(warnings()).containsExactly(render("recipe.log.invalid_definition", string("recipe", "invalid")));
    }

    @Test
    @DisplayName("an output that violates its declared constraints")
    void invalidOutput() throws Exception {
        givenRecipesYml(recipe("big_stack", "DIAMOND", "100", THREE_ROWS_D));
        service.initRecipes();
        String reason = render("recipe.reason.out_of_range", string("path", "output.amount"),
                string("value", "100"), string("min", "1"), string("max", "64"));
        assertThat(warnings()).containsExactly(
                render("recipe.log.invalid_output", string("recipe", "big_stack"), string("reason", reason)));
    }

    @Test
    @DisplayName("the reason a recipe value cannot be bound is in the server's language, down to what was found")
    void bindingReasons() throws Exception {
        givenRecipesYml("recipes:\n  a:\n    output: DIAMOND\n"
                + "  b:\n    output:\n      material: DIAMOND\n      amount: lots\n"
                + "  c:\n    output:\n      material: DIAMOND\n    shape: DDD\n"
                + "  d:\n    output:\n      material: DIAMOND\n    shape:\n      - [x]\n"
                + "  e:\n    output:\n      material: DIAMOND\n    ingredients: D\n"
                + "  g:\n    output:\n      material: DIAMOND\n    shape:\n      -\n"
                + "  h:\n    output:\n      material: \"\"\n" + String.join("\n", THREE_ROWS_D) + "\n"
                + "  i: 5\n  j: true\n  k: [1]\n");
        service.initRecipes();
        assertThat(warnings()).containsExactlyInAnyOrder(
                skipped("a", "expected_mapping", string("path", "output"), foundText("DIAMOND")),
                skipped("b", "expected_number", string("path", "output.amount"), foundText("lots")),
                skipped("c", "expected_list", string("path", "shape"), foundText("DDD")),
                skipped("d", "expected_text", string("path", "shape"), found("list")),
                skipped("e", "expected_mapping", string("path", "ingredients"), foundText("D")),
                skipped("g", "empty_entry", string("path", "shape")),
                render("recipe.log.invalid_output", string("recipe", "h"), string("reason", render("recipe.reason.must_not_be_empty", string("path", "output.material")))),
                skipped("i", "entry_expected_mapping", found("number")),
                skipped("j", "entry_expected_mapping", found("boolean")),
                skipped("k", "entry_expected_mapping", found("list")));
    }

    @Test
    @DisplayName("an empty entry and an ingredient with no value (Bukkit's YAML dropped both; the 6.3.0 storage keeps them)")
    void reasonsForEmptyValues() throws Exception {
        givenRecipesYml("recipes:\n  f:\n    ingredients:\n      D:\n  l:\n");
        service.initRecipes();
        assertThat(warnings()).containsExactly(
                skipped("f", "no_value", string("path", "ingredients.D")),
                skipped("l", "entry_expected_mapping", found("nothing")));
    }

    @Test
    @DisplayName("a mapping found where text belongs is named in the server's language")
    void foundMapping() throws Exception {
        givenRecipesYml("recipes:\n  m:\n    output:\n      material:\n        x: 1\n");
        service.initRecipes();
        assertThat(warnings()).containsExactly(skipped("m", "expected_text", string("path", "output.material"), found("mapping")));
    }

    @Test
    @DisplayName("an output material that does not exist")
    void invalidOutputMaterial() throws Exception {
        givenRecipesYml(recipe("no_such", "NOT_A_MATERIAL", null, THREE_ROWS_D));
        service.initRecipes();
        assertThat(warnings()).containsExactly(render("recipe.log.refused_output_material", string("recipe", "no_such"), string("material", "NOT_A_MATERIAL")));
    }

    @Test
    @DisplayName("a shape without three rows")
    void shapeRows() throws Exception {
        givenRecipesYml(recipe("two_rows", "DIAMOND", null, "    shape:", "      - \"DD\"", "      - \"DD\"",
                "    ingredients:", "      D: DIAMOND"));
        service.initRecipes();
        assertThat(warnings()).containsExactly(render("recipe.log.refused_shape_rows", string("recipe", "two_rows"), string("shape", "[DD, DD]")));
    }

    @Test
    @DisplayName("an ingredient key longer than one character, and an unknown ingredient material")
    void ingredientLines() throws Exception {
        givenRecipesYml(recipe("odd", "DIAMOND", null, "    shape:", "      - \"DDD\"", "      - \"DDD\"",
                "      - \"DDD\"", "    ingredients:", "      D: DIAMOND", "      xx: COAL", "      Q: NOPE_NOT_REAL"));
        service.initRecipes();
        assertThat(warnings()).containsExactlyInAnyOrder(
                render("recipe.log.refused_ingredient_key", string("recipe", "odd"), string("ingredient", "xx")),
                render("recipe.log.refused_ingredient_material", string("recipe", "odd"), string("ingredient", "Q"), string("material", "NOPE_NOT_REAL")));
    }

    @Test
    @DisplayName("a shape letter with no ingredient (UltiKits/UltiRecipe#29)")
    void shapeLetterWithoutIngredient() throws Exception {
        givenRecipesYml(recipe("no_s", "DIAMOND", null, "    shape:", "      - \"DSD\"", "      - \"DSD\"",
                "      - \"DSD\"", "    ingredients:", "      D: DIAMOND"));
        service.initRecipes();
        assertThat(warnings()).containsExactly(render("recipe.log.refused_shape_letter", string("recipe", "no_s"), string("ingredient", "S")));
    }

    @Test
    @DisplayName("a registered recipe, then its removal")
    void registeredAndRemoved() throws Exception {
        givenRecipesYml(recipe("good_one", "DIAMOND", null, THREE_ROWS_D));
        assertThat(service.initRecipes()).isEqualTo(1);
        service.removeRecipes();
        assertThat(infos()).containsExactly(
                render("recipe.log.registered", string("recipe", "good_one")),
                render("recipe.log.removed", string("recipe", "ultirecipe_good_one")));
    }
}
