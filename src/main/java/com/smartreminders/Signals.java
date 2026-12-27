package com.smartreminders;

import java.util.*;
import java.util.regex.*;
import static com.smartreminders.Rule.*;
import static com.smartreminders.Engine.*;
import static net.runelite.api.gameval.SpotanimID.*;

final class Signals
{
    private static final Pattern CHARGE = Pattern.compile("([\\d,]+|one) (?:more hits?|more pieces?|charges?|hits?|uses?|scales?|recoils?|shards?|darts?|more points of damage)\\b");
    private static final Pattern SCALES = Pattern.compile("scales:\\s*([\\d,]+)");
    private static final Pattern DARTS = Pattern.compile("darts?:.*?([\\d,]+)");
    final Map<String,Integer> end = new HashMap<>(), charges = new HashMap<>();
    final Map<String,Integer> chargeTick = new HashMap<>();
    final Map<String,Integer> peaks = new HashMap<>();
    final Map<String,Integer> uses = new HashMap<>();
    final Map<String,Integer> xp = new HashMap<>();
    final Map<String,Integer> skillTick = new HashMap<>();
    final Map<String,String> selected = new HashMap<>();
    final Set<String> last = new HashSet<>();
    int active = -100000, combat = -100000, theft = -100000, run = -100000, spec = -100000;
    int freezeTick = -100000, checkedAt = -100000;
    String checked = "";
    Activity style = Activity.ANY;
    int styleAt = -100000;
    int remaining(String title, int tick) { return Math.max(0, end.getOrDefault(title, 0) - tick); }

    private void record(int tick,String item,int count)
    {
        chargeTick.put(item,tick);
        charges.put(item,count);
    }

    void message(String line, int tick, int magic, Inventory bag, List<Rule> rules)
    {
        String m = line.toLowerCase(Locale.ROOT);
        if (m.startsWith("you have run out of prayer points"))
            end.put("Prayer depleted",tick + 14);
        if (m.contains("a power-up has spawned:"))
            for (String power : new String[]{"Power surge","Recurrent damage","Zapper","Ultimate force"})
                if (m.contains(power.toLowerCase(Locale.ROOT))) end.put(power,tick+15);
        if (m.contains("you have placed a mark of darkness upon yourself"))
        {
            end.put("Mark of Darkness", tick + magic * (bag.weapon.equals("purging staff") ? 15 : 3));
            end.put("Mark cooldown", tick + 10);
        }
        if (m.contains("your defence against arceuus magic has been strengthened")) end.put("Ward of Arceuus", tick + magic);
        if (m.contains("you quickly apply the dressing")) end.put("Silk dressing", tick + 100);
        if (m.contains("you crack the crystal in your hand")) end.put("Blessed crystal scarab", tick + 40);
        if (m.contains("spirits of deceased evildoers")) end.put("Staff of the dead", tick + 100);
        if (m.contains("your protection fades away")) end.remove("Staff of the dead");
        if (m.contains("you add the furnace") || m.contains("you repair your cannon")) end.put("Cannon despawn", tick + 2500);
        if (m.contains("your cannon has broken")) end.put("Cannon despawn", tick + 1000);
        if (m.contains("you pick up the cannon") || m.contains("your cannon has been destroyed")) end.remove("Cannon despawn");
        if (m.contains("you fail to pick") && m.contains("pocket"))
        {
            theft = tick;
            end.put("Pickpocket stun", tick + (m.contains("hero") || m.contains("elf") ? 10 : 9));
        }
        if (m.contains("you have been frozen!")) freezeTick = tick;
        if (m.contains("you drink some of the potion, reducing the energy cost")) end.put("Liquid adrenaline",tick+250);
        if (m.contains("prayer enhance"))
        {
            for (Rule r : rules)
                if (r.title.startsWith("Prayer enhance"))
                {
                    if (m.contains("worn off")) end.remove(r.title);
                    else if (m.startsWith("you drink")) end.put(r.title, tick + ticks(290));
                }
        }
        if (m.contains("darts:") && m.contains("scales:")) { checkedAt = tick; checked = "toxic blowpipe"; }
        String subject = tick - checkedAt <= 3 ? checked : "";
        for (Rule r : rules)
        {
            if (r.type != Type.CHARGES) continue;
            if (r.item.startsWith("trident") && !r.item.endsWith("(e)") && m.contains("(e)")) continue;
            if (m.contains(r.item) || (r.item.equals("scythe of vitur") && m.contains("your scythe ")))
            {
                subject = r.item;
                break;
            }
        }
        if (m.contains("ring of recoil") && m.contains("shattered")) record(tick,"ring of recoil",0);
        if (m.contains("your blowpipe needs to be charged")) record(tick,"toxic blowpipe",0);
        if (m.contains("more pieces of iron ore")) subject = "ring of forging";
        if (m.contains("more pieces of soft clay")) subject = "bracelet of clay";
        if (subject.isEmpty()) return;
        Matcher charge = CHARGE.matcher(m);
        if (charge.find()) record(tick,subject, number(charge.group(1)));
        else if (m.contains("crumbles to dust") || m.contains("crumbled to dust") || m.contains("disintegrated")
            || m.contains("run out of charges") || m.contains("no charges left") || m.contains("run out of zulrah"))
            record(tick,subject, 0);
        if (subject.equals("toxic blowpipe") || subject.equals("serpentine helm"))
        {
            Matcher scales = SCALES.matcher(m);
            if (scales.find()) record(tick,subject, number(scales.group(1)));
            Matcher darts = DARTS.matcher(m);
            if (m.contains("darts: none")) record(tick,"blowpipe darts", 0);
            else if (darts.find()) record(tick,"blowpipe darts", number(darts.group(1)));
        }
    }

    static boolean isIce(String name)
    {
        return name.startsWith("Ice ");
    }

    static int number(String value)
    {
        if (value.equals("one")) return 1;
        try { return Integer.parseInt(value.replace(",", "")); }
        catch (NumberFormatException e) { return UNKNOWN; }
    }

    private static final int[] IMPACTS = { BIND_IMPACT, SNARE_IMPACT, ENTANGLE_IMPACT,
        ICE_RUSH_IMPACT, ICE_BLITZ_IMPACT, ICE_BURST_IMPACT, ICE_BARRAGE_IMPACT };
    private final Set<Integer> visibleEffects = new HashSet<>();

    void effects(net.runelite.api.Actor actor, int tick)
    {
        for (int id : IMPACTS)
        {
            if (!actor.hasSpotAnim(id)) visibleEffects.remove(id);
            else if (visibleEffects.add(id)) graphic(id,tick);
        }
    }

    private void graphic(int graphic, int tick)
    {
        switch (graphic)
        {
            case BIND_IMPACT: end.put("Bind", tick + 8); break;
            case SNARE_IMPACT: end.put("Snare", tick + 16); break;
            case ENTANGLE_IMPACT: end.put("Entangle", tick + 24); break;
            case ICE_RUSH_IMPACT: end.put("Ice Rush", tick + 8); break;
            case ICE_BLITZ_IMPACT: end.put("Ice Burst", tick + 16); break;
            case ICE_BURST_IMPACT: end.put("Ice Blitz", tick + 24); break;
            case ICE_BARRAGE_IMPACT: end.put("Ice Barrage", tick + 32); break;
            default: break;
        }
    }
}
