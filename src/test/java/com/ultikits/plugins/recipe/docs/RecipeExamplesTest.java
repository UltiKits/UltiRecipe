package com.ultikits.plugins.recipe.docs;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class RecipeExamplesTest {
    @Test
    void readmeUsesTheShippedEggAndADistinctSwordPattern() throws Exception {
        String readme = Files.readString(Path.of("README.md"));
        String template = Files.readString(Path.of("src/main/resources/config/recipes.yml"));
        String egg = template.substring(template.indexOf("# recipes:")).replaceAll("(?m)^# ", "");

        assertThat(readme).doesNotContain("amount: 9", "compressed_iron:");
        assertThat(readme).contains(egg.stripTrailing(), """
                    shape:
                      - "D D"
                      - " S "
                      - "D D"
                """);
    }
}
