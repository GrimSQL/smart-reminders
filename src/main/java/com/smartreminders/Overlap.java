package com.smartreminders;

import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.Notification;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginManager;
import java.util.*;

final class Overlap
{
    private final ConfigManager config;
    private final PluginManager plugins;
    private final Catalogue catalogue;
    private final Preferences prefs;

    Overlap(ConfigManager c, PluginManager p, Catalogue cat, Preferences prefs)
    {
        config = c;
        plugins = p;
        catalogue = cat;
        this.prefs = prefs;
    }

    private boolean active(String className)
    {
        for (Plugin p : plugins.getPlugins())
        {
            for (Class<?> type = p.getClass(); type != null && type != Plugin.class; type = type.getSuperclass())
                if (type.getSimpleName().equals(className) && plugins.isPluginActive(p)) return true;
        }
        return false;
    }

    private boolean on(String group, String key)
    {
        Notification n = config.getConfiguration(group, key, Notification.class);
        return n != null && n.isEnabled();
    }

    boolean enabled(String name)
    {
        for (Rule r : catalogue.rules)
            if (r.title.equals(name) && prefs.get(r).enabled) return true;
        return false;
    }

    static String cannon(boolean empty, boolean low, int limit)
    {
        if (empty && (low || limit <= 0))
            return "Cannon / Enable cannon notifications covers empty and low ammo. Compare limits before switching it off. Keep the infobox.";
        return "Cannon uses one switch for empty and low ammo. Keep it until both are covered.";
    }

    String hint(Rule r)
    {
        if (!prefs.hints || !prefs.get(r).enabled || plugins == null) return "";
        String name = r.title;
        if (name.startsWith("Cannon ") && !name.endsWith("despawn") && active("CannonPlugin") && on("cannon", "showEmptyCannonNotification"))
        {
            Integer limit = config.getConfiguration("cannon", "lowWarningThreshold", Integer.class);
            return cannon(enabled("Cannon empty"), enabled("Cannon low"), limit == null ? 5 : limit);
        }
        if (r.group.equals("Random events") && active("RandomEventPlugin"))
        {
            if (on("randomevents", "notifyAll")) return "Random Events / Notify on all events is on. Keep alerts for events you have not moved.";
            if (on("randomevents", r.action)) return "Random Events / " + (r.action.equals("notifyCerters") ? "Certers covers Giles, Miles and Niles" : name) + " is also on.";
        }
        if (r.group.equals("Vitals") && active("IdleNotifierPlugin"))
        {
            String key = Map.of("Prayer","prayer","Hitpoints","hitpoints","Run energy","lowEnergy","Energy restored","highEnergy",
                "Oxygen","oxygen","Special attack","spec").get(name);
            if (key != null && on("idlenotifier", key + "Notification"))
                return "Idle Notifier / " + name + " notification is on. Compare thresholds.";
        }
        if (name.equals("Aggression estimate") && active("NpcAggroAreaPlugin") && on("npcUnaggroArea", "notifyExpire"))
            return "NPC Aggression Timer / Notify expiration is on. Keep the area lines and compare the estimate first.";
        if (r.type == Rule.Type.BOOST && active("BoostsPlugin") && on("boosts", "notifyOnBoost"))
            return "Boosts / Low boost notification is also on.";
        if (r.type == Rule.Type.BOOST && active("UnpottedReminderPlugin") && "true".equals(config.getConfiguration("unpottedreminder","shouldNotify")))
            return "Unpotted Reminder / Notify is on. Compare the selected combat styles first.";
        if (r.area == Rule.Area.NMZ && active("NightmareZonePlugin") && on("nightmareZone", name.toLowerCase(Locale.ROOT).replace(" ", "") + "notification"))
            return "Nightmare Zone / " + name + " notification is on.";
        if (r.type == Rule.Type.CHARGES && active("ItemChargePlugin"))
        {
            String key = Map.of("Bracelet of slaughter","slaughter","Expeditious bracelet","expeditious","Binding necklace","binding",
                "Ring of recoil","recoil","Dodgy necklace","dodgy","Amulet of chemistry","amuletOfChemistry",
                "Ring of forging","ringOfForging","Bracelet of clay","braceletOfClay").get(name);
            if (key != null && on("itemCharge",key + "Notification"))
                return "Item Charges also alerts on breakage. A low count is a separate warning.";
        }
        if (r.heart() && active("ImbuedHeartNotifierPlugin"))
            return "Imbued Heart Notifier is active. Compare its cooldown alerts.";
        if (r.type == Rule.Type.CHARGES)
        {
            if (name.equals("Amulet of blood fury") && active("BloodFuryReminderPlugin"))
                return "Blood Fury Reminder is active. Compare thresholds.";
            if (name.equals("Binding necklace") && active("BindingNecklaceReminderPlugin"))
                return "Binding Necklace Reminder is active. Check its warnings.";
            if (active("WeaponChargesPlugin")) return "Weapon Charges is active. Check whether it tracks this item.";
        }
        if (r.type == Rule.Type.TIMER && active("RemindersPlugin"))
        {
            String key = name.startsWith("Divine ") ? "divine" : name.toLowerCase(Locale.ROOT).contains("antifire") ? "antifire" :
                name.endsWith("heart") ? "heart" : Map.of("Thrall","thrall","Vengeance","vengeance","Death charge","deathCharge",
                "Shadow veil","shadowVeil","Magic imbue","magicImbue","Mark of Darkness","markOfDarkness",
                "Ward of Arceuus","wardOfArceuus","Stamina potion","stamina","Menaphite remedy","menaphiteRemedy").get(name);
            if (key != null && "true".equals(config.getConfiguration("aioreminders", key + "Enabled")))
                return "All-in-One Reminders / " + key + " is active. Check its shared group before muting it.";
        }
        return "";
    }
}
