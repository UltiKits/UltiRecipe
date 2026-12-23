package com.ultikits.plugins.recipe.config;

import com.ultikits.plugins.recipe.UltiRecipe;
import com.ultikits.plugins.recipe.service.RecipeService;
import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ShapedRecipe;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests the shipped template, not a second handwritten copy of its recipe (#23). */
@UltiToolsTest(UltiRecipe.class)
class RecipeExampleResourceTest {
    @Autowired
    private UltiRecipe module;
    @Autowired
    private RecipeConfig config;
    @Autowired
    private RecipeService service;
    private Path fixture;
    private String jarModuleName;

    @BeforeEach
    void setUp() throws Exception {
        fixture = FrameworkRecipeConfig.fixtureDirectory();
        jarModuleName = "UltiRecipeExample" + UUID.randomUUID().toString().replace("-", "");
    }

    @AfterEach
    void tearDown() {
        service.removeRecipes();
        config.setRecipes(Map.of());
    }

    @TempDir
    Path tempDir;

    @ParameterizedTest
    @ValueSource(strings = {"en", "zh"})
    void shippedTemplateKeepsExistingDefaultsInBothLanguages(String language) throws Exception {
        FrameworkRecipeConfig.write(fixture, resourceText());

        RecipeConfig config = FrameworkRecipeConfig.load(fixture, language, module);

        assertThat(config.isEnabled()).isTrue();
        assertThat(config.getRecipes()).isEmpty();
        assertThat(config.isModifiedSinceSnapshot()).isFalse();
        assertThat(FrameworkRecipeConfig.read(fixture)).contains("#   example_egg:", "#       material: EGG");
        assertThat(resourceText()).doesNotContainPattern("[\\u4e00-\\u9fff]");
    }

    @Test
    void uncommentedShippedExampleRegistersTheExactRecipeWithoutFixedLanguageText() throws Exception {
        String shipped = resourceText();
        int exampleStart = shipped.indexOf("# recipes:\n");
        assertThat(exampleStart).as("one complete opt-in YAML block").isGreaterThanOrEqualTo(0);
        String activated = "enabled: true\n" + shipped.substring(exampleStart).replaceAll("(?m)^# ?", "");
        // Activate the exact bundled example; an override would duplicate its content.
        FrameworkRecipeConfig.write(fixture, activated);
        config.setRecipes(FrameworkRecipeConfig.load(fixture, "en", module).getRecipes());
        assertThat(config.getRecipes()).containsOnlyKeys("example_egg");
        RecipeConfig.OutputItem output = config.getRecipes().get("example_egg").getOutput();
        assertThat(output.getName()).isNull();
        assertThat(output.getLore()).isNull();

        assertThat(service.initRecipes()).isEqualTo(1);
        ShapedRecipe recipe = (ShapedRecipe) Bukkit.getRecipe(
                new NamespacedKey("ultitools", "ultirecipe_example_egg"));
        assertThat(recipe).isNotNull();
        assertThat(recipe.getShape()).containsExactly("AAA", "AWA", "W W");
        assertThat(recipe.getIngredientMap().get('A').getType()).isEqualTo(Material.APPLE);
        assertThat(recipe.getIngredientMap().get('W').getType()).isEqualTo(Material.DARK_OAK_WOOD);
        assertThat(recipe.getResult().getType()).isEqualTo(Material.EGG);
        assertThat(recipe.getResult().getAmount()).isEqualTo(1);
        assertThat(recipe.getResult().getItemMeta().hasDisplayName()).isFalse();
        assertThat(recipe.getResult().getItemMeta().hasLore()).isFalse();
    }

    @Test
    void realFrameworkExtractionCreatesTheMissingConfigAndKeepsItOnSecondStart() throws Exception {
        FrameworkRecipeConfig.setFallbackLanguage("en");
        var directory = jarModuleDirectory();
        assertThat(FrameworkRecipeConfig.file(directory)).doesNotExist();
        var first = startJarModule();
        String loadedTemplate = resourceText()
                .replace("enabled: true\n", "# Whether the custom recipe feature is enabled\nenabled: true\n")
                .replace("recipes: {}\n", "# List of custom recipes\nrecipes: {}\n");
        assertThat(FrameworkRecipeConfig.read(directory)).isEqualTo(loadedTemplate);
        var config = boundConfig(first);
        assertThat(config.getClass().getMethod("getRecipes").invoke(config)).isEqualTo(Map.of());
        byte[] firstStart = Files.readAllBytes(FrameworkRecipeConfig.file(directory).toPath());

        startJarModule();

        assertThat(Files.readAllBytes(FrameworkRecipeConfig.file(directory).toPath())).isEqualTo(firstStart);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "# Operator chose no recipes\nenabled: true\n# My empty map\nrecipes: {}\n",
            "# Operator disabled the module\nenabled: false\n# My recipes\nrecipes: {}\n",
            "# Operator's enabled setting\nenabled: true\n# My recipe and notes\nrecipes:\n  own_recipe: not a mapping\n",
            "# Invalid YAML is still operator content\nrecipes: [unclosed\n"
    })
    void realFrameworkExtractionNeverOverwritesAnExistingOperatorFile(String operatorText) throws Exception {
        // Exact pre-existing operator bytes, including malformed YAML, are not a startup override.
        var directory = jarModuleDirectory();
        FrameworkRecipeConfig.write(directory, operatorText);
        byte[] before = Files.readAllBytes(FrameworkRecipeConfig.file(directory).toPath());

        startJarModule();
        var second = startJarModule();
        var config = boundConfig(second);
        if (!operatorText.contains("[unclosed")) {
            assertThat(config.isModifiedSinceSnapshot()).isFalse();
        }

        assertThat(Files.readAllBytes(FrameworkRecipeConfig.file(directory).toPath())).isEqualTo(before);
    }

    private static String resourceText() throws Exception {
        return new String(resourceBytes(FrameworkRecipeConfig.PATH), StandardCharsets.UTF_8);
    }

    private static byte[] resourceBytes(String path) throws Exception {
        try (InputStream input = RecipeExampleResourceTest.class.getClassLoader().getResourceAsStream(path)) {
            assertThat(input).as("bundled resource: " + path).isNotNull();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private Path jarModuleDirectory() {
        return FrameworkRecipeConfig.moduleDirectory().resolveSibling(jarModuleName);
    }

    /** The config entity the framework bound for {@code instance}, whose class belongs to that JAR's loader. */
    private static AbstractConfigEntity boundConfig(UltiToolsPlugin instance) throws Exception {
        var type = instance.getClass().getClassLoader().loadClass(RecipeConfig.class.getName());
        assertThat(type.getClassLoader()).isSameAs(instance.getClass().getClassLoader());
        var config = instance.getConfig(type.asSubclass(AbstractConfigEntity.class));
        assertThat(config).as("config entity discovered in the module's own JAR").isNotNull();
        return config;
    }

    /** Every compiled module class, as the packaged JAR ships them: config entities are only discovered there. */
    private static List<String> moduleClassEntries() throws Exception {
        Path classes = Path.of(UltiRecipe.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        try (var files = Files.walk(classes)) {
            return files.filter(file -> file.toString().endsWith(".class"))
                    .map(file -> classes.relativize(file).toString().replace(File.separatorChar, '/')).toList();
        }
    }

    private UltiToolsPlugin startJarModule() throws Exception {
        String className = UltiRecipe.class.getName();
        List<String> entries = new ArrayList<>(moduleClassEntries());
        entries.addAll(List.of(FrameworkRecipeConfig.PATH, "messages/zh.yml", "messages/en.yml"));
        Path jar = Files.createTempFile(tempDir, "example-module-", ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            for (String path : entries) {
                output.putNextEntry(new JarEntry(path));
                output.write(resourceBytes(path));
                output.closeEntry();
            }
            output.putNextEntry(new JarEntry("plugin.yml"));
            String descriptor = new String(resourceBytes("plugin.yml"), StandardCharsets.UTF_8)
                    .replace("name: UltiRecipe", "name: " + jarModuleName);
            output.write(descriptor.getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
        }
        try (URLClassLoader loader = new URLClassLoader(new URL[]{jar.toUri().toURL()}, getClass().getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                synchronized (getClassLoadingLock(name)) {
                    if (findResource(name.replace('.', '/') + ".class") == null) {
                        return super.loadClass(name, resolve);
                    }
                    Class<?> type = findLoadedClass(name);
                    if (type == null) {
                        type = findClass(name);
                    }
                    if (resolve) {
                        resolveClass(type);
                    }
                    return type;
                }
            }
        }) {
            var type = loader.loadClass(className);
            assertThat(type.getProtectionDomain().getCodeSource().getLocation()).isEqualTo(jar.toUri().toURL());
            var instance = (UltiToolsPlugin) type.getConstructor().newInstance();
            assertThat(instance.getPluginName()).isEqualTo(jarModuleName);
            return instance;
        }
    }
}
