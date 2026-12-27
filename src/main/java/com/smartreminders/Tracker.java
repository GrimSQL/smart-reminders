package com.smartreminders;

import java.util.*;
import net.runelite.api.*;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import static net.runelite.api.gameval.VarbitID.*;
import static net.runelite.api.gameval.VarPlayerID.*;
import static com.smartreminders.Rule.*;
import static com.smartreminders.Rule.Activity.*;
import static com.smartreminders.Engine.*;

final class Tracker
{
    private static final Set<Integer> TOA = Set.of(14160,15698,15700,14162,14164,15186,15188,14674,14676,15184,15696,14672);
    final Engine engine = new Engine();
    final Client client;
    final ItemManager items;
    final Catalogue catalogue;
    Signals signals = new Signals();
    Inventory bag = new Inventory();
    final Map<Rule,NPC> visitors = new HashMap<>();
    final Map<String,Integer> lastBit = new HashMap<>();
    private final Map<String,Integer> sampledAt = new HashMap<>();
    final Set<String> blocked = new HashSet<>();
    Area area = Area.OUTSIDE;
    WorldPoint previous, centre, former;
    int tick, energy, lastSpec, previousTask, taskDone, lastDrink = -10000;
    String candidate = "";
    boolean banking, initial = true;

    Tracker(Client client, ItemManager items, Catalogue catalogue)
    {
        this.client = client;
        this.items = items;
        this.catalogue = catalogue;
    }

    int bit(int id) { return client.getVarbitValue(id); }
    int var(int id) { return client.getVarpValue(id); }

    static Area area(int region, boolean cox)
    {
        if (TOA.contains(region)) return Area.TOA;
        if (cox) return Area.COX;
        return region == 9033 ? Area.NMZ : Area.OUTSIDE;
    }

    void reset()
    {
        signals = new Signals();
        engine.reset();
        visitors.clear();
        lastBit.clear();
        sampledAt.clear();
        blocked.clear();
        previous = centre = former = null;
        bag = new Inventory();
        initial = true;
        candidate = "";
        lastDrink = -10000;
        previousTask = taskDone = 0;
    }

    void action(String verb, String item)
    {
        signals.active = tick;
        String n = Inventory.base(item);
        if (verb.contains("pickpocket") || verb.equals("steal-from") || verb.equals("steal")) signals.theft = tick;
        if (verb.equals("check") || verb.equals("inspect") || verb.equals("charges"))
        {
            signals.checkedAt = tick;
            signals.checked = n;
        }
        if (verb.equals("chug") || verb.equals("drink") || verb.equals("eat") || verb.equals("apply") || verb.equals("crush")
            || verb.equals("smell") || verb.equals("invigorate") || verb.equals("rub") || verb.equals("inhale"))
        {
            candidate = n;
            lastDrink = tick;
        }
    }

    void xp(Skill skill, int xp)
    {
        String k = skill.name();
        Integer old = signals.xp.put(k, xp);
        if (old == null || xp <= old || initial) return;
        signals.active = tick;
        signals.skillTick.put(k, tick);
        switch (skill)
        {
            case THIEVING: signals.theft = tick; break;
            case ATTACK: case STRENGTH: style(MELEE); break;
            case RANGED:
                // A multicannon awards Ranged XP regardless of the weapon in hand.
                if (var(DROPCANNON) != 4 || weapon(bag.weapon) == RANGED) style(RANGED);
                break;
            case MAGIC: style(MAGIC); break;
            case HITPOINTS: signals.combat = tick; break;
            default: break;
        }
    }

    private void style(Activity a)
    {
        if (tick - signals.spec > 4)
        {
            signals.style = a;
            signals.styleAt = tick;
        }
    }

    static Activity weapon(String n)
    {
        if (n.contains("staff") || n.contains("wand") || n.contains("trident") || n.contains("sceptre")
            || n.contains("shadow") || n.contains("eye of ayak") || n.contains("salamander")) return MAGIC;
        if (n.contains("bow") || n.contains("blowpipe") || n.contains("dart") || n.contains("knife")
            || n.contains("chinchompa") || n.contains("atlatl") || n.contains("ballista")
            || n.contains("thrownaxe") || n.contains("javelin")) return RANGED;
        return n.isEmpty() ? ANY : MELEE;
    }

    void sample()
    {
        tick++;
        Player player = client.getLocalPlayer();
        WorldPoint pos = WorldPoint.fromLocalInstance(client, player.getLocalLocation());
        Area next = area(pos.getRegionID(), bit(RAIDS_CLIENT_INDUNGEON) != 0);
        if (next != area)
        {
            reset();
            area = next;
        }
        Widget bank = client.getWidget(InterfaceID.Bankmain.FRAME);
        banking = bank != null && !bank.isHidden();
        Inventory old = bag;
        bag = new Inventory();
        bag.read(client, items);
        if (previous == null || !previous.equals(pos) || player.getAnimation() != -1) signals.active = tick;
        int e = client.getEnergy() / 100;
        if (previous != null && previous.distanceTo(pos) == 2 && e <= energy) signals.run = tick;
        energy = e;
        previous = pos;
        int spec = var(SA_ENERGY);
        if (spec < lastSpec) signals.spec = tick;
        lastSpec = spec;
        int task = var(SLAYER_COUNT);
        if (task == 0 && previousTask > 0) taskDone = tick + 12;
        previousTask = task;
        if (initial)
            for (Skill s : Skill.values()) signals.xp.put(s.name(), client.getSkillExperience(s));
        if (centre == null || (centre.distanceTo(pos) > 10 && (former == null || former.distanceTo(pos) > 10)))
        {
            former = centre;
            centre = pos;
            signals.end.put("Aggression estimate", tick + 1000);
            engine.forget(catalogue.aggression);
        }
        if (banking)
        {
            signals.selected.clear();
            signals.combat = signals.theft = signals.run = -100000;
            signals.skillTick.clear();
            signals.uses.clear();
            signals.peaks.clear();
            signals.last.clear();
            signals.charges.clear();
        }
        signals.charges.keySet().removeIf(k -> !bag.ids.containsKey(k));
        if (!banking && candidate.equals("chugging barrel") && tick-lastDrink <= 4)
        {
            old.amounts.forEach((name,amount) -> {
                if (amount > bag.amounts.getOrDefault(name,0))
                {
                    signals.uses.put(name,tick);
                    if (!bag.ids.containsKey(name)) signals.last.add(name);
                }
            });
        }
        if (!banking && tick - lastDrink <= 4 && !candidate.isEmpty()
            && old.amounts.getOrDefault(candidate, 0) > bag.amounts.getOrDefault(candidate, 0))
        {
            signals.uses.put(candidate, tick);
            if (!bag.ids.containsKey(candidate)) signals.last.add(candidate);
            candidate = "";
        }
        signals.last.removeAll(bag.ids.keySet());
        signals.uses.keySet().removeIf(k -> !bag.ids.containsKey(k) && !signals.last.contains(k));
        initial = false;
    }

    static boolean activity(Rule r, Options o, int tick, Signals sig, Activity weapon)
    {
        int delay = ticks(o.idle);
        boolean combat = tick - sig.combat <= delay;
        if (o.idleHide && tick - sig.active > delay && !combat) return false;
        if (o.combat && !combat) return false;
        if (!o.match) return true;
        switch (r.activity)
        {
            case THIEVING: return tick - sig.theft <= delay;
            case RUNNING: return tick - sig.run <= delay;
            case SKILL: return tick - sig.skillTick.getOrDefault(r.skill.name(), -100000) <= delay;
            case COMBAT: return combat;
            case MAGIC: case RANGED: case MELEE:
                Activity current = tick - sig.styleAt <= 5 ? sig.style : weapon;
                return combat && (current == ANY || current == r.activity);
            default: return true;
        }
    }

    static boolean inArea(Rule r, Area area)
    {
        return r.area == Area.ANY || r.area == area;
    }

    Input read(Rule r, Options o)
    {
        Input in = new Input();
        in.valid = inArea(r, area) && (r.book < 0 || bit(SPELLBOOK) == r.book);
        if (!in.valid) return in;
        in.icon = bag.ids.getOrDefault(r.item, 0);
        in.present = in.icon != 0;
        in.usedLast = signals.last.contains(r.item);
        in.allowed = !(o.bank && banking) && activity(r, o, tick, signals, weapon(bag.weapon));
        if (o.bank && banking) in.restriction = "Bank open";
        else if (o.combat && tick - signals.combat > ticks(o.idle)) in.restriction = "Waiting for combat";
        else if (o.idleHide && tick - signals.active > ticks(o.idle)) in.restriction = "Idle";
        if (r.book >= 0 && o.runes && !bag.canCast(r.title))
        {
            in.allowed = false;
            in.restriction = "Missing key runes";
        }
        int base = r.skill == null ? 0 : client.getRealSkillLevel(r.skill);
        int level = r.skill == null ? 0 : client.getBoostedSkillLevel(r.skill);
        switch (r.type)
        {
            case STOCK:
                in.value = bag.amounts.getOrDefault(r.item, 0);
                in.detail = in.value + " left";
                if (banking || (area == Area.TOA && !in.present && r.area != Area.TOA)) in.valid = false;
                break;
            case CHARGES:
                in.value = signals.charges.getOrDefault(r.item, UNKNOWN);
                if (r.title.equals("Binding necklace")) in.value = var(NECKLACE_OF_BINDING);
                if (r.title.equals("Amulet of glory")) in.value = bag.glory;
                if (in.value != UNKNOWN) in.detail = (r.title.equals("Amulet of glory") || r.title.equals("Binding necklace") ? "" : "Seen ") + in.value;
                break;
            case BOOST:
                if (r.item.equals("super combat potion") && bit(DIVINECOMBAT_POTION_TIME) > 0) { in.allowed = false; in.restriction = "Divine boost active"; }
                in.evidence = level > base && (r.item.isEmpty() || signals.uses.containsKey(r.item)
                    || (r.item.startsWith("dragon ") && tick - signals.spec <= 8 && in.present));
                int delta = Math.max(0, level - base);
                if (!r.item.isEmpty() && !in.present) signals.peaks.remove(r.id);
                int peak = !r.item.isEmpty() && !in.present ? 0 : signals.peaks.merge(r.id, delta, Math::max);
                in.value = o.percentage ? (peak > 0 ? (delta * 100 + peak - 1) / peak : 0) : o.limit == 0 ? delta : level;
                in.detail = o.percentage ? in.value + "%" : Integer.toString(level);
                if (delta == 0) signals.peaks.remove(r.id);
                break;
            case TIMER:
                timer(r, in);
                break;
            default:
                other(r, o, in, level);
        }
        return in;
    }

    void timer(Rule r, Input in)
    {
        int v = r.bit == 0 ? signals.remaining(r.title, tick) : bit(r.bit);
        int poison = var(POISON);
        switch (r.title)
        {
            case "Antipoison": case "Superantipoison": case "Antidote+": case "Antidote++":
                v = Math.max(0, -poison); break;
            case "Anti-venom": case "Anti-venom+": case "Extended anti-venom+":
                v = Math.max(0, -38 - poison); break;
            case "Charge": v = var(MAGEARENA_CHARGE); break;
            case "Tele Block": v = Math.max(0, v - 100); break;
            case "Stamina potion": case "Extended stamina potion":
                if (bit(STAMINA_ACTIVE) == 0) v = 0;
                break;
            case "Home teleport": case "Minigame teleport":
                boolean home = r.title.startsWith("Home");
                long seconds = (long)var(home ? AIDE_TELE_TIMER : SLUG2_REGIONUID) * 60L
                    + (home ? 1800 : 1200) - System.currentTimeMillis() / 1000;
                v = ticks((int)Math.max(0, Math.min(1800, seconds)));
                break;
            case "Cannon despawn": in.valid = var(DROPCANNON) == 4; break;
            case "Aggression estimate":
                in.valid = signals.end.containsKey(r.title);
                in.allowed &= tick - signals.combat <= 50;
                break;
            default: break;
        }
        if (r.group.equals("Potions") || r.group.equals("Raids"))
        {
            int age = tick - signals.uses.getOrDefault(r.item, -10000);
            boolean shared = r.bit == ANTIFIRE_POTION || r.bit == SUPER_ANTIFIRE_POTION
                || r.bit == STAMINA_DURATION || r.bit == RAIDS_OVERLOAD_TIMER || r.title.startsWith("Prayer enhance")
                || (r.group.equals("Potions") && r.bit == 0);
            if (shared)
            {
                String family = r.bit != 0 ? "bit" + r.bit : r.title.startsWith("Prayer enhance") ? "enhance" :
                    r.item.contains("venom") ? "venom" : "poison";
                if (age <= 3 && v > 0) signals.selected.put(family, r.item);
                if (!signals.selected.containsKey(family) && r.title.startsWith("Prayer enhance") && age <= 3)
                    signals.selected.put(family, r.item);
                if (v > 0 && !signals.selected.containsKey(family) && r.bit != 0 && in.present)
                {
                    long matches = catalogue.rules.stream().filter(x -> x.bit == r.bit && bag.ids.containsKey(x.item)).count();
                    if (matches == 1) signals.selected.put(family, r.item);
                }
                if (v == 0 && in.present && !signals.selected.containsKey(family))
                {
                    boolean only = catalogue.rules.stream().noneMatch(x -> x != r && x.group.equals(r.group)
                        && x.bit == r.bit && bag.ids.containsKey(x.item)
                        && (r.bit != 0 || x.item.contains("venom") == r.item.contains("venom")));
                    if (only) signals.selected.put(family, r.item);
                }
                if (!r.item.equals(signals.selected.get(family))) in.valid = false;
            }
            if (r.bit == ANTIFIRE_POTION && bit(SUPER_ANTIFIRE_POTION) > 0) in.valid = false;
            if (r.bit == DIVINEATTACK_POTION_TIME || r.bit == DIVINESTRENGTH_POTION_TIME ||
                r.bit == DIVINEDEFENCE_POTION_TIME || r.bit == DIVINEMAGIC_POTION_TIME || r.bit == DIVINERANGE_POTION_TIME)
            {
                boolean combo = (r.bit != DIVINEMAGIC_POTION_TIME && r.bit != DIVINERANGE_POTION_TIME && bit(DIVINECOMBAT_POTION_TIME) > 0)
                    || ((r.bit == DIVINEDEFENCE_POTION_TIME || r.bit == DIVINEMAGIC_POTION_TIME) && bit(DIVINEBATTLEMAGE_POTION_TIME) > 0)
                    || ((r.bit == DIVINEDEFENCE_POTION_TIME || r.bit == DIVINERANGE_POTION_TIME) && bit(DIVINEBASTION_POTION_TIME) > 0)
                    || (r.bit == DIVINEDEFENCE_POTION_TIME && bit(MOONLIGHT_POTION_TIME) > 0);
                int old = lastBit.getOrDefault(r.id, 0);
                if (combo && age > 3 && v > old) blocked.add(r.id);
                if (age <= 3 || (!combo && v > old)) blocked.remove(r.id);
                if (blocked.contains(r.id)) in.valid = false;
            }
        }
        Integer prior = lastBit.put(r.id, v);
        if (prior == null || prior != v) sampledAt.put(r.id, tick);
        if (r.group.equals("Status") && Signals.isIce(r.title) && signals.freezeTick < tick-48)
            in.valid = false;
        if (r.bit == IMBUED_HEART_TIMER && r.title.equals("Imbued heart") && bag.ids.containsKey("saturated heart"))
            in.valid = false;
        if (r.bit == ARCEUUS_RESURRECTION_ACTIVE && v > 0 && !signals.end.containsKey(r.title))
            signals.end.put(r.title,tick + client.getBoostedSkillLevel(Skill.MAGIC) * (bit(CA_TIER_STATUS_MASTER)==2 ? 2 : 1));
        if (r.bit == ARCEUUS_RESURRECTION_ACTIVE && v == 0) signals.end.remove(r.title);
        if (r.cooldown > 0 && bit(r.cooldown) > 0)
        {
            in.allowed = false;
            in.restriction = "Cooldown active";
            if (r.bit != 0 && r.ready) v = Math.max(v, 1);
        }
        in.value = v;
        if (r.scale > 0 && v > 0)
        {
            // Coarse counters only change every N ticks. Never announce expiry before the server.
            int elapsed = Math.min(r.scale - 1, tick - sampledAt.getOrDefault(r.id, tick));
            in.seconds = (int)Math.ceil(((long)v * r.scale - elapsed) * 0.6);
        }
        if (v > 0 && r.scale == 0 && signals.end.containsKey(r.title))
            in.seconds = (int)Math.ceil(signals.remaining(r.title,tick) * 0.6);
    }

    void other(Rule r, Options o, Input in, int level)
    {
        if (r.group.equals("Random events"))
        {
            in.value = visitors.containsKey(r) ? 1 : 0;
            in.detail = "Random";
            return;
        }
        if (r.group.equals("Nightmare Zone"))
        {
            in.value = signals.remaining(r.title,tick);
            in.detail = "Spawned";
            return;
        }
        boolean placed = var(DROPCANNON) == 4;
        switch (r.title)
        {
            case "Prayer depleted":
                if (client.getBoostedSkillLevel(Skill.PRAYER) > 0) signals.end.remove(r.title);
                in.value = signals.remaining(r.title,tick);
                in.detail = "0 pp / 0s";
                break;
            case "Prayer":
                in.value = level;
                int drain = PrayerEstimate.drain(client);
                in.detail = PrayerEstimate.detail(level,bag.prayerBonus,drain,
                    bit(PRAYER_REGENERATION_POTION_TIMER),client.getRealSkillLevel(Skill.PRAYER));
                if (o.prayerSeconds && level > 0)
                    in.value = drain == 0 ? Integer.MAX_VALUE : PrayerEstimate.seconds(level,bag.prayerBonus,drain,
                        bit(PRAYER_REGENERATION_POTION_TIMER),client.getRealSkillLevel(Skill.PRAYER));
                break;
            case "Hitpoints": in.value = level; break;
            case "Energy restored": case "Run energy": in.value = energy; break;
            case "Special attack": in.value = lastSpec / 10; in.detail = in.value + "%"; break;
            case "Oxygen": in.value = bit(FOSSIL_UNDERWATER_OXYGEN) / 10; in.valid = in.value > 0; break;
            case "Absorption": in.value = bit(NZONE_ABSORB_POTION_EFFECTS); break;
            case "Inventory full": in.value = bag.slots == 28 ? 1 : 0; break;
            case "Poisoned": in.value = var(POISON) > 0 && var(POISON) < 1000000 ? 1 : 0; break;
            case "Venomed": in.value = var(POISON) >= 1000000 ? 1 : 0; break;
            case "Stats drained":
                in.value = 0;
                for (Skill s : Skill.values())
                    if (s != Skill.HITPOINTS && s != Skill.PRAYER && client.getBoostedSkillLevel(s) < client.getRealSkillLevel(s))
                    { in.value = 1; in.detail = s.getName(); break; }
                break;
            case "Cannon empty":
                int balls = var(ROCKTHROWER);
                in.value = placed && balls <= o.limit && bit(MCANNON_DECAYED) == 0 ? (balls == 0 ? 1 : 2) : 0;
                in.detail = balls + " left";
                break;
            case "Cannon low": in.value = var(ROCKTHROWER); in.valid = placed && in.value > 0 && bit(MCANNON_DECAYED) == 0; break;
            case "Repair cannon": in.value = placed ? bit(MCANNON_DECAYED) : 0; break;
            case "Task remaining": in.value = previousTask; in.valid = previousTask > 0; break;
            case "Task complete": in.value = tick < taskDone ? 1 : 0; break;
            case "Ammunition": in.value = bag.ammo; in.icon = bag.ammoIcon; in.valid = bag.ammo > 0 && weapon(bag.weapon) == RANGED; break;
            case "Rune pouch":
                in.value = bag.pouchMin;
                if (in.value != Integer.MAX_VALUE) in.detail = bag.pouchRune + " " + in.value;
                break;
            case "Burn damage": in.value = bit(PLAYER_OWN_BURN_DAMAGE_TOTAL); break;
            default: break;
        }
    }
}
