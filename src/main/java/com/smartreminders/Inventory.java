package com.smartreminders;

import java.util.*;
import java.util.regex.*;
import net.runelite.api.*;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.Text;

final class Inventory
{
    static final Pattern DOSE = Pattern.compile("\\s*\\(([1-9])\\)$");
    static final int[] QUANTITIES = {VarbitID.RUNE_POUCH_QUANTITY_1, VarbitID.RUNE_POUCH_QUANTITY_2,
        VarbitID.RUNE_POUCH_QUANTITY_3, VarbitID.RUNE_POUCH_QUANTITY_4, VarbitID.RUNE_POUCH_QUANTITY_5, VarbitID.RUNE_POUCH_QUANTITY_6};
    static final int[] TYPES = {VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_TYPE_2,
        VarbitID.RUNE_POUCH_TYPE_3, VarbitID.RUNE_POUCH_TYPE_4, VarbitID.RUNE_POUCH_TYPE_5, VarbitID.RUNE_POUCH_TYPE_6};
    final Map<String,Integer> ids = new HashMap<>(), amounts = new HashMap<>();
    final Map<Integer,Integer> runes = new HashMap<>();
    String weapon = "";
    int prayerBonus, glory, ammo, ammoIcon, slots, pouchMin = Integer.MAX_VALUE;
    String pouchRune = "";

    static final Map<Integer,String> MIXES = new HashMap<>();
    static
    {
        int[] two = {11429,11433,11437,11443,11445,11449,11453,11457,11461,11465,11469,11473,11477,11481,
            11485,11489,11493,11497,11501,11505,11509,11513,11517,11521,11960,12633,21994,22221,26350};
        for (int i=0; i<two.length; i++)
        {
            String name = Catalogue.MIX_NAMES[i].toLowerCase(Locale.ROOT);
            MIXES.put(two[i],name);
            MIXES.put(two[i] + (i == 3 ? -2 : i >= 26 ? 3 : 2),name);
        }
    }

    static final String[] RAID_ITEMS = {"elder", "twisted", "kodai", "revitalisation", "prayer enhance",
        "xeric's aid", "overload", "antipoison"};
    static final String[] TIERS = {" (-)", "", " (+)"};

    static String key(String raw, int id)
    {
        if (id == 30125 || id == 30128 || id == 30131 || id == 30134) return "prayer regeneration potion";
        if (id == 20724) return "imbued heart";
        if (id == 27641) return "saturated heart";
        if (MIXES.containsKey(id)) return MIXES.get(id);
        int n = id >= 20913 && id <= 20996 ? id - 20913 :
            id >= 25754 && id <= 25765 ? 84 + id - 25754 : -1;
        if (n >= 0) return RAID_ITEMS[n / 12] + TIERS[n % 12 / 4];
        return base(raw);
    }

    static String base(String raw)
    {
        String n = DOSE.matcher(raw.toLowerCase(Locale.ROOT)).replaceFirst("").trim();
        if (n.equals("tears of elidinis")) return n;
        if (n.endsWith(" (o)")) n = n.substring(0,n.length()-4);
        if (n.endsWith(" (t)")) n = n.substring(0,n.length()-4);
        if (n.startsWith("divine rune pouch") || n.startsWith("rune pouch")) return "rune pouch";
        if (n.startsWith("ring of suffering")) return "ring of suffering";
        if (n.startsWith("half a ")) return n.substring(7);
        if (n.endsWith(" pie") && n.startsWith("half ")) return n.substring(5);
        if (n.equals("extended antifire potion")) return "extended antifire";
        if (n.equals("extended super antifire potion")) return "extended super antifire";
        if (n.equals("super antifire")) return "super antifire potion";
        if (n.equals("antifire")) return "antifire potion";
        if (n.equals("tanzanite helm") || n.equals("magma helm")) return "serpentine helm";
        if (n.equals("sanguine scythe of vitur") || n.equals("holy scythe of vitur")) return "scythe of vitur";
        if (n.equals("holy sanguinesti staff")) return "sanguinesti staff";
        return n.replace("(-)", " (-)").replace("(+)", " (+)").replace("  ", " ").trim();
    }

    void add(String raw, int id, int quantity)
    {
        Matcher m = DOSE.matcher(raw);
        String n = key(raw,id);
        ids.put(n, id);
        if (n.equals("amulet of glory")) glory = Math.max(glory, m.find(0) ? Integer.parseInt(m.group(1)) : 0);
        m.reset();
        amounts.merge(n, (m.find() ? Integer.parseInt(m.group(1)) : 1) * quantity, Integer::sum);
        if (n.equals("toxic blowpipe")) ids.put("blowpipe darts", id);
    }

    void read(Client c, ItemManager items)
    {
        for (int container : new int[]{InventoryID.INV, InventoryID.WORN})
        {
            ItemContainer bag = c.getItemContainer(container);
            if (bag == null) continue;
            int slot = -1;
            for (Item i : bag.getItems())
            {
                slot++;
                if (i.getId() <= 0) continue;
                if (container == InventoryID.INV) slots++;
                ItemComposition def = items.getItemComposition(i.getId());
                if (def.getNote() != -1) continue;
                String name = Text.removeTags(def.getName()).toLowerCase(Locale.ROOT);
                add(name, i.getId(), i.getQuantity());
                if (container == InventoryID.WORN)
                {
                    var stats = items.getItemStats(i.getId());
                    if (stats != null && stats.getEquipment() != null) prayerBonus += stats.getEquipment().getPrayer();
                }
                if (container == InventoryID.INV)
                {
                    if (name.endsWith(" rune")) runes.merge(i.getId(), i.getQuantity(), Integer::sum);
                }
                else if (slot == EquipmentInventorySlot.WEAPON.getSlotIdx()) weapon = name;
                else if (slot == EquipmentInventorySlot.AMMO.getSlotIdx())
                {
                    ammo = i.getQuantity();
                    ammoIcon = i.getId();
                }
            }
        }
        // Only use a secondary container while its parent is actually carried.
        if (ids.containsValue(27314)) secondary(c,items,InventoryID.TOA_MIDRAIDLOOT_BAG,false);
        if (ids.containsValue(30000)) secondary(c,items,InventoryID.PREPOT_DEVICE_INV,true);
        if (!ids.containsKey("rune pouch")) return;
        EnumComposition types = c.getEnum(EnumID.RUNEPOUCH_RUNE);
        for (int i = 0; i < TYPES.length; i++)
        {
            int type = c.getVarbitValue(TYPES[i]);
            if (type <= 0) continue;
            int id = types.getIntValue(type);
            int amount = c.getVarbitValue(QUANTITIES[i]);
            runes.merge(id, amount, Integer::sum);
            if (amount < pouchMin)
            {
                pouchMin = amount;
                pouchRune = items.getItemComposition(id).getName();
            }
        }
    }

    private void secondary(Client c, ItemManager items, int container, boolean barrel)
    {
        ItemContainer extra = c.getItemContainer(container);
        if (extra == null) return;
        for (Item i : extra.getItems())
        {
            if (i.getId() <= 0 || i.getQuantity() <= 0) continue;
            String name = Text.removeTags(items.getItemComposition(i.getId()).getName());
            if (!barrel)
            {
                if (i.getId() >= 27315 && i.getId() <= 27349) add(name,i.getId(),i.getQuantity());
                continue;
            }
            String n = key(name,i.getId());
            ids.putIfAbsent(n,i.getId());
            amounts.merge(n,i.getQuantity(),Integer::sum);
        }
    }

    boolean has(int id, int amount)
    {
        int combined = id == 564 || id == 566 ? runes.getOrDefault(30843,0) : 0;
        return combined + runes.getOrDefault(id, 0) >= amount;
    }

    boolean canCast(String title)
    {
        switch (title)
        {
            case "Thrall": return has(564, 1);
            case "Vengeance": return has(560, 2) && has(9075, 4);
            case "Death charge": return has(566, 1) && has(565, 1) && has(560, 1);
            case "Shadow veil": return has(564, 1);
            case "Ward of Arceuus": return has(566, 1) && has(564, 1);
            case "Mark of Darkness": return has(566, 1) && has(564, 1);
            case "Magic imbue": return has(9075, 2);
            default: return true;
        }
    }
}
