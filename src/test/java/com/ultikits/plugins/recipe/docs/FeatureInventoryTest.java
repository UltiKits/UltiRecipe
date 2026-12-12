package com.ultikits.plugins.recipe.docs;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class FeatureInventoryTest {
    private static final Path ROOT = Path.of("src/main/java/com/ultikits/plugins/recipe");

    @Test
    void inventoryCountsSourcesAndConfigurationRows() throws Exception {
        String features = Files.readString(Path.of("FEATURES.md"));
        try (var files = Files.walk(ROOT)) {
            long sources = files.filter(path -> path.toString().endsWith(".java")).count();
            assertThat(features).as("Java source count").contains(", " + sources + " source files total)");
        }
        long rows = features.lines().filter(line -> line.contains(" | config | ")).count();
        boolean hasReadme = features.lines().anyMatch(line -> line.startsWith("| ultirecipe.config.recipes.readme |"));
        long baseRows = hasReadme ? rows - 1 : rows;
        assertThat(features).contains("The " + baseRows + " configuration rows cover",
                "(" + (baseRows + 1) + " configuration rows when README examples are listed separately).");
    }

    @Test
    void commandLocationsMatchTheirAnnotations() throws Exception {
        String features = Files.readString(Path.of("FEATURES.md"));
        var lines = Files.readAllLines(ROOT.resolve("commands/RecipeCommand.java"));
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (line.startsWith("@CmdExecutor") || line.startsWith("@ConditionalOnConfig")) {
                assertThat(features).as(line).contains("RecipeCommand.java:" + (i + 1) + "`");
            } else if (line.startsWith("@CmdMapping")) {
                String command = line.split("\"")[1];
                assertThat(features).contains(":" + (i + 1) + "` (`" + command + "`)");
            }
        }
    }
}
