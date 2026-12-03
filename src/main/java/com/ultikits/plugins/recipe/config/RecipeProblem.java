package com.ultikits.plugins.recipe.config;

import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;

import java.util.Arrays;

/**
 * Why one entry in {@code recipes.yml} cannot be used, as a language key plus its arguments.
 * <p>
 * The operator reads this reason in the server's language: {@code RecipeService} renders it through
 * the module's catalogue and prints it after the recipe's name. An argument that is itself a
 * {@code RecipeProblem} (what was found where something else was expected) is rendered the same way;
 * any other argument - a YAML path, the offending value, a bound - is printed as written.
 */
public final class RecipeProblem {

    /** Every reason, and every description of a found value, that binding a recipe can report. */
    enum Kind {
        ENTRY_EXPECTED_MAPPING, EXPECTED_MAPPING, EXPECTED_NUMBER, NOT_WHOLE_NUMBER, EXPECTED_LIST, EXPECTED_TEXT,
        EMPTY_ENTRY, NO_VALUE, OUT_OF_RANGE, MUST_NOT_BE_EMPTY,
        FOUND_NOTHING, FOUND_MAPPING, FOUND_LIST, FOUND_NUMBER, FOUND_BOOLEAN, FOUND_TEXT
    }

    private final Kind kind;
    private final Object[] args;

    private RecipeProblem(Kind kind, Object[] args) {
        this.kind = kind;
        this.args = args.clone();
    }

    static RecipeProblem of(Kind kind, Object... args) {
        return new RecipeProblem(kind, args);
    }

    /**
     * Why a {@code recipes.<name>} entry written with no value at all ({@code hollow:}) is skipped: the
     * framework keeps such an entry with a {@code null} value and never hands it to the converter.
     *
     * @return the reason, as the 6.2 binder reported it
     */
    public static RecipeProblem entryWithNoValue() {
        return of(Kind.ENTRY_EXPECTED_MAPPING, found(null));
    }

    /**
     * Why a sub-key written with no value ({@code D:} under {@code ingredients}) is skipped.
     *
     * @param path the sub-key as the operator reads it, for example {@code ingredients.D}
     * @return the reason, as the 6.2 binder reported it
     */
    public static RecipeProblem noValue(String path) {
        return of(Kind.NO_VALUE, path);
    }

    /** Describes a value found where a different shape was expected. */
    static RecipeProblem found(Object value) {
        if (value == null) {
            return of(Kind.FOUND_NOTHING);
        }
        if (value instanceof java.util.Map) {
            return of(Kind.FOUND_MAPPING);
        }
        if (value instanceof java.util.List) {
            return of(Kind.FOUND_LIST);
        }
        if (value instanceof Number) {
            return of(Kind.FOUND_NUMBER);
        }
        if (value instanceof Boolean) {
            return of(Kind.FOUND_BOOLEAN);
        }
        return of(Kind.FOUND_TEXT, value);
    }

    /** This reason as the exception the binder throws. */
    RecipeBindingException toException() {
        return new RecipeBindingException(this);
    }

    /** Returns a deferred reason, including any nested reason, for rendering in one locale. */
    public Text message(Messages messages) {
        return switch (kind) {
            case ENTRY_EXPECTED_MAPPING -> Text.of(messages.key("recipe.reason.entry_expected_mapping"),
                    argument(messages, "found", 0));
            case EXPECTED_MAPPING -> expected(messages, "recipe.reason.expected_mapping");
            case EXPECTED_NUMBER -> expected(messages, "recipe.reason.expected_number");
            case NOT_WHOLE_NUMBER -> expected(messages, "recipe.reason.not_whole_number");
            case EXPECTED_LIST -> expected(messages, "recipe.reason.expected_list");
            case EXPECTED_TEXT -> expected(messages, "recipe.reason.expected_text");
            case EMPTY_ENTRY -> Text.of(messages.key("recipe.reason.empty_entry"), argument(messages, "path", 0));
            case NO_VALUE -> Text.of(messages.key("recipe.reason.no_value"), argument(messages, "path", 0));
            case OUT_OF_RANGE -> Text.of(messages.key("recipe.reason.out_of_range"), argument(messages, "path", 0),
                    argument(messages, "value", 1), argument(messages, "min", 2), argument(messages, "max", 3));
            case MUST_NOT_BE_EMPTY -> Text.of(messages.key("recipe.reason.must_not_be_empty"),
                    argument(messages, "path", 0));
            case FOUND_NOTHING -> Text.of(messages.key("recipe.found.nothing"));
            case FOUND_MAPPING -> Text.of(messages.key("recipe.found.mapping"));
            case FOUND_LIST -> Text.of(messages.key("recipe.found.list"));
            case FOUND_NUMBER -> Text.of(messages.key("recipe.found.number"));
            case FOUND_BOOLEAN -> Text.of(messages.key("recipe.found.boolean"));
            case FOUND_TEXT -> Text.of(messages.key("recipe.found.text"), argument(messages, "value", 0));
        };
    }

    private Text expected(Messages messages, String path) {
        return Text.of(messages.key(path), argument(messages, "path", 0), argument(messages, "found", 1));
    }

    private Arg argument(Messages messages, String name, int index) {
        Object value = args[index];
        return value instanceof RecipeProblem problem ? Arg.text(name, problem.message(messages))
                : Arg.string(name, String.valueOf(value));
    }

    /** Developer-facing form: the kind and its raw arguments. */
    @Override
    public String toString() {
        return kind + Arrays.toString(args);
    }

    /**
     * Thrown when a {@code recipes.yml} value cannot be bound; carries the reason for the operator.
     */
    public static final class RecipeBindingException extends IllegalArgumentException {

        private static final long serialVersionUID = 1L;

        private final transient RecipeProblem problem;

        RecipeBindingException(RecipeProblem problem) {
            super(problem.toString());
            this.problem = problem;
        }

        /** @return why the value cannot be bound */
        public RecipeProblem getProblem() {
            return problem;
        }
    }
}
