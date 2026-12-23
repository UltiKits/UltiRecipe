package com.ultikits.plugins.recipe;

import com.ultikits.plugins.recipe.service.RecipeService;
import com.ultikits.plugins.recipe.text.RecipeMessages;
import com.ultikits.ultitools.abstracts.ReloadReport;
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.UltiToolsModule;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;

/**
 * UltiRecipe - Custom recipe management plugin for Minecraft servers.
 * <p>
 * Features:
 * - Create custom shaped recipes via YAML configuration
 * - Support for all vanilla materials
 * - Hot reload recipes without server restart
 * - Simple and intuitive configuration format
 * </p>
 * <p>
 * This plugin is part of the UltiKits ecosystem and requires UltiTools-API.
 * </p>
 *
 * @author wisdomme
 * @version 1.0.0
 */
@UltiToolsModule(scanBasePackages = {"com.ultikits.plugins.recipe"})
public class UltiRecipe extends UltiToolsPlugin {

    @Autowired
    private Messages messages;

    @Override
    public boolean registerSelf() {
        // Initialize recipe service
        RecipeService recipeService = getBeanRegistry().getBean(RecipeService.class);
        if (recipeService != null) {
            int count = recipeService.initRecipes();
            getLogger().info(RecipeMessages.serverPlain(messages, "recipe.log.registered_count", Arg.number("count", count)));
        }

        getLogger().info(RecipeMessages.serverPlain(messages, "recipe.log.enabled"));
        return true;
    }

    @Override
    protected void onUnregister() {
        // Remove all custom recipes
        RecipeService recipeService = getBeanRegistry().getBean(RecipeService.class);
        if (recipeService != null) {
            recipeService.removeRecipes();
        }

        getLogger().info(RecipeMessages.serverPlain(messages, "recipe.log.disabled"));
    }

    /**
     * Reloads the recipes after the framework's own reload steps. A {@code config/recipes.yml} that could
     * not be read again is recorded in {@code report}, so {@code /ul reload UltiRecipe} replies that the
     * reload was partial; the recipes loaded before stay registered (UltiKits/UltiRecipe#30).
     */
    @Override
    protected void onReload(ReloadReport report) {
        RecipeService recipeService = getBeanRegistry().getBean(RecipeService.class);
        if (recipeService != null) {
            int count = recipeService.reloadRecipes(report);
            getLogger().info(RecipeMessages.serverPlain(messages, "recipe.log.reloaded_count", Arg.number("count", count)));
        }
    }
}
