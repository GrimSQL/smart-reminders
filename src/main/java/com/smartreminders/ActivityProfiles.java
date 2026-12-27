package com.smartreminders;

import com.google.gson.Gson;
import java.util.*;
import net.runelite.client.config.ConfigManager;
import static com.smartreminders.Rule.*;

final class ActivityProfiles
{
    enum Mode { Standard, Auto, Melee, Magic, Ranged, ToA, CoX, NMZ, Skilling, AFK, Custom }
    static final class Data
    {
        int format = 1;
        Mode mode = Mode.Standard;
        boolean quiet, history, prioritise, fallback = true, hideActive = true;
        Set<String> favourites = new LinkedHashSet<>();
        Map<Mode,Map<String,Boolean>> changes = new EnumMap<>(Mode.class);
        Map<Mode,Set<String>> checklist = new EnumMap<>(Mode.class);
    }

    private final Gson gson;
    private final ConfigManager config;
    volatile Data data = new Data();
    volatile Mode active = Mode.Standard;
    private static final String KEY = "activityProfiles";

    ActivityProfiles(ConfigManager config,Gson gson)
    {
        this.config = config; this.gson = gson;
    }

    void load(List<Rule> rules)
    {
        data = new Data();
        active = Mode.Standard;
        if (config == null) return;
        String raw = config.getConfiguration(Preferences.GROUP,KEY);
        if (raw != null) replace(raw,rules,false);
    }

    String export() { return gson.toJson(data); }

    boolean replace(String raw,List<Rule> rules,boolean persist)
    {
        if (raw == null || raw.length() > 200000 || !raw.contains("\"format\"")) return false;
        try
        {
            com.google.gson.JsonObject obj = gson.fromJson(raw,com.google.gson.JsonObject.class);
            if (!obj.has("format") || !obj.get("format").isJsonPrimitive()
                || !obj.getAsJsonPrimitive("format").isNumber() || !obj.get("format").toString().equals("1")) return false;
            Data next = gson.fromJson(obj,Data.class);
            if (next.format != 1 || next.mode == null) return false;
            Set<String> ids = new HashSet<>();
            Set<String> items = new HashSet<>();
            for (Rule r : rules) { ids.add(r.id); if (!r.item.isEmpty()) items.add(r.item); }
            if (!ids.containsAll(next.favourites)) return false;
            for (Map.Entry<Mode,Map<String,Boolean>> entry : next.changes.entrySet())
                if (entry.getKey()==null || !ids.containsAll(entry.getValue().keySet())
                    || entry.getValue().containsValue(null)) return false;
            for (Map.Entry<Mode,Set<String>> entry : next.checklist.entrySet())
                if (entry.getKey()==null || !items.containsAll(entry.getValue())) return false;
            install(next,persist);
            return true;
        }
        catch (RuntimeException invalid) { return false; }
    }

    void change(java.util.function.Consumer<Data> action)
    {
        Data next = gson.fromJson(export(),Data.class);
        action.accept(next);
        install(next,true);
    }

    private void install(Data next,boolean persist)
    {
        data = next;
        if (next.mode != Mode.Auto) active = next.mode;
        if (persist && config != null) config.setConfiguration(Preferences.GROUP,KEY,export());
    }

    void detect(Tracker t)
    {
        if (data.mode != Mode.Auto) { active = data.mode; return; }
        switch (t.area)
        {
            case TOA: active = Mode.ToA; return;
            case COX: active = Mode.CoX; return;
            case NMZ: active = Mode.NMZ; return;
            default: break;
        }
        if (t.banking) return;
        if (t.tick - t.signals.combat <= 25 && t.tick - t.signals.styleAt <= 25)
        {
            switch (t.signals.style)
            {
                case MAGIC: active = Mode.Magic; return;
                case MELEE: active = Mode.Melee; return;
                case RANGED: active = Mode.Ranged; return;
                default: break;
            }
        }
        boolean skilling = t.tick - t.signals.theft <= 50;
        for (String skill : List.of("MINING","FISHING","WOODCUTTING","HERBLORE","HUNTER","AGILITY","FARMING","CRAFTING","SMITHING","COOKING","FLETCHING","RUNECRAFT","CONSTRUCTION","FIREMAKING"))
            if (t.tick - t.signals.skillTick.getOrDefault(skill,-100000) <= 50) { skilling = true; break; }
        active = skilling && t.tick - t.signals.combat > 25 ? Mode.Skilling : Mode.Standard;
    }

    boolean enabled(Rule r, Options o)
    {
        Mode mode = active;
        Boolean override = data.changes.getOrDefault(mode,Collections.emptyMap()).get(r.id);
        if (override != null) return override;
        switch (mode)
        {
            case Melee: case Magic: case Ranged:
                if (r.activity == Activity.MELEE || r.activity == Activity.MAGIC || r.activity == Activity.RANGED)
                    return o.enabled && r.activity.name().equalsIgnoreCase(mode.name());
                return o.enabled && (r.area == Area.ANY || r.area == Area.OUTSIDE);
            case ToA: case CoX: case NMZ:
                if (r.area.name().equalsIgnoreCase(mode.name()) && r.type == Type.TIMER) return true;
                return o.enabled && (r.area == Area.ANY || r.area.name().equalsIgnoreCase(mode.name()));
            case Skilling: return o.enabled && !EnumSet.of(Activity.COMBAT,Activity.MELEE,Activity.MAGIC,Activity.RANGED).contains(r.activity);
            case AFK: return o.enabled && (o.priority >= 3 || r.group.equals("Vitals") || r.group.equals("Slayer"));
            case Custom: return false;
            default: return o.enabled;
        }
    }
}
