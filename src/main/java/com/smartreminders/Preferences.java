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
    private final Gson gson;
    private static final Set<String> FLASH_FIELDS = Set.of("flash","flashRgb","flashWidth","flashStrength","flashMillis","flashStyle");
    private final Map<String, JsonObject> overrides = new ConcurrentHashMap<>();
    private JsonObject global = new JsonObject();
    private final Map<String, Options> cache = new ConcurrentHashMap<>();
    volatile int rows = 5, menuRows = 8;
    volatile boolean hints = true;
    volatile boolean fuzzy = true;

    Preferences(ConfigManager config,Gson gson) { this.config = config; this.gson = gson; reload(); }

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
                    o.limit = Math.min(o.prayerSeconds && r.title.equals("Prayer") ? 1800 : r.max, Math.max(r.title.equals("Special attack") ? 1 : 0, o.limit));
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

    Set<String> keys(Rule r) { return new TreeSet<>(fields(new Options(r)).keySet()); }

    synchronized String exportSettings(ActivityProfiles profiles,List<Rule> rules)
    {
        JsonObject bundle = new JsonObject();
        bundle.add("profiles",gson.toJsonTree(profiles.data));
        bundle.add("shared",global);
        Options flash = new Options(GLOBAL);
        readFlash(flash);
        JsonObject display = fields(flash);
        display.keySet().retainAll(FLASH_FIELDS);
        display.addProperty("rows",rows);
        display.addProperty("menuRows",menuRows);
        display.addProperty("hints",hints);
        display.addProperty("fuzzy",fuzzy);
        bundle.add("display",display);
        JsonObject local = new JsonObject();
        for (Rule r : rules)
            if (!changed(r).isEmpty()) local.add(r.id,overrides.get(r.id));
        bundle.add("rules",local);
        return bundle.toString();
    }

    private boolean valid(Rule r,JsonObject patch)
    {
        JsonObject values = fields(new Options(r));
        for (Map.Entry<String,com.google.gson.JsonElement> e : patch.entrySet())
        {
            String key = e.getKey();
            if (!values.has(key) || !e.getValue().isJsonPrimitive()) return false;
            if (r == GLOBAL && (FLASH_FIELDS.contains(key) ||
                Set.of("enabled","limit","message","preference","prayerSeconds","percentage").contains(key))) return false;
            values.add(key,e.getValue());
        }
        Options o = decode(r,values.toString());
        if (!values.equals(fields(o))) return false;
        return o.message.length() <= 250 && o.file.length() <= 128 && (o.file.isEmpty() || AudioQueue.safe(o.file))
            && o.flashWidth >= 1 && o.flashWidth <= 30 && o.flashStrength >= 1 && o.flashStrength <= 100
            && o.flashMillis >= 200 && o.flashMillis <= 3000 && o.preference >= 0 && o.preference <= 9
            && o.idle >= 1 && o.idle <= 3600 && o.warn >= 0 && o.warn <= 1800
            && o.repeat >= 0 && o.repeat <= 3600 && o.duration >= 0 && o.duration <= 3600;
    }

    synchronized boolean importSettings(String raw,ActivityProfiles profiles,List<Rule> rules)
    {
        if (raw == null || raw.length() > 500000) return false;
        JsonObject shared,local,display;
        Options flash;
        int rowCount,height;
        boolean suggestions,typos;
        String activities;
        try
        {
            JsonObject bundle = gson.fromJson(raw,JsonObject.class);
            display = bundle.getAsJsonObject("display");
            rowCount = display.remove("rows").getAsInt();
            height = display.remove("menuRows").getAsInt();
            suggestions = display.remove("hints").getAsBoolean();
            typos = display.remove("fuzzy").getAsBoolean();
            if (rowCount < 1 || rowCount > 12 || height < 4 || height > 16 ||
                !display.keySet().equals(FLASH_FIELDS) || rules.isEmpty() || !valid(rules.get(0),display)) return false;
            JsonObject values = fields(new Options(GLOBAL));
            display.entrySet().forEach(e -> values.add(e.getKey(),e.getValue()));
            flash = decode(GLOBAL,values.toString());
            shared = bundle.getAsJsonObject("shared");
            local = bundle.getAsJsonObject("rules");
            activities = bundle.getAsJsonObject("profiles").toString();
            if (!valid(GLOBAL,shared)) return false;
            int count = 0;
            for (Rule r : rules)
                if (local.has(r.id))
                {
                    if (!valid(r,local.getAsJsonObject(r.id))) return false;
                    count++;
                }
            if (count != local.size() || !new ActivityProfiles(null,gson).replace(activities,rules,false)) return false;
        }
        catch (RuntimeException invalid) { return false; }
        profiles.replace(activities,rules,true);
        saveFlash(flash);
        if (config != null)
        {
            config.setConfiguration(GROUP,"rows",rowCount);
            config.setConfiguration(GROUP,"menuRows",height);
            config.setConfiguration(GROUP,"hints",suggestions);
            config.setConfiguration(GROUP,"fuzzySearch",typos);
        }
        rows = rowCount;
        menuRows = height;
        hints = suggestions;
        fuzzy = typos;
        store(GLOBAL,shared);
        for (Rule r : rules)
            if (local.has(r.id) || !changed(r).isEmpty())
                store(r,local.has(r.id) ? local.getAsJsonObject(r.id) : new JsonObject());
        return true;
    }

    synchronized Set<String> changed(Rule r)
    {
        get(r);
        return new TreeSet<>(overrides.get(r.id).keySet());
    }

    synchronized void inherit(Rule r,String field)
    {
        get(r);
        JsonObject changes = overrides.get(r.id);
        changes.remove(field);
        store(r,changes);
    }

    synchronized String source(Rule r,String key)
    {
        if (changed(r).contains(key)) return "Custom";
        return global.has(key) ? "Global" : "Default";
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
