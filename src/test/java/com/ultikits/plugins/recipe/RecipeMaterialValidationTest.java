package com.ultikits.plugins.recipe;

import com.ultikits.plugins.recipe.config.FrameworkRecipeConfig;
import com.ultikits.plugins.recipe.service.RecipeService;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;

import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(value = UltiRecipe.class, config = @ConfigOverride(
        module = UltiRecipe.class, file = "config/recipes.yml", key = "recipes", value = """
                {good: {output: {material: 'minecraft:egg'}, shape: [AAA, AAA, AAA], ingredients: {A: STONE}},
                air_output: {output: {material: AIR}, shape: [AAA, AAA, AAA], ingredients: {A: STONE}},
                air_input: {output: {material: EGG}, shape: [AAA, AAA, AAA], ingredients: {A: AIR}},
                block_output: {output: {material: WATER}, shape: [AAA, AAA, AAA], ingredients: {A: STONE}},
                block_input: {output: {material: EGG}, shape: [AAA, AAA, AAA], ingredients: {A: WATER}},
                unknown_output: {output: {material: NOT_A_MATERIAL}, shape: [AAA, AAA, AAA], ingredients: {A: STONE}},
                unknown_input: {output: {material: EGG}, shape: [AAA, AAA, AAA], ingredients: {A: NOT_A_MATERIAL}}}
                """))
class RecipeMaterialValidationTest {
    @Autowired
    private RecipeService service;

    @Test
    void refusesAirAndBlockOnlyInputsAndOutputsWithoutLosingValidRecipes() {
        assertThat(service.getRecipeList()).containsExactly("good");
        assertThat(Bukkit.getRecipe(new NamespacedKey("ultitools", "ultirecipe_good"))).isNotNull();

        FrameworkRecipeConfig.setFallbackLanguage("en");
        service.removeRecipes();
        try (var log = new RecipeTestLog()) {
            assertThat(service.initRecipes()).isOne();
            assertThat(service.getRecipeList()).containsExactly("good");
            assertThat(log.messages(Level.WARNING)).containsExactlyInAnyOrder(
                    "Recipe 'air_output' not registered: output material 'AIR' is not an item",
                    "Recipe 'block_output' not registered: output material 'WATER' is not an item",
                    "Recipe 'air_input' not registered: ingredient 'A' names a material that is not an item: 'AIR'",
                    "Recipe 'block_input' not registered: ingredient 'A' names a material that is not an item: 'WATER'",
                    "Recipe 'unknown_output' not registered: unknown output material 'NOT_A_MATERIAL'",
                    "Recipe 'unknown_input' not registered: ingredient 'A' names an unknown material 'NOT_A_MATERIAL'");
        }
    }
}
