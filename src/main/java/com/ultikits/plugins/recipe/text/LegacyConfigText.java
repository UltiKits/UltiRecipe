package com.ultikits.plugins.recipe.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/** Parses legacy formatting in operator-authored item names and lore, not message templates. */
public final class LegacyConfigText {
    private LegacyConfigText() {
    }

    public static Component deserialize(String value) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(value);
    }
}
