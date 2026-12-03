package com.ultikits.plugins.recipe.i18n;

import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.MessageKey;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;

/** A catalogue-backed test double for isolated service and command tests. */
public final class CatalogueText implements Messages {
    private final Locale locale;

    public CatalogueText(String code) {
        locale = Locale.forLanguageTag(code);
    }

    public static Map<String, String> entries(String code) {
        try {
            return UltiRecipeLanguageCatalogueTest.loadModuleCatalogues().stream()
                    .filter(catalogue -> catalogue.code.equals(code)).findFirst().orElseThrow().entries;
        } catch (Exception failure) {
            throw new IllegalArgumentException("Cannot read module catalogue for " + code, failure);
        }
    }

    @Override
    public String namespace() {
        return "ultirecipe";
    }

    @Override
    public MessageKey key(String path) {
        return MessageKey.of(namespace(), path);
    }

    @Override
    public Component render(Text text, Locale language) {
        if (text instanceof Text.Literal literal) return literal.component();
        var translated = (Text.Translated) text;
        String path = translated.key().path();
        String template = entries(language.getLanguage()).get(path);
        if (template == null) throw new AssertionError("No template for " + path + " in " + language);
        var placeholders = TagResolver.builder();
        for (Arg argument : translated.args()) {
            placeholders.resolver(switch (argument) {
                case Arg.Unparsed unparsed -> Placeholder.unparsed(unparsed.name(), unparsed.value());
                case Arg.Numeric numeric -> Placeholder.unparsed(numeric.name(), numeric.value().toString());
                case Arg.Localized nested -> Placeholder.component(nested.name(), render(nested.value(), language));
                default -> throw new AssertionError("Unsupported argument: " + argument);
            });
        }
        return MiniMessage.miniMessage().deserialize(template, placeholders.build());
    }

    @Override
    public Component render(Text text, Audience viewer) {
        return render(text, locale);
    }

    @Override
    public void forEachRecipient(Audience audience, Text text, BiConsumer<? super Audience, ? super Component> consumer) {
        consumer.accept(audience, render(text, locale));
    }

    @Override
    public Component shared(Text text) {
        return render(text, locale);
    }

    @Override
    public boolean isDefined(MessageKey key, Locale language) {
        return entries(language.getLanguage()).containsKey(key.path());
    }
}
