package com.smartreminders;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.runelite.client.config.ConfigManager;
import static com.smartreminders.Rule.*;

final class Preferences
{
    static final String GROUP = "smartreminders";
    private final ConfigManager config;
    private final Gson gson = new Gson();
    private static final Set<String> FLASH_FIELDS = Set.of("flash","flashRgb","flashWidth","flashStrength","flashMillis","flashStyle");
    private final Map<String, JsonObject> overrides = new ConcurrentHashMap<>();
    private JsonObject global = new JsonObject();
    private final Map<String, Options> cache = new ConcurrentHashMap<>();
    volatile int rows = 5, menuRows = 8;
    volatile boolean hints = true;
    volatile boolean fuzzy = true;

    Preferences(ConfigManager config) { this.config = config; reload(); }

    synchronized void reload()
    {
        overrides.clear();
        global = read(GLOBAL);
        cache.clear();
        readGeneral();
    }

    void readGeneral()
    {
        if (config == null) return;
        Integer n = config.getConfiguration(GROUP, "rows", Integer.class);
        rows = n == null ? 5 : Math.max(1, Math.min(12, n));
        Integer height = config.getConfiguration(GROUP, "menuRows", Integer.class);
        menuRows = height == null ? 8 : Math.max(4,Math.min(16,height));
        fuzzy = !"false".equals(config.getConfiguration(GROUP, "fuzzySearch"));
        hints = !"false".equals(config.getConfiguration(GROUP, "hints"));
    }

    void setFuzzy(boolean value)
    {
        fuzzy = value;
        if (config != null) config.setConfiguration(GROUP, "fuzzySearch", value);
    }


    private JsonObject fields(Options options)
    {
        return gson.toJsonTree(options).getAsJsonObject();
    }

    private JsonObject read(Rule r)
    {
        JsonObject result = new JsonObject();
        if (config == null) return result;
        String raw = config.getConfiguration(GROUP,r.id);
        if (raw == null) return result;
        try
        {
            JsonObject stored = gson.fromJson(raw,JsonObject.class);
            if (stored.has("overrides")) return stored.getAsJsonObject("overrides");
            // Migrate old snapshots without locking untouched fields to their former values.
            JsonObject defaults = fields(new Options(r));
            // Pre-inheritance profiles saved the old first-use gate even when untouched.
            if (r.title.equals("Prayer regeneration potion") && r.type == Type.TIMER)
                stored.remove("previous");
            if (r.heart())
            {
                stored.remove("previous");
                stored.addProperty("heartTimer",true);
            }
            if ((r.ready || r.type == Type.EVENT || r.group.equals("Status") || r.group.equals("Cooldowns"))
                && stored.has("duration") && stored.get("duration").getAsInt() == 8)
                stored.remove("duration");
            fields(decode(r,stored.toString())).entrySet().forEach(e -> {
                if (!e.getValue().equals(defaults.get(e.getKey()))) result.add(e.getKey(),e.getValue());
            });
        }
        catch (RuntimeException ignored) { return new JsonObject(); }
        return result;
    }

    private JsonObject baseline(Rule r)
    {
        JsonObject base = fields(new Options(r));
        if (r != GLOBAL) global.entrySet().forEach(e -> {
            String key = e.getKey();
            if (key.equals("inventory") && r.item.isEmpty()) return;
            if (key.equals("previous") && r.type != Type.TIMER && r.type != Type.BOOST && r.type != Type.STOCK) return;
            if (key.equals("runes") && r.book < 0) return;
            base.add(key,e.getValue());
        });
        return base;
    }

    Options get(Rule r)
    {
        Options cached = cache.get(r.id);
        if (cached != null) return cached;
        synchronized (this)
        {
            return cache.computeIfAbsent(r.id, key -> {
                JsonObject values = baseline(r);
                JsonObject changes = r == GLOBAL ? global : overrides.computeIfAbsent(key,k -> read(r));
                changes.entrySet().forEach(e -> values.add(e.getKey(),e.getValue()));
                return decode(r,values.toString());
            });
        }
    }

    void readFlash(Options o)
    {
        if (config == null) return;
        SmartRemindersConfig settings = config.getConfig(SmartRemindersConfig.class);
        if (settings == null) return;
        o.flash = settings.flashAll();
        o.flashRgb = settings.flashRgb().getRGB() & 0xffffff;
        o.flashStyle = settings.flashStyle();
        o.flashWidth = settings.flashWidth();
        o.flashStrength = settings.flashStrength();
        o.flashMillis = settings.flashMillis();
    }

    private void saveFlash(Options o)
    {
        if (config == null) return;
        config.setConfiguration(GROUP,"flashAll",o.flash);
        config.setConfiguration(GROUP,"flashRgb",new java.awt.Color(o.flashRgb));
        config.setConfiguration(GROUP,"flashStyle",o.flashStyle);
        config.setConfiguration(GROUP,"flashStrength",o.flashStrength);
        config.setConfiguration(GROUP,"flashMillis",o.flashMillis);
        config.setConfiguration(GROUP,"flashWidth",o.flashWidth);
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
                    if (o.partySize == 0) o.partySize = 100;
                    o.partySize = Math.max(25,Math.min(250,o.partySize));
                    if (o.partySide == null) o.partySide = PartySide.Auto;
                    if (o.partyChoice == null) o.partyChoice = PartyChoice.Global;
                    if (o.flashMillis == 0)
                    {
                        o.flashRgb = o.colour;
                        o.flashStrength = 30;
                        o.flashMillis = 900;
                        o.flashWidth = 6;
                    }
                    if (o.flashStyle == null) o.flashStyle = o.flash ? SmartRemindersConfig.FlashStyle.FULL : SmartRemindersConfig.FlashStyle.BORDER;
                    if (!raw.contains("\"pulse\"")) o.pulse = true;
                    o.limit = Math.min(r.max, Math.max(r.title.equals("Special attack") ? 1 : 0, o.limit));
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

    synchronized void save(Rule r, Options o)
    {
        if (r == GLOBAL) saveFlash(o);
        JsonObject previous = fields(get(r));
        JsonObject values = fields(o);
        JsonObject base = baseline(r);
        JsonObject changes = r == GLOBAL ? global : overrides.get(r.id);
        values.entrySet().forEach(e -> {
            String key = e.getKey();
            if (r == GLOBAL && FLASH_FIELDS.contains(key)) return;
            if (e.getValue().equals(previous.get(key))) return;
            if (r != GLOBAL && e.getValue().equals(base.get(key))) changes.remove(key);
            else changes.add(key,e.getValue());
        });
        store(r,changes);
    }

    synchronized void reset(Rule r)
    {
        if (r == GLOBAL) saveFlash(new Options(GLOBAL));
        store(r,new JsonObject());
    }

    private void store(Rule r,JsonObject changes)
    {
        if (r == GLOBAL)
        {
            global = changes;
            cache.clear();
        }
        else
        {
            overrides.put(r.id,changes);
            cache.remove(r.id);
        }
        JsonObject data = new JsonObject();
        data.add("overrides",changes);
        if (config != null) config.setConfiguration(GROUP,r.id,data.toString());
    }
}
