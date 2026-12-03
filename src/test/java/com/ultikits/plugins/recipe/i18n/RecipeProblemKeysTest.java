package com.ultikits.plugins.recipe.i18n;

import com.ultikits.plugins.recipe.UltiRecipe;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every kind of recipe-binding reason has its own text in both catalogues, and the catalogues hold no
 * reason text that no kind produces.
 * <p>
 * The reasons are looked up by literal keys, which language guard 1 checks one by one; this test adds
 * the other direction, that no kind falls through to a missing case. It reaches {@code RecipeProblem}
 * by name so that it still compiles, and fails, on a tree without it.
 */
@DisplayName("Recipe-binding reasons: one catalogue text per kind")
@UltiToolsTest(UltiRecipe.class)
class RecipeProblemKeysTest {

    private static final String PROBLEM = "com.ultikits.plugins.recipe.config.RecipeProblem";
    @Autowired
    private Messages messages;

    @Test
    @DisplayName("each kind renders through exactly its own key, and the keys are exactly the catalogue's reason keys")
    void everyKindHasItsOwnKey() throws Exception {
        Class<?> problem = Class.forName(PROBLEM);
        Class<?> kind = Class.forName(PROBLEM + "$Kind");
        Method of = problem.getDeclaredMethod("of", kind, Object[].class);
        of.setAccessible(true);
        Method message = problem.getMethod("message", Messages.class);
        Set<String> rendered = new TreeSet<>();
        for (Object reasonKind : kind.getEnumConstants()) {
            Object reason = of.invoke(null, reasonKind, new Object[]{"a", "b", "c", "d"});
            var translated = (Text.Translated) message.invoke(reason, messages);
            assertThat(rendered.add(translated.key().path())).as("distinct key for %s", reasonKind).isTrue();
        }
        assertThat(rendered).hasSize(kind.getEnumConstants().length);
        for (var catalogue : UltiRecipeLanguageCatalogueTest.loadModuleCatalogues()) {
            Set<String> reasonKeys = new TreeSet<>();
            for (String path : catalogue.entries.keySet()) {
                if (path.startsWith("recipe.reason.") || path.startsWith("recipe.found.")) {
                    reasonKeys.add(path);
                }
            }
            assertThat(reasonKeys).as("messages/" + catalogue.code + ".yml reason keys").isEqualTo(rendered);
        }
    }
}
