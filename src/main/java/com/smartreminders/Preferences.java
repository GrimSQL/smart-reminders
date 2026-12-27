package com.smartreminders;

import com.google.gson.Gson;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.runelite.client.config.ConfigManager;
import static com.smartreminders.Rule.*;

final class Preferences
{
    static final String GROUP = "smartreminders";
    private final ConfigManager config;
    private final Gson gson = new Gson();
    private final Map<String, Options> cache = new ConcurrentHashMap<>();
    volatile int rows = 5;
    volatile boolean hints = true;
    volatile boolean fuzzy = true;

    Preferences(ConfigManager config) { this.config = config; reload(); }

    void reload()
    {
        cache.clear();
        if (config == null) return;
        Integer n = config.getConfiguration(GROUP, "rows", Integer.class);
        rows = n == null ? 5 : Math.max(1, Math.min(12, n));
        fuzzy = !"false".equals(config.getConfiguration(GROUP, "fuzzySearch"));
        hints = !"false".equals(config.getConfiguration(GROUP, "hints"));
    }

    void setFuzzy(boolean value)
    {
        fuzzy = value;
        if (config != null) config.setConfiguration(GROUP, "fuzzySearch", value);
    }

    void general(int max, boolean warn)
    {
        rows = max;
        hints = warn;
        if (config == null) return;
        config.setConfiguration(GROUP, "rows", rows);
        config.setConfiguration(GROUP, "hints", hints);
    }

    Options get(Rule r)
    {
        return cache.computeIfAbsent(r.id, key -> {
            String raw = config == null ? null : config.getConfiguration(GROUP, key);
            return decode(r, raw);
        });
    }

    Options decode(Rule r, String raw)
    {
        if (raw != null)
        {
            try
            {
                Options o = gson.fromJson(raw, Options.class);
                if (o != null && o.style != null && o.file != null && o.message != null)
                {
                    o.limit = Math.min(r.max, Math.max(0, o.limit));
                    o.opacity = Math.max(80, Math.min(255, o.opacity));
                    o.size = Math.max(11, Math.min(22, o.size));
                    o.volume = Math.max(0, Math.min(100, o.volume));
                    o.priority = Math.max(1, Math.min(5, o.priority));
                    return o;
                }
            }
            catch (RuntimeException ignored) { /* Fall back to the rule defaults. */ }
        }
        return new Options(r);
    }

    Options copy(Rule r) { return decode(r, gson.toJson(get(r))); }

    void save(Rule r, Options o)
    {
        String json = gson.toJson(o);
        cache.put(r.id, decode(r, json));
        if (config != null) config.setConfiguration(GROUP, r.id, json);
    }
}
