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
        add("Prayer depleted","out of prayer no pray 0 prayer pray out smited");
        add("Absorption","abs abs pot absorbs");
        add("Abyssal Sire stun","abby sire stun");
        add("Admiral pie","fish pie fishing boost");
        add("Aggression estimate","aggro npc unaggro deaggro");
        add("Agility potion","agil pot agi pot");
        add("Ambrosia","ambro toa heal");
        add("Ammunition","ammo arrows bolts");
        add("Amulet of chemistry","aoc chem ammy");
        add("Amulet of glory","glory ammy");
        add("Ancient brew","anc brew");
        add("Anti-venom","av antivenom");
        add("Antidote+","anti+ antidote plus");
        add("Antidote++","anti++ antidote plus plus");
        add("Antifire potion","af antifire pot dragonfire");
        add("Antipoison","anti poison antipoison pot");
        add("Arclight","arc demonbane");
        add("Armadyl brew","arma brew");
        add("Attack potion","att pot atk pot");
        add("Bastion potion","bast pot");
        add("Battlemage potion","bm pot battle mage");
        add("Bind","bind spell root");
        add("Binding necklace","binding neck bind neck");
        add("Blade of saeldor","saeldor salad blade bos");
        add("Blessed crystal scarab","scarab prayer bug");
        add("Blighted overload","blighted ovl");
        add("Blighted super restore","blighted restore blighted srestore");
        add("Blowpipe darts","bp darts blow pipe ammo");
        add("Botanical pie","herb pie herblore boost");
        add("Bracelet of clay","clay brace soft clay");
        add("Bracelet of slaughter","slaughters slaughter brace");
        add("Burn damage","burns burning");
        add("Cannon despawn","cannon decay cannon timer");
        add("Charge","god spell charge");
        add("Combat potion","cb pot combat pot");
        add("Corruption","greater corruption lesser corruption");
        add("Crystal body","crystal torso crystal top");
        add("Crystal bow","cbow crystal wep");
        add("Crystal helm","crystal helmet crystal head");
        add("Crystal legs","crystal legs crystal bottoms");
        add("Curse of the Moons","perilous moons curse pmoons");
        add("Dark lure","lure arceuus");
        add("Defence potion","def pot defense potion");
        add("Demonic offering","demonic offer ashes");
        add("Divine bastion potion","dbp div bastion");
        add("Divine battlemage potion","dbmp div battlemage");
        add("Divine super attack potion","dsap div att div atk");
        add("Divine super defence potion","dsdp div def divine defense");
        add("Divine super strength potion","dssp div str");
        add("Dizana's quiver","dizana quiver dizanas quiver sunfire splinters");
        add("Dodgy necklace","dodgy neck dodge neck");
        add("Doom stacks","doom debuff");
        add("Dragonfruit pie","fletch pie fletching boost");
        add("Elder","elder pot melee raid pot");
        add("Energy potion","energy pot run pot");
        add("Energy restored","full run run restored");
        add("Entangle","tangle root");
        add("Expeditious bracelet","expeditious brace expeds");
        add("Extended anti-venom+","eav+ extended antivenom");
        add("Extended antifire","eaf ext antifire");
        add("Extended stamina potion","ext stam extended stam");
        add("Extreme energy potion","extreme energy pot");
        add("Farmer's Affinity","farmers affinity farming relic");
        add("Fishing potion","fish pot");
        add("Forgotten brew","fb forgotten brews");
        add("Garden pie","farm pie farming boost");
        add("Goading potion","goad goads aggro pot");
        add("Guthix rest","grest g rest tea");
        add("Haemostatic dressing","hemostatic dressing bandage");
        add("Heal Group","group heal lunar");
        add("Home teleport","home tele home tp");
        add("Hunter potion","hunt pot");
        add("Ice Barrage","barrage ice freeze");
        add("Ice Blitz","blitz ice freeze");
        add("Ice Burst","burst ice freeze");
        add("Ice Rush","rush ice freeze");
        add("Imbued heart","imb heart ih");
        add("Kodai","kodai pot raid mage pot");
        add("Magic essence","mage essence");
        add("Magic imbue","imbue lunar imbue");
        add("Mark cooldown","mod cd mark cd");
        add("Menaphite remedy","menaphite stat restore remedy");
        add("Minigame teleport","minigame tele minigame tp");
        add("Moonlight potion","moonlight pot");
        add("Mushroom pie","craft pie crafting boost");
        add("Nectar","toa brew nectar heal");
        add("Oxygen","o2 air diving");
        add("Pickpocket stun","pp stun thieving stun");
        add("Poisoned","poison damage");
        add("Power surge","nmz spec surge");
        add("Preserve off","preserve prayer preserve disabled");
        add("Recurrent damage","nmz damage powerup");
        add("Repair cannon","broken cannon cannon repair");
        add("Restore potion","restore pot stat restore");
        add("Revitalisation","revite revitalization raid restore");
        add("Ring of forging","rof forging ring");
        add("Run energy","run stamina energy");
        add("Rune pouch","rp divine rune pouch drpouch");
        add("Sanfew serum","sanfew sanfews");
        add("Scurrius food pile","scurry rat food");
        add("Scythe of vitur","scy scythe blood charges");
        add("Shadow veil","veil thieving spell");
        add("Silk dressing","silk bandage");
        add("Smouldering gland","smoldering gland");
        add("Smouldering heart","smoldering heart");
        add("Snare","snare spell root");
        add("Spellbook Swap","sbs spell book swap");
        add("Spicy stew","stew boost");
        add("Stats drained","drained stats stat drain");
        add("Stone of Jas","soj jas stone");
        add("Strength potion","str pot");
        add("Summer pie","agil pie agility boost");
        add("Super antifire potion","saf super af");
        add("Super energy","super run energy pot");
        add("Super fishing potion","super fish pot");
        add("Super hunter potion","super hunt pot");
        add("Superantipoison","super anti super antipoison");
        add("Surge potion","spec pot special attack potion");
        add("Task remaining","slayer count kills left task left");
        add("Tears of elidinis","tears toa restore");
        add("Thrall","thralls resurrect greater ghost zombie skeleton");
        add("Trident of the seas","sea trident regular trident");
        add("Trident of the swamp","toxic trident swamp trident");
        add("Tumeken's shadow","tumekens shadow shadow staff");
        add("Twisted","twisted pot raid range pot");
        add("Ultimate force","uf nmz nuke");
        add("Venomed","venom damage");
        add("Vile Vigour","vile vigor pray to run");
        add("Ward of Arceuus","arceuus ward demon ward");
        add("Warped sceptre","warped scepter");
        add("Xeric's aid","xerics aid xeric brew");
        add("Zapper","nmz zap");
        add("Beekeeper","bee keeper bees");
        add("Cap'n Arnav","captain arnav pirate");
        add("Drunken dwarf","drunk dwarf kebab");
        add("Drill demon","drill sergeant");
        add("Freaky forester","pheasant forester");
        add("Kiss the frog","frog prince princess frog token");
        add("Genie","lamp xp lamp");
        add("Giles","certers certer");
        add("Miles","certers certer");
        add("Niles","certers certer");
        add("Jekyll & Hyde","dr jekyll mister hyde herb");
        add("Evil Bob","scaperune bob");
        add("Prison Pete","balloon prison");
        add("Gravedigger","leo grave digger");
        add("Mysterious Old Man","mom mysterious man");
        add("Maze","maze random mom maze");
        add("Mime","mime stage mime show");
        add("Pillory","pillory guard cages");
        add("Evil twin","molly twin");
        add("Quiz Master","quizmaster mystery box");
        add("Rick Turpentine","robin hood rick");
        add("Dunce","dunce exam surprise exam book of knowledge");
        add("Sandwich Lady","baguette sandwich");
        add("Pinball","flippa tilt pin ball");
        add("Count Check","countcheck security");
        add("Barbarian mixes","barb mix barbarian potions");
        add("Boosts","skill buffs pies");
        add("Charges","gear equipment charged items");
        add("Cooldowns","cd cds timers");
        add("Magic","mage spells");
        add("Potions","pots pot buffs");
        add("Skill targets","skilling levels");
        add("Status","debuffs effects");
        add("Vitals","hp pray spec");
        add("Supplies","ammo runes");
        String[] skills = {"attack att atk","defence def defense","strength str","hitpoints hp health",
            "ranged range rng","prayer pray pp","magic mage mag","cooking cook","woodcutting wc woodcut",
            "fletching fletch","fishing fish","firemaking fm firemake","crafting craft","smithing smith",
            "mining mine","herblore herb herby","agility agi agil","thieving thieve thiev","slayer slay",
            "farming farm","runecraft rc runecrafting","hunter hunt","construction con cons","sailing sail"};
        for (String skill : skills)
        {
            String[] parts = skill.split(" ",2);
            add(parts[0]+" level",parts[1]+" lvl "+parts[0]+" lvl");
        }
        add("Relicym's mix","relicyms mix disease cure");
        add("Superattack mix","super att mix super atk mix");
        add("Antipoison supermix","super anti mix");
        add("Super str. mix","super strength mix");
        add("Super def. mix","super defence mix super defense mix");
        add("Hunting mix","hunter mix");
        add("Zamorak mix","zammy mix");
        add("Ancient mix","anc brew mix");
    }

    static String aliases(String name)
    {
        String key = name.toLowerCase(Locale.ROOT).replace(" (+)","").replace(" (-)","");
        if (key.endsWith(" (e)")) return aliases(key.substring(0,key.length()-4))+" enhanced";
        if (aliases.containsKey(key)) return aliases.get(key);
        if (key.endsWith(" mix"))
        {
            String base = key.substring(0,key.length()-4);
            return "barb "+key+" "+aliases.getOrDefault(base+" potion",aliases.getOrDefault(base,""))+" mix";
        }
        return "";
    }

    static int rank(String query,String text,String extra,boolean fuzzy)
    {
        String q = query.strip().toLowerCase(Locale.ROOT);
        if (q.equals("divine scb") || q.equals("divine scp") || q.equals("div scb")) q = "dscb";
        String label = text.toLowerCase(Locale.ROOT);
        if (q.isEmpty() || label.equals(q) || (" "+extra+" ").contains(" "+q+" ")) return 0;
        if (label.contains(q)) return 1;
        if (!fuzzy || q.length() < 3) return 3;
        return Text.matchesSearchTerms(Arrays.asList(q.split("\\s+")),
            Arrays.asList((label+" "+extra).split("\\s+"))) ? 2 : 3;
    }
}
