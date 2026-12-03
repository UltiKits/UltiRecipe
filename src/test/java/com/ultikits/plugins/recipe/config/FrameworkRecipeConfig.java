package com.ultikits.plugins.recipe.config;

import com.ultikits.plugins.recipe.UltiRecipe;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Support for file-backed binder tests that need to preserve an exact YAML document. */
public final class FrameworkRecipeConfig {

    /** The module-relative path of the file, as {@code RecipeConfig} declares it. */
    public static final String PATH = RecipeConfig.class
            .getAnnotation(com.ultikits.ultitools.annotations.ConfigEntity.class).value();

    private FrameworkRecipeConfig() {
    }

    /** The file {@link #load} reads, under {@code dir}. */
    public static File file(Path dir) {
        return new File(dir.toFile(), PATH);
    }

    /** Writes {@code text} as {@code config/recipes.yml} under {@code dir}, creating the folder. */
    public static void write(Path dir, String text) throws IOException {
        File file = file(dir);
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    /** The bytes of {@code config/recipes.yml} under {@code dir}, as text. */
    public static String read(Path dir) throws IOException {
        return new String(Files.readAllBytes(file(dir).toPath()), StandardCharsets.UTF_8);
    }

    private static JavaPlugin framework() {
        return (JavaPlugin) Bukkit.getPluginManager().getPlugin("UltiTools");
    }

    public static Path moduleDirectory() {
        return framework().getDataFolder().toPath().resolve("pluginConfig/UltiRecipe");
    }

    public static Path fixtureDirectory() throws IOException {
        return Files.createTempDirectory(moduleDirectory(), "test-config-");
    }

    public static RecipeConfig load(Path dir, String language, UltiRecipe module) throws IOException {
        setFallbackLanguage(language);
        String path = moduleDirectory().relativize(file(dir).toPath()).toString();
        var config = new RecipeConfig(path);
        config.init(module);
        return config;
    }

    public static void setFallbackLanguage(String language) {
        framework().getConfig().set("fallback-language", language);
    }

}
