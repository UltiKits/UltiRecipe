package com.ultikits.plugins.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.bukkit.Bukkit;

public final class RecipeTestLog extends Handler implements AutoCloseable {
    private static final String PREFIX = "[UltiRecipe] ";
    private final Logger logger = Bukkit.getPluginManager().getPlugin("UltiTools").getLogger();
    private final List<LogRecord> records = new ArrayList<>();

    public RecipeTestLog() {
        logger.addHandler(this);
    }

    @Override
    public void publish(LogRecord record) {
        if (record.getMessage().startsWith(PREFIX)) {
            records.add(record);
        }
    }

    public List<String> messages(Level level) {
        return records.stream().filter(record -> record.getLevel().equals(level))
                .map(record -> record.getMessage().substring(PREFIX.length())).toList();
    }

    @Override
    public void flush() {
    }

    @Override
    public void close() {
        logger.removeHandler(this);
    }
}
