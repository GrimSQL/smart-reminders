package com.smartreminders;

import java.util.*;
import net.runelite.client.util.Text;

final class SearchTerms
{
    private static final Map<String,String> aliases = new HashMap<>();

    private static void add(String title,String words)
    {
        aliases.put(title.toLowerCase(Locale.ROOT),words);
    }

    static
    {
        add("Tombs of Amascut","toa raid3 raids3");
        add("Chambers of Xeric","cox raid1 raids1 olm");
        add("Nightmare Zone","nmz");
        add("Random events","randoms re");
        add("Dose warnings","supplies stock doses");
        add("Slayer","slay task cannon");
        add("Special attack","spec specbar sa");
        add("Prayer","pray pp");
        add("Hitpoints","hp health");
        add("Prayer potion","ppot ppotions praypot");
        add("Prayer regeneration potion","prayer regen prp preg prayer renewal");
        add("Ranging potion","range pot rangepot rpot");
        add("Divine ranging potion","drp divine range pot");
        add("Super combat potion","scb scp supercombat");
        add("Divine super combat potion","dscp dscb");
        add("Super restore","srestore restore pot");
        add("Super strength","sstr super str");
        add("Super attack","satt super att atk");
        add("Super defence","sdef super def defense");
        add("Stamina potion","stam stam pot");
        add("Saradomin brew","sara brew brews");
        add("Zamorak brew","zammy brew");
        add("Magic potion","mage pot");
        add("Divine magic potion","dmp divine mage pot");
        add("Anti-venom+","av+ antivenom+");
        add("Extended super antifire","esaf");
        add("Overload","ovl overloads");
        add("Smelling salts","salts");
        add("Liquid adrenaline","adren");
        add("Prayer enhance","enh");
        add("Amulet of blood fury","bf bloodfury");
        add("Bow of faerdhinen","bowfa bofa fbow");
        add("Toxic blowpipe","bp blow pipe");
        add("Serpentine helm","serp");
        add("Sanguinesti staff","sang");
        add("Staff of the dead","sotd");
        add("Dragonfire shield","dfs");
        add("God Wars altar","gwd");
        add("Dragon battleaxe","dba");
        add("Dragon pickaxe","dpick");
        add("Dragon axe","daxe");
        add("Dragon harpoon","dharp");
        add("Crystal halberd","chally");
        add("Ring of suffering","ros");
        add("Ring of recoil","ror");
        add("Death charge","dc");
        add("Mark of Darkness","mod");
        add("Vengeance","veng");
        add("Tele Block","tb teleblock");
        add("Saturated heart","sat heart");
        add("Task complete","slayer done task finished");
        add("Cannon low","cballs cannonballs low ammo");
        add("Cannon empty","cballs cannonballs out of ammo");
        add("Inventory full","inv full");
    }

    static String aliases(String name)
    {
        return aliases.getOrDefault(name.toLowerCase(Locale.ROOT).replace(" (+)","").replace(" (-)",""),"");
    }

    static int rank(String query,String text,String extra,boolean fuzzy)
    {
        String q = query.toLowerCase(Locale.ROOT);
        String label = text.toLowerCase(Locale.ROOT);
        if (q.isEmpty() || label.equals(q) || (" "+extra+" ").contains(" "+q+" ")) return 0;
        if (label.contains(q)) return 1;
        if (!fuzzy || q.length() < 3) return 3;
        return Text.matchesSearchTerms(Arrays.asList(q.split("\\s+")),
            Arrays.asList((label+" "+extra).split("\\s+"))) ? 2 : 3;
    }
}
