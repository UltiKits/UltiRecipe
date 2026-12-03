package com.ultikits.plugins.recipe.commands;

import com.ultikits.plugins.recipe.service.RecipeService;
import com.ultikits.ultitools.abstracts.ReloadReport;
import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.ConditionalOnConfig;
import com.ultikits.ultitools.annotations.command.*;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * Command for managing custom recipes.
 * <p>
 * Commands:
 * - /recipe list - List all registered recipes
 * - /recipe reload - Reload recipes from configuration
 * - /recipe count - Show the number of registered recipes
 * <p>
 * Only registered when recipes are enabled in configuration.
 *
 * @author wisdomme
 * @version 1.0.0
 */
@CmdTarget(CmdTarget.CmdTargetType.BOTH)
@CmdExecutor(
    alias = {"recipe", "ultirecipe"},
    permission = "ultirecipe.admin",
    description = "recipe.command.description"
)
@ConditionalOnConfig(value = "config/recipes.yml", path = "enabled")
public class RecipeCommand extends BaseCommandExecutor {

    @Autowired
    private Messages messages;

    @Autowired
    private RecipeService recipeService;

    /**
     * List all registered recipes.
     */
    @CmdMapping(format = "list")
    public void listRecipes(@CmdSender CommandSender sender) {
        List<String> recipes = recipeService.getRecipeList();

        if (recipes == null || recipes.isEmpty()) {
            messages.send(sender, messages.key("recipe.list.empty"));
            return;
        }

        messages.send(sender, messages.key("recipe.list.header"));
        for (String recipe : recipes) {
            messages.send(sender, messages.key("recipe.list.entry"), Arg.string("recipe", recipe));
        }
        messages.send(sender, messages.key("recipe.list.total"), Arg.number("count", recipes.size()));
    }

    /**
     * Reload recipes from configuration.
     * <p>
     * A re-read of {@code config/recipes.yml} that failed is not a success: the reply says the reload was
     * partial and gives the count still registered and the reason, as {@code /ul reload UltiRecipe} does
     * through the framework's reload report (UltiKits/UltiRecipe#33, #30).
     */
    @CmdMapping(format = "reload")
    public void reloadRecipes(@CmdSender CommandSender sender) {
        ReloadReport report = new ReloadReport();
        int count = recipeService.reloadRecipes(report, sender);
        if (report.isPartial()) {
            messages.send(sender, messages.key("recipe.reload.partial"), Arg.number("count", count),
                    Arg.string("reason", String.join("; ", report.getPartialReasons())));
            return;
        }
        messages.send(sender, messages.key("recipe.reload.success"), Arg.number("count", count));
    }

    /**
     * Show recipe count.
     */
    @CmdMapping(format = "count")
    public void showCount(@CmdSender CommandSender sender) {
        int count = recipeService.getRecipeCount();
        messages.send(sender, messages.key("recipe.count.current"), Arg.number("count", count));
    }

    @Override
    protected void handleHelp(CommandSender sender) {
        messages.send(sender, messages.key("recipe.help.header"));
        messages.send(sender, messages.key("recipe.help.list"));
        messages.send(sender, messages.key("recipe.help.reload"));
        messages.send(sender, messages.key("recipe.help.count"));
    }
}
