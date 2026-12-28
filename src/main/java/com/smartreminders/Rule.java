package com.smartreminders;

import java.util.Locale;
import net.runelite.api.Skill;

final class Rule
{
    enum Type { TIMER, LOW, HIGH, BOOST, CHARGES, STOCK, EVENT }
    enum Activity { ANY, COMBAT, MELEE, MAGIC, RANGED, THIEVING, RUNNING, SKILL }
    enum Area { ANY, TOA, COX, NMZ, OUTSIDE }
    enum PartySide { Auto, Left, Right }
    enum PartyChoice { Global, On, Off }
    enum Style { DEFAULT, COMPACT, PARCHMENT, BOLD, MINIMAL, CUSTOM }
    static final Rule GLOBAL = new Rule("Global","Defaults",Type.TIMER,0,0);

    final String id, group, title;
    final Type type;
    final int max, threshold;
    String item = "", action = "";
    int bit, scale, cooldown, book = -1, icon;
    Skill skill;
    Activity activity = Activity.ANY;
    Area area = Area.ANY;
    boolean enabled, ready;

    Rule(String group, String title, Type type, int threshold, int max)
    {
        this.group = group;
        this.title = title;
        this.type = type;
        this.threshold = threshold;
        this.max = max;
        id = (group + "_" + title.replace("+"," plus")).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","_");
    }

    Rule item(String name) { item = name.toLowerCase(Locale.ROOT); return this; }
    Rule icon(int id) { icon = id; return this; }
    Rule when(Activity a) { activity = a; return this; }
    Rule in(Area a) { area = a; return this; }
    Rule on() { enabled = true; return this; }
    Rule ready() { ready = true; return this; }
    Rule spell(int b, int cd) { book = b; cooldown = cd; return this; }
    Rule stat(Skill s) { skill = s; return this; }
    Rule action(String text) { action = text; return this; }

    boolean heart() { return title.equals("Imbued heart") || title.equals("Saturated heart"); }

    boolean timed()
    {
        return type == Type.TIMER && (scale > 0 || title.equals("Thrall") || title.equals("Liquid adrenaline"));
    }

    boolean cannonAmmo() { return title.equals("Cannon low") || title.equals("Cannon empty"); }

    boolean potionBoost()
    {
        return group.equals("Raid boosts") || (group.equals("Boosts") && !item.endsWith(" pie") && !item.startsWith("dragon "));
    }

    static final class Options
    {
        boolean enabled, banner = true, desktop, chat, highlight, sound, flash, lastDose;
        PartySide partySide = PartySide.Auto;
        PartyChoice partyChoice = PartyChoice.Global;
        int partySize = 100;
        boolean flashByType;
        int combatRgb = 0x36db72, prayerRgb = 0x388bff, hpRgb = 0xff4040;
        boolean heartTimer, prayerSeconds;
        boolean danceEnabled() { return partyChoice == PartyChoice.Global ? potionParty : partyChoice == PartyChoice.On; }
        boolean pulse = true, suppressFlash, potionParty;
        int flashRgb = 0xffaa33, flashStrength = 30, flashMillis = 900, flashWidth = 6;
        SmartRemindersConfig.FlashStyle flashStyle = SmartRemindersConfig.FlashStyle.BORDER;
        boolean showActive, idleHide, percentage, runes, inventory, previous, match = true, bank = true, combat, icon = true, countdown = true;
        int preference, limit, idle, warn, repeat, duration, volume = 75, priority = 2, colour = 0x54dbc1;
        int background = 0x1e1e1e, foreground = 0xffffff, size = 14, opacity = 255;
        String file = "", message = "";
        Style style = Style.DEFAULT;

        Options(Rule r)
        {
            enabled = r.enabled;
            inventory = !r.item.isEmpty() && r.type != Type.STOCK;
            previous = r.type == Type.TIMER || r.type == Type.BOOST || r.type == Type.STOCK;
            if ((r.group.equals("Potions") && !r.ready) ||
                (r.group.equals("Boosts") && r.activity != Activity.SKILL && !r.item.startsWith("dragon ")))
                previous = false;
            limit = r.threshold;
            if (r.potionBoost() && (r.activity == Activity.MELEE || r.activity == Activity.RANGED || r.activity == Activity.MAGIC))
            {
                percentage = true;
                limit = 70;
            }
            if (r.cannonAmmo() || r.title.equals("Prayer depleted")) priority = 4;
            idle = r.activity == Activity.THIEVING ? 30 : r.activity == Activity.SKILL ? 60 : 15;
            if (r.heart())
            {
                previous = false;
                heartTimer = true;
            }
            if (r == GLOBAL || r.timed()) warn = 5;
            if (r.title.equals("Cannon despawn")) warn = 60;
            if (r.area == Area.NMZ && r.type == Type.TIMER) warn = 10;
            if (r.type == Type.LOW || r.type == Type.CHARGES) colour = 0xffb858;
        }
    }
}
