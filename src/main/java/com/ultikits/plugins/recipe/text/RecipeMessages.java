package com.ultikits.plugins.recipe.text;

import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/** Bridges the text engine to APIs that take plain strings (logging and reload reports). */
public final class RecipeMessages {
    private RecipeMessages() {
    }

    public static String plain(Messages messages, Audience viewer, String path, Arg... args) {
        return PlainTextComponentSerializer.plainText().serialize(messages.render(messages.key(path), viewer, args));
    }

    public static String serverPlain(Messages messages, String path, Arg... args) {
        return plain(messages, Audience.empty(), path, args);
    }
}
