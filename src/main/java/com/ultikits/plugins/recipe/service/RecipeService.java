package com.ultikits.plugins.recipe.service;

import com.ultikits.plugins.recipe.config.RecipeConfig;
import com.ultikits.plugins.recipe.config.RecipeProblem;
import com.ultikits.plugins.recipe.text.LegacyConfigText;
import com.ultikits.plugins.recipe.text.RecipeMessages;
import com.ultikits.ultitools.abstracts.ReloadReport;
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.ConditionalOnConfig;
import com.ultikits.ultitools.annotations.EventListener;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.exceptions.ConfigurationException;
import com.ultikits.ultitools.interfaces.impl.logger.PluginLogger;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service for managing custom recipes.
 * <p>
 * Handles recipe registration, removal, and reloading.
 * Only active when enabled in recipes.yml configuration.
 *
 * @author wisdomme
 * @version 1.0.0
 */
@Service
@EventListener
@ConditionalOnConfig(value = "config/recipes.yml", path = "enabled")
public class RecipeService implements Listener {

    @Autowired
    private UltiToolsPlugin plugin;

    @Autowired
    private RecipeConfig config;

    @Autowired
    private Messages messages;

    /**
     * Set of registered recipe keys for cleanup.
     */
    private final Set<NamespacedKey> registeredRecipes = new HashSet<>();

    // Keep the last successful recipes even if a replacement registry temporarily rejects them.
    private record LoadedRecipe(RecipeConfig.RecipeDefinition definition, ShapedRecipe recipe) {}

    private final Map<String, LoadedRecipe> loadedRecipes = new LinkedHashMap<>();

    /**
     * Plugin instance for NamespacedKey creation.
     * Package-private for testing.
     */
    Plugin pluginInstance;

    private PluginLogger getLogger() {
        return plugin.getLogger();
    }

    /**
     * Get the plugin instance for NamespacedKey creation.
     * Uses Bukkit plugin manager lookup in production, can be overridden in tests.
     */
    Plugin getPluginInstance() {
        if (pluginInstance == null) {
            pluginInstance = Bukkit.getPluginManager().getPlugin("UltiTools");
        }
        return pluginInstance;
    }

    /**
     * Initializes all recipes from configuration.
     * Only called when the service is active (enabled in config).
     *
     * @return the number of recipes registered
     */
    public int initRecipes() {
        Map<String, RecipeConfig.RecipeDefinition> recipes = config.getRecipes();

        if (recipes == null || recipes.isEmpty()) {
            getLogger().info(RecipeMessages.serverPlain(messages, "recipe.log.none_configured"));
            return 0;
        }

        int count = 0;
        for (Map.Entry<String, RecipeConfig.RecipeDefinition> entry : recipes.entrySet()) {
            String recipeName = entry.getKey();
            RecipeConfig.RecipeDefinition definition = entry.getValue();

            // A value that could not be read as a recipe never reaches registration, and is named with
            // the line this module has always written for it (UltiKits/UltiRecipe#32: the converter
            // keeps such a value in the map instead of letting the framework drop it unnamed). A recipe
            // that reads correctly but cannot be registered (an unusable name, for example) still
            // reports through the message it always did.
            RecipeProblem unreadable = unreadable(definition);
            if (unreadable != null) {
                getLogger().warn(RecipeMessages.serverPlain(messages, "recipe.log.skipped",
                        Arg.string("recipe", recipeName), Arg.text("reason", unreadable.message(messages))));
                continue;
            }

            try {
                if (registerRecipe(recipeName, definition)) {
                    count++;
                }
            } catch (Exception e) {
                logRegistrationFailure(recipeName, e);
            }
        }

        return count;
    }

    /**
     * Why a bound {@code recipes.<name>} value cannot be used as a recipe at all, or {@code null} when it
     * can be judged as one.
     * <p>
     * Three cases, each reported with the reason the 6.2 binder gave for the same value: an entry written
     * with no value ({@code hollow:}, which the framework keeps as {@code null}), a value the converter
     * could not read ({@link RecipeConfig.UnreadableRecipe}), and an ingredient written with no material
     * ({@code D:}), the first one in file order.
     */
    private static RecipeProblem unreadable(RecipeConfig.RecipeDefinition definition) {
        if (definition == null) {
            return RecipeProblem.entryWithNoValue();
        }
        if (definition instanceof RecipeConfig.UnreadableRecipe) {
            return ((RecipeConfig.UnreadableRecipe) definition).getProblem();
        }
        if (definition.getIngredients() != null) {
            for (Map.Entry<String, String> ingredient : definition.getIngredients().entrySet()) {
                if (ingredient.getValue() == null) {
                    return RecipeProblem.noValue("ingredients." + ingredient.getKey());
                }
            }
        }
        return null;
    }

    /**
     * Registers a single recipe.
     *
     * @param name       the recipe name
     * @param definition the recipe definition
     * @return true if registered successfully
     */
    private boolean registerRecipe(String name, RecipeConfig.RecipeDefinition definition) {
        // Validate definition: every part present and non-empty, and an output that names a material.
        // The converter keeps an absent part null and an empty one empty (UltiKits/UltiRecipe#32); the
        // 6.2 binder turned both into null for this guard, so the operator reads the same line.
        if (isAbsentOrEmpty(definition)) {
            getLogger().warn(RecipeMessages.serverPlain(messages, "recipe.log.invalid_definition", Arg.string("recipe", name)));
            return false;
        }

        // Enforce the constraints OutputItem's own fields declare (UltiKits/UltiRecipe#14). The
        // framework's validateFields() reads @NotEmpty/@Range only off the @ConfigEntry fields on
        // the entity itself and never recurses into a map value, so until this call the two
        // annotations on OutputItem were evaluated by nothing. This runs BEFORE createOutputItem
        // on purpose: an empty material used to reach Material.matchMaterial and come back as the
        // same "Invalid output material" line a misspelled material produces, so the log could
        // not tell a blank field from a typo. A violating entry is skipped on its own, named; the
        // rest of the file still registers, and nothing is clamped.
        RecipeProblem outputViolation = definition.getOutput().findConstraintViolation();
        if (outputViolation != null) {
            getLogger().warn(RecipeMessages.serverPlain(messages, "recipe.log.invalid_output", Arg.string("recipe", name),
                    Arg.text("reason", outputViolation.message(messages))));
            return false;
        }

        String outputMaterialName = definition.getOutput().getMaterial();
        Material outputMaterial = Material.matchMaterial(outputMaterialName);
        if (!isItemMaterial(outputMaterial)) {
            Arg[] args = {Arg.string("recipe", name), Arg.string("material", outputMaterialName)};
            getLogger().warn(outputMaterial == null
                    ? RecipeMessages.serverPlain(messages, "recipe.log.refused_output_material", args)
                    : RecipeMessages.serverPlain(messages, "recipe.log.refused_output_not_item", args));
            return false;
        }
        ItemStack output = createOutputItem(definition.getOutput(), outputMaterial);

        // Create recipe - use plugin instance for NamespacedKey since UltiToolsPlugin doesn't extend JavaPlugin
        NamespacedKey key = new NamespacedKey(getPluginInstance(), "ultirecipe_" + name);
        ShapedRecipe recipe = new ShapedRecipe(key, output);

        // Set shape
        List<String> shape = definition.getShape();
        if (shape.size() != 3) {
            getLogger().warn(RecipeMessages.serverPlain(messages, "recipe.log.refused_shape_rows",
                    Arg.string("recipe", name), Arg.string("shape", shape.toString())));
            return false;
        }
        recipe.shape(shape.get(0), shape.get(1), shape.get(2));

        // Resolve every ingredient before anything is registered. An ingredient the module cannot use
        // refuses the whole entry, naming the ingredient as written: skipping it and registering the
        // rest made the server register a different, craftable recipe the operator never wrote, or
        // fail with an opaque index error when nothing was left (UltiKits/UltiRecipe#21, maintainer
        // decision 2026-09-27). Every unusable ingredient is named, so one pass over the file finds
        // them all.
        Map<String, String> ingredients = definition.getIngredients();
        Map<Character, Material> resolved = new LinkedHashMap<>();
        boolean usable = true;
        for (Map.Entry<String, String> ingredient : ingredients.entrySet()) {
            String charKey = ingredient.getKey();
            String materialName = ingredient.getValue();

            if (charKey.length() != 1) {
                getLogger().warn(RecipeMessages.serverPlain(messages, "recipe.log.refused_ingredient_key",
                        Arg.string("recipe", name), Arg.string("ingredient", charKey)));
                usable = false;
                continue;
            }

            Material material = Material.matchMaterial(materialName);
            if (!isItemMaterial(material)) {
                Arg[] args = {Arg.string("recipe", name), Arg.string("ingredient", charKey), Arg.string("material", materialName)};
                getLogger().warn(material == null
                        ? RecipeMessages.serverPlain(messages, "recipe.log.refused_ingredient_material", args)
                        : RecipeMessages.serverPlain(messages, "recipe.log.refused_ingredient_not_item", args));
                usable = false;
                continue;
            }

            resolved.put(charKey.charAt(0), material);
        }
        // Every shape letter needs an entry under ingredients. Paper turns a letter without one into an
        // empty slot (CraftShapedRecipe#replaceUndefinedIngredientsWithEmpty), so registering it anyway
        // made a recipe that crafts from a pattern the operator never wrote. Each missing letter is named
        // once, as written, in the order the shape first uses it (UltiKits/UltiRecipe#29, maintainer
        // rule of 2026-09-27); a space is an empty slot, not a letter.
        Set<Character> named = new LinkedHashSet<>();
        for (String row : shape) {
            for (char letter : row.toCharArray()) {
                if (letter != ' ' && !ingredients.containsKey(String.valueOf(letter)) && named.add(letter)) {
                    getLogger().warn(RecipeMessages.serverPlain(messages, "recipe.log.refused_shape_letter",
                            Arg.string("recipe", name), Arg.string("ingredient", Character.toString(letter))));
                    usable = false;
                }
            }
        }
        if (!usable) {
            return false;
        }
        for (Map.Entry<Character, Material> ingredient : resolved.entrySet()) {
            recipe.setIngredient(ingredient.getKey(), ingredient.getValue());
        }

        addRecipe(name, recipe);
        loadedRecipes.put(name, new LoadedRecipe(definition, recipe));
        return true;
    }

    private void addRecipe(String name, ShapedRecipe recipe) {
        if (!Bukkit.addRecipe(recipe)) {
            throw new IllegalStateException("Bukkit.addRecipe returned false");
        }
        recordRegistration(name, recipe);
    }

    private void recordRegistration(String name, ShapedRecipe recipe) {
        registeredRecipes.add(recipe.getKey());
        getLogger().info(RecipeMessages.serverPlain(messages, "recipe.log.registered", Arg.string("recipe", name)));
    }

    @EventHandler
    public void onResourcesReloaded(ServerResourcesReloadedEvent event) {
        // Paper has replaced the registry. Never remove keys from the new registry or reread YAML.
        registeredRecipes.clear();
        Map<String, ShapedRecipe> pending = new LinkedHashMap<>();
        loadedRecipes.forEach((name, loaded) -> {
            if (Bukkit.getRecipe(loaded.recipe().getKey()) == null) {
                pending.put(name, loaded.recipe());
            } else {
                logRegistrationFailure(name, new IllegalStateException("Recipe key already in use"));
            }
        });
        if (pending.isEmpty()) {
            return;
        }

        // One batch avoids a full client sync per recipe. Its return value cannot identify individual failures.
        boolean interrupted = false;
        try {
            Bukkit.addRecipes(new ArrayList<>(pending.values()));
        } catch (RuntimeException e) {
            // A partial batch can leave later entries unprocessed. Retry only missing keys individually.
            interrupted = true;
        }
        for (var entry : pending.entrySet()) {
            String name = entry.getKey();
            ShapedRecipe recipe = entry.getValue();
            if (Bukkit.getRecipe(recipe.getKey()) != null) {
                recordRegistration(name, recipe);
            } else if (interrupted) {
                try {
                    addRecipe(name, recipe);
                } catch (RuntimeException e) {
                    logRegistrationFailure(name, e);
                }
            } else {
                logRegistrationFailure(name, new IllegalStateException("Bukkit.addRecipes rejected recipe"));
            }
        }
    }

    private void logRegistrationFailure(String name, Exception e) {
        getLogger().warn(RecipeMessages.serverPlain(messages, "recipe.log.register_failed",
                Arg.string("recipe", name), Arg.string("reason", String.valueOf(e.getMessage()))));
    }

    /**
     * Whether a definition lacks a part a recipe needs: no output, an output with no material, or a shape
     * or ingredient map that is absent or empty.
     */
    private static boolean isAbsentOrEmpty(RecipeConfig.RecipeDefinition definition) {
        return definition.getOutput() == null || definition.getOutput().getMaterial() == null
                || definition.getShape() == null || definition.getShape().isEmpty()
                || definition.getIngredients() == null || definition.getIngredients().isEmpty();
    }

    /**
     * Creates an output ItemStack from configuration.
     *
     * @param outputConfig the output configuration
     * @param material the validated item material
     * @return the created ItemStack
     */
    private ItemStack createOutputItem(RecipeConfig.OutputItem outputConfig, Material material) {
        ItemStack item = new ItemStack(material, outputConfig.getAmount());
        ItemMeta meta = item.getItemMeta();
        
        if (meta != null) {
            // Set custom name
            if (outputConfig.getName() != null && !outputConfig.getName().isEmpty()) {
                meta.displayName(LegacyConfigText.itemText(outputConfig.getName()));
            }
            
            // Set lore
            if (outputConfig.getLore() != null && !outputConfig.getLore().isEmpty()) {
                List<Component> lore = outputConfig.getLore().stream().map(LegacyConfigText::itemText).toList();
                meta.lore(lore);
            }
            
            item.setItemMeta(meta);
        }

        return item;
    }

    private static boolean isItemMaterial(Material material) {
        return material != null && !material.isAir() && material.isItem();
    }

    /**
     * Removes all registered custom recipes.
     */
    public void removeRecipes() {
        removeRegisteredRecipes();
        loadedRecipes.clear();
    }

    private void removeRegisteredRecipes() {
        for (NamespacedKey key : registeredRecipes) {
            Bukkit.removeRecipe(key);
            getLogger().info(RecipeMessages.serverPlain(messages, "recipe.log.removed", Arg.string("recipe", key.getKey())));
        }
        registeredRecipes.clear();
    }

    /**
     * Reloads all recipes: reads {@code config/recipes.yml} again, then removes the registered
     * recipes and registers the file's recipes.
     * <p>
     * {@code /recipe reload} calls this directly, outside the framework's own reload, so without the
     * read here it re-registered the recipes held in memory since start-up and an edit to the file
     * never took effect (UltiKits/UltiRecipe#12). The file is read before anything is removed: if it
     * cannot be read, the recipes loaded before are registered again and the error is logged.
     *
     * @return the number of recipes registered after reload
     */
    public int reloadRecipes() {
        return reloadRecipes(new ReloadReport());
    }

    /**
     * Reloads all recipes as {@link #reloadRecipes()} does, and records in {@code report} what did not
     * reload: a {@code config/recipes.yml} that could not be read again is recorded with
     * {@link ReloadReport#partial(String)}, naming the file and the error, so {@code /ul reload UltiRecipe}
     * replies that the reload was partial instead of a plain success (UltiKits/UltiRecipe#30, framework
     * UltiTools-Reborn#529). The recipes loaded before are still registered again, as before.
     * <p>
     * Two failures count as "could not be read again": an {@code IOException}, and the
     * {@code ConfigurationException} the framework throws for an unreadable or unparseable file once
     * UltiTools-Reborn#589 is fixed, leaving the configuration as it was. Both are recorded the same way;
     * neither fails the reload.
     *
     * @param report the report the framework handed to the module's reload hook
     * @return the number of recipes registered after reload
     */
    public int reloadRecipes(ReloadReport report) {
        return reloadRecipes(report, Audience.empty());
    }

    /** Reloads recipes with the partial reason rendered for the command recipient. */
    public int reloadRecipes(ReloadReport report, Audience viewer) {
        try {
            config.reload();
        } catch (IOException | ConfigurationException e) {
            Arg reason = Arg.string("reason", String.valueOf(e.getMessage()));
            getLogger().warn(RecipeMessages.serverPlain(messages, "recipe.log.config_reload_failed", reason));
            report.partial(RecipeMessages.plain(messages, viewer, "recipe.reload.partial_config", reason));
        }
        removeRegisteredRecipes();
        // Keep retry eligibility through a conflict only for unchanged definitions.
        var current = config.getRecipes();
        loadedRecipes.entrySet().removeIf(entry -> current == null
                || !entry.getValue().definition().equals(current.get(entry.getKey())));
        return initRecipes();
    }

    /**
     * Gets the list of registered recipe names.
     *
     * @return list of recipe names
     */
    public List<String> getRecipeList() {
        return registeredRecipes.stream()
                .map(key -> key.getKey().replace("ultirecipe_", ""))
                .collect(Collectors.toList());
    }

    /**
     * Gets the count of registered recipes.
     *
     * @return the number of registered recipes
     */
    public int getRecipeCount() {
        return registeredRecipes.size();
    }
}
