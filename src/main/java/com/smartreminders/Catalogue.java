package com.smartreminders;

import java.util.*;
import net.runelite.api.Skill;
import static net.runelite.api.gameval.VarbitID.*;
import static net.runelite.api.gameval.NpcID.*;
import static com.smartreminders.Rule.*;
import static com.smartreminders.Rule.Activity.*;
import static com.smartreminders.Rule.Type.*;

final class Catalogue
{
    static final String[] MIX_NAMES = {"Attack mix", "Antipoison mix", "Relicym's mix", "Strength mix", "Combat mix",
        "Restore mix", "Energy mix", "Defence mix", "Agility mix", "Prayer mix", "Superattack mix", "Antipoison supermix",
        "Fishing mix", "Super energy mix", "Super str. mix", "Magic essence mix", "Super restore mix", "Super def. mix",
        "Antidote+ mix", "Antifire mix", "Ranging mix", "Magic mix", "Hunting mix", "Zamorak mix",
        "Extended antifire mix", "Stamina mix", "Super antifire mix", "Extended super antifire mix", "Ancient mix"};
    final Rule aggression, cannonEmpty;
    final List<Rule> rules = new ArrayList<>();
    final Map<Integer, Rule> random = new HashMap<>();

    private Rule add(String group, String title, Type type, int threshold, int max)
    {
        Rule r = new Rule(group, title, type, threshold, max);
        rules.add(r);
        return r;
    }

    private Rule timer(String group, String name, int bit, int scale)
    {
        Rule r = add(group, name, TIMER, 0, 0);
        r.bit = bit;
        r.scale = scale;
        return r;
    }

    private Rule drink(String name, int bit, int scale, int icon, Activity a)
    {
        return timer("Potions", name, bit, scale).icon(icon).item(name).when(a);
    }

    private Rule spell(String name, int bit, int scale, int book, int cooldown)
    {
        return timer("Magic", name, bit, scale).spell(book, cooldown).when(COMBAT);
    }

    private void event(String name, String setting, int... ids)
    {
        Rule r = add("Random events", name, EVENT, 0, 0).action("notify" + setting);
        for (int id : ids) random.put(id, r);
    }

    private void gear(String item, int max, int limit)
    {
        add("Charges", item, CHARGES, limit, max).item(item);
    }

    private void boost(String item, Skill skill, Activity a)
    {
        Rule r = add("Boosts", item, BOOST, 0, 126).item(item).stat(skill).when(a);
        if (r.potionBoost()) r.on();
    }

    Catalogue()
    {
        drink("Prayer regeneration potion", PRAYER_REGENERATION_POTION_TIMER, 12, 30125, COMBAT).on();
        drink("Goading potion", GOADING_POTION_TIMER, 6, 30137, COMBAT).on().in(Area.OUTSIDE);
        drink("Surge potion", SURGE_POTION_TIMER, 10, 30875, COMBAT).ready();
        drink("Divine super combat potion", DIVINECOMBAT_POTION_TIME, 1, 23685, MELEE).on();
        drink("Divine super attack potion", DIVINEATTACK_POTION_TIME, 1, 23697, MELEE).on();
        drink("Divine super strength potion", DIVINESTRENGTH_POTION_TIME, 1, 23709, MELEE).on();
        drink("Divine super defence potion", DIVINEDEFENCE_POTION_TIME, 1, 23721, COMBAT).on();
        drink("Divine ranging potion", DIVINERANGE_POTION_TIME, 1, 23733, RANGED).on();
        drink("Divine magic potion", DIVINEMAGIC_POTION_TIME, 1, 23745, MAGIC).on();
        drink("Divine bastion potion", DIVINEBASTION_POTION_TIME, 1, 24635, RANGED).on();
        drink("Divine battlemage potion", DIVINEBATTLEMAGE_POTION_TIME, 1, 24623, MAGIC).on();
        drink("Menaphite remedy", STATRENEWAL_POTION_TIMER, 25, 27202, COMBAT);
        drink("Moonlight potion", MOONLIGHT_POTION_TIME, 1, 29080, COMBAT);
        drink("Stamina potion", STAMINA_DURATION, 10, 12625, RUNNING);
        drink("Extended stamina potion", STAMINA_DURATION, 10, 31638, RUNNING);
        drink("Antifire potion", ANTIFIRE_POTION, 30, 2452, COMBAT).on();
        drink("Extended antifire", ANTIFIRE_POTION, 30, 11951, COMBAT).on();
        drink("Super antifire potion", SUPER_ANTIFIRE_POTION, 20, 21978, COMBAT).on();
        drink("Extended super antifire", SUPER_ANTIFIRE_POTION, 20, 22209, COMBAT).on();
        for (String item : new String[]{"Antipoison", "Superantipoison", "Antidote+", "Antidote++",
            "Anti-venom", "Anti-venom+", "Extended anti-venom+"})
            drink(item, 0, 30, 0, COMBAT);
        drink("Overload", NZONE_OVERLOAD_POTION_EFFECTS, 25, 11730, COMBAT).in(Area.NMZ);
        drink("Blighted overload", DEADMAN_OVERLOAD_POTION_EFFECTS, 25, 29631, COMBAT);
        timer("Magic", "Saturated heart", IMBUED_HEART_TIMER, 10).item("Saturated heart").when(MAGIC).ready().on();
        timer("Magic", "Imbued heart", IMBUED_HEART_TIMER, 10).item("Imbued heart").when(MAGIC).ready().on();
        spell("Thrall", ARCEUUS_RESURRECTION_ACTIVE, 0, 3, ARCEUUS_RESURRECTION_COOLDOWN).item("Book of the dead").on();
        spell("Vengeance", VENGEANCE_REBOUND, 0, 2, VENGEANCE_TIMELIMIT).ready().on();
        spell("Death charge", ARCEUUS_DEATH_CHARGE_ACTIVE, 0, 3, ARCEUUS_DEATH_CHARGE_COOLDOWN).ready().on();
        spell("Shadow veil", ARCEUUS_SHADOW_VEIL_ACTIVE, 0, 3, ARCEUUS_SHADOW_VEIL_COOLDOWN).when(THIEVING).on();
        spell("Magic imbue", MAGIC_IMBUE_ACTIVE, 10, 2, 0).when(SKILL).stat(Skill.RUNECRAFT);
        spell("Mark of Darkness", 0, 1, 3, 0).on();
        spell("Mark cooldown", 0, 1, 3, 0).ready();
        spell("Ward of Arceuus", 0, 1, 3, ARCEUUS_WARD_COOLDOWN);
        spell("Charge", 0, 2, 0, 0);
        spell("Heal Group", HEAL_GROUP_TIMELIMIT, 0, 2, 0).ready();
        spell("Spellbook Swap", LUNAR_SPELLBOOK_CHANGE, 0, -1, 0).when(ANY);
        spell("Vile Vigour", ARCEUUS_VILE_VIGOUR_COOLDOWN, 0, 3, 0).when(ANY).ready();
        spell("Demonic offering", ARCEUUS_OFFERING_COOLDOWN, 0, 3, 0).when(ANY).ready();
        spell("Dark lure", ARCEUUS_DARK_LURE_COOLDOWN, 0, 3, 0).ready();
        spell("Corruption", ARCEUUS_CORRUPTION_COOLDOWN, 0, 3, 0).ready();
        timer("Raids", "Smelling salts", TOA_MIDRAIDLOOT_STATS_TIMER, 25).in(Area.TOA).item("Smelling salts").icon(27343).on();
        timer("Raids", "Liquid adrenaline", TOA_MIDRAIDLOOT_ENERGY_ACTIVE, 0).in(Area.TOA).item("Liquid adrenaline").icon(27339).on();
        timer("Raids", "Silk dressing", 0, 1).in(Area.TOA).item("Silk dressing").icon(27323);
        timer("Raids", "Blessed crystal scarab", 0, 1).in(Area.TOA).item("Blessed crystal scarab").icon(27335);
        for (String suffix : new String[]{" (-)", "", " (+)"})
        {
            timer("Raids", "Overload" + suffix, RAIDS_OVERLOAD_TIMER, 25).item("Overload" + suffix).in(Area.COX).on();
            timer("Raids", "Prayer enhance" + suffix, 0, 1).item("Prayer enhance" + suffix).in(Area.COX);
            for (String n : new String[]{"Elder", "Twisted", "Kodai", "Revitalisation", "Xeric's aid", "Antipoison"})
                add("Raid supplies", n + suffix, STOCK, 1, 112).item(n + suffix).in(Area.COX);
        }
        for (String n : new String[]{"Nectar", "Tears of elidinis", "Ambrosia"})
            add("Raid supplies", n, STOCK, 1, 112).item(n).in(Area.TOA);

        for (String n : new String[]{"Power surge", "Recurrent damage", "Zapper", "Ultimate force"})
            add("Nightmare Zone", n, EVENT, 0, 0).in(Area.NMZ);
        for (String suffix : new String[]{" (-)", "", " (+)"})
        {
            add("Raid boosts", "Elder"+suffix, BOOST, 0, 126).item("Elder"+suffix).stat(Skill.STRENGTH).in(Area.COX);
            add("Raid boosts", "Kodai"+suffix, BOOST, 0, 126).item("Kodai"+suffix).stat(Skill.MAGIC).in(Area.COX);
            add("Raid boosts", "Twisted"+suffix, BOOST, 0, 126).item("Twisted"+suffix).stat(Skill.RANGED).in(Area.COX);
            add("Raid boosts", "Xeric's aid"+suffix, BOOST, 0, 126).item("Xeric's aid"+suffix).stat(Skill.DEFENCE).in(Area.COX);
        }
        add("Vitals", "Prayer depleted", EVENT, 0, 0).icon(2434).on();
        add("Vitals", "Prayer", LOW, 15, 126).stat(Skill.PRAYER).icon(2434).on();
        add("Vitals", "Hitpoints", LOW, 30, 150).stat(Skill.HITPOINTS).icon(385);
        add("Vitals", "Run energy", LOW, 20, 100).icon(12625);
        add("Vitals", "Energy restored", HIGH, 100, 100).ready();
        add("Vitals", "Special attack", HIGH, 100, 100).ready();
        add("Vitals", "Absorption", LOW, 50, 1000).in(Area.NMZ);
        add("Vitals", "Oxygen", LOW, 20, 100);
        add("Vitals", "Inventory full", EVENT, 0, 0);
        add("Vitals", "Stats drained", EVENT, 0, 0);
        add("Vitals", "Poisoned", EVENT, 0, 0);
        add("Vitals", "Venomed", EVENT, 0, 0);
        add("Vitals", "Preserve off", TIMER, 0, 0).ready().bit = PRAYER_PRESERVE;
        cannonEmpty = add("Slayer", "Cannon empty", EVENT, 0, 60).icon(2).in(Area.OUTSIDE).on();
        add("Slayer", "Cannon low", LOW, 5, 60).icon(2).in(Area.OUTSIDE).on();
        add("Slayer", "Repair cannon", EVENT, 0, 0).icon(6).in(Area.OUTSIDE);
        timer("Slayer", "Cannon despawn", 0, 1).icon(6).in(Area.OUTSIDE);
        aggression = timer("Slayer", "Aggression estimate", 0, 1).in(Area.OUTSIDE).ready();
        add("Slayer", "Task remaining", LOW, 10, 1000).in(Area.OUTSIDE);
        add("Slayer", "Task complete", EVENT, 0, 0).in(Area.OUTSIDE);
        timer("Cooldowns", "God Wars altar", GODWARS_ALTAR_DELAY, 100).ready();
        timer("Cooldowns", "Scurrius food pile", RAT_BOSS_FOOD_PILE_PLAYER_EAT_DELAY, 100).ready();
        timer("Cooldowns", "Dragonfire shield", DRAGONFIRE_SHIELD_RECHARGE, 8).ready().icon(11283);
        timer("Cooldowns", "Staff of the dead", 0, 1).when(COMBAT);
        timer("Cooldowns", "Home teleport", 0, 1).ready();
        timer("Cooldowns", "Minigame teleport", 0, 1).ready();
        timer("Cooldowns", "Farmer's Affinity", II_AFFINITY_TIME_LEFT, 20);
        timer("Cooldowns", "Smouldering heart", WGS_SMOULDERING_HEART_TIMER, 25);
        timer("Cooldowns", "Smouldering gland", WGS_SMOULDERING_GLAND_TIMER, 4);
        timer("Cooldowns", "Stone of Jas", WGS_STONE_OF_JAS_BOOST, 0);
        timer("Status", "Tele Block", TELEBLOCK_CYCLES, 1);
        timer("Status", "Pickpocket stun", 0, 1);
        timer("Status", "Abyssal Sire stun", 0, 1).in(Area.OUTSIDE);
        for (String n : new String[]{"Bind", "Snare", "Entangle", "Ice Rush", "Ice Burst", "Ice Blitz", "Ice Barrage"}) timer("Status", n, 0, 1);
        add("Status", "Burn damage", HIGH, 1, 200);
        add("Status", "Doom stacks", HIGH, 10, 20);
        add("Status", "Curse of the Moons", HIGH, 10, 100);
        for (Skill s : Skill.values())
            add("Skill targets", s.getName() + " level", BOOST, 0, 126).stat(s).when(SKILL);
        for (String n : new String[]{"Super combat potion", "Combat potion", "Super strength",
            "Strength potion", "Dragon battleaxe", "Zamorak brew"}) boost(n, Skill.STRENGTH, MELEE);
        for (String n : new String[]{"Super attack", "Attack potion"}) boost(n, Skill.ATTACK, MELEE);
        for (String n : new String[]{"Super defence", "Defence potion", "Saradomin brew"}) boost(n, Skill.DEFENCE, COMBAT);
        for (String n : new String[]{"Ranging potion", "Bastion potion", "Armadyl brew"}) boost(n, Skill.RANGED, RANGED);
        for (String n : new String[]{"Magic potion", "Battlemage potion", "Ancient brew", "Forgotten brew", "Magic essence"})
            boost(n, Skill.MAGIC, MAGIC);
        boost("Agility potion", Skill.AGILITY, SKILL);
        boost("Summer pie", Skill.AGILITY, SKILL);
        boost("Admiral pie", Skill.FISHING, SKILL);
        boost("Fishing potion", Skill.FISHING, SKILL);
        boost("Super fishing potion", Skill.FISHING, SKILL);
        boost("Hunter potion", Skill.HUNTER, SKILL);
        boost("Super hunter potion", Skill.HUNTER, SKILL);
        boost("Dragonfruit pie", Skill.FLETCHING, SKILL);
        boost("Mushroom pie", Skill.CRAFTING, SKILL);
        boost("Botanical pie", Skill.HERBLORE, SKILL);
        boost("Garden pie", Skill.FARMING, SKILL);
        boost("Dragon axe", Skill.WOODCUTTING, SKILL);
        boost("Dragon harpoon", Skill.FISHING, SKILL);
        boost("Dragon pickaxe", Skill.MINING, SKILL);
        for (String n : new String[]{"Prayer potion", "Blighted super restore", "Super restore", "Restore potion",
            "Saradomin brew", "Zamorak brew", "Guthix rest", "Sanfew serum", "Energy potion", "Super energy",
            "Extreme energy potion", "Haemostatic dressing", "Spicy stew", "Stamina potion", "Extended stamina potion",
            "Prayer regeneration potion", "Goading potion", "Super combat potion", "Divine super combat potion",
            "Ranging potion", "Magic potion", "Ancient brew", "Forgotten brew", "Armadyl brew", "Moonlight potion"})
            add("Supplies", n, STOCK, 1, 112).item(n);
        for (String n : MIX_NAMES)
            add("Barbarian mixes", n, STOCK, 1, 56).item(n);
        for (Rule existing : new ArrayList<>(rules))
        {
            if (!(existing.group.equals("Potions") || existing.group.equals("Boosts")) || existing.item.startsWith("dragon ")) continue;
            if (rules.stream().noneMatch(r -> r.type == STOCK && r.item.equals(existing.item)))
                add("Supplies", existing.title, STOCK, 1, 112).item(existing.item).in(existing.area);
        }
        gear("Amulet of blood fury", 30000, 500);
        gear("Bracelet of slaughter", 30, 5);
        gear("Expeditious bracelet", 30, 5);
        gear("Binding necklace", 16, 3);
        gear("Dodgy necklace", 10, 2);
        gear("Ring of recoil", 40, 5);
        gear("Ring of suffering", 100000, 500);
        gear("Amulet of glory", 6, 1);
        gear("Crystal helm", 20000, 500);
        gear("Crystal body", 20000, 500);
        gear("Crystal legs", 20000, 500);
        gear("Bow of faerdhinen", 20000, 500);
        gear("Toxic blowpipe", 16383, 500);
        gear("Blowpipe darts", 16383, 500);
        gear("Serpentine helm", 11000, 500);
        gear("Trident of the seas", 2500, 250);
        gear("Trident of the swamp", 2500, 250);
        gear("Trident of the seas (e)", 20000, 500);
        gear("Trident of the swamp (e)", 20000, 500);
        gear("Crystal bow", 2500, 250);
        gear("Crystal halberd", 2500, 250);
        gear("Blade of saeldor", 20000, 500);
        gear("Arclight", 10000, 500);
        gear("Warped sceptre", 20000, 500);
        gear("Tumeken's shadow", 20000, 500);
        gear("Scythe of vitur", 20000, 500);
        gear("Dizana's quiver", 150000, 500);
        gear("Sanguinesti staff", 20000, 500);
        gear("Ring of forging", 140, 10);
        gear("Amulet of chemistry", 5, 1);
        gear("Bracelet of clay", 28, 4);
        add("Supplies", "Ammunition", LOW, 100, Integer.MAX_VALUE);
        add("Supplies", "Rune pouch", LOW, 100, 16000).item("Rune pouch");
        event("Beekeeper", "Beekeeper", MACRO_BEEKEEPER_INVITATION);
        event("Cap'n Arnav", "Arnav", MACRO_COMBILOCK_PIRATE);
        event("Drunken dwarf", "Dwarf", MACRO_DWARF);
        event("Drill demon", "Demon", MACRO_DRILLDEMON_INVITATION);
        event("Freaky forester", "Forester", MACRO_FORESTER_INVITATION);
        event("Kiss the frog", "Frog", MACRO_FROG_CRIER);
        event("Genie", "Genie", MACRO_GENI, MACRO_GENI_UNDERWATER);
        event("Giles", "Certers", MACRO_GILES, MACRO_GILES_UNDERWATER);
        event("Miles", "Certers", MACRO_MILES, MACRO_MILES_UNDERWATER);
        event("Niles", "Certers", MACRO_NILES, MACRO_NILES_UNDERWATER);
        event("Jekyll & Hyde", "Jekyll", MACRO_JEKYLL, MACRO_JEKYLL_UNDERWATER);
        event("Evil Bob", "Bob", MACRO_EVIL_BOB_OUTSIDE);
        event("Prison Pete", "Prison", MACRO_EVIL_BOB_PRISON);
        event("Gravedigger", "Gravedigger", MACRO_GRAVEDIGGER_INVITATION);
        event("Mysterious Old Man", "MoM", MACRO_MYSTERIOUS_OLD_MAN, MACRO_MYSTERIOUS_OLD_MAN_UNDERWATER);
        event("Maze", "Maze", MACRO_MAZE_INVITATION);
        event("Mime", "Mime", MACRO_MIME_INVITATION);
        event("Pillory", "Pillory", MACRO_PILLORY_GUARD);
        event("Evil twin", "Twin", GRAB_POSTMAN);
        event("Quiz Master", "Quiz", MACRO_MAGNESON_INVITATION);
        event("Rick Turpentine", "Turpentine", MACRO_HIGHWAYMAN, MACRO_HIGHWAYMAN_UNDERWATER);
        event("Dunce", "Dunce", PATTERN_INVITATION);
        event("Sandwich Lady", "Sandwich", MACRO_SANDWICH_LADY_NPC);
        event("Pinball", "Flippa", PINBALL_INVITATION);
        event("Count Check", "CountCheck", MACRO_COUNTCHECK_SURFACE, MACRO_COUNTCHECK_UNDERWATER);
        for (Rule r : rules)
        {
            if (r.group.equals("Potions") || r.potionBoost() ||
                (r.type == STOCK && r.group.equals("Supplies") &&
                    (r.item.endsWith(" potion") || r.item.endsWith(" restore") || r.item.equals("sanfew serum"))
                    && rules.stream().noneMatch(x -> x.type != STOCK && x.item.equals(r.item))) ||
                (r.group.equals("Raids") && (r.title.startsWith("Overload") || r.title.startsWith("Prayer enhance"))))
                r.on();
        }
    }
}
