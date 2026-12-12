package com.ultikits.plugins.recipe.docs;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class RecipeConfigJavadocTest {
    @Test
    void bothSwordExamplesUseFourDiamondsAroundAStick() throws Exception {
        String source = Files.readString(Path.of(
                "src/main/java/com/ultikits/plugins/recipe/config/RecipeConfig.java"));
        assertThat(source.lines().map(String::strip).toList()).containsSubsequence(
                "*     shape:", "*       - \"D D\"", "*       - \" S \"", "*       - \"D D\"",
                "* Example: [\"D D\", \" S \", \"D D\"]");
    }
}
