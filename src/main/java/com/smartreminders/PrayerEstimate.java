package com.smartreminders;

import net.runelite.api.Client;
import net.runelite.api.Prayer;

final class PrayerEstimate
{
    private static final Prayer[] PRAYERS = Prayer.values();

    static int drain(Client client)
    {
        int total = 0;
        boolean ranged = false, magic = false, melee = false;
        for (Prayer p : PRAYERS)
        {
            if (client.getVarbitValue(p.getVarbit()) == 0) continue;
            switch (p)
            {
                case THICK_SKIN: case BURST_OF_STRENGTH: case CLARITY_OF_THOUGHT:
                case SHARP_EYE: case MYSTIC_WILL: case RAPID_RESTORE: total++; break;
                case RAPID_HEAL: case PROTECT_ITEM: case PRESERVE: total+=2; break;
                case RETRIBUTION: total+=3; break;
                case ROCK_SKIN: case SUPERHUMAN_STRENGTH: case IMPROVED_REFLEXES:
                case HAWK_EYE: case MYSTIC_LORE: case REDEMPTION: total+=6; break;
                case STEEL_SKIN: case ULTIMATE_STRENGTH: case INCREDIBLE_REFLEXES:
                case PROTECT_FROM_MAGIC: case PROTECT_FROM_MISSILES: case PROTECT_FROM_MELEE:
                case CHIVALRY: total+=12; break;
                case EAGLE_EYE: case DEADEYE: ranged=true; break;
                case MYSTIC_MIGHT: case MYSTIC_VIGOUR: magic=true; break;
                case SMITE: total+=18; break;
                case PIETY: case ZEAL: melee=true; break;
                case RIGOUR: case AUGURY: total+=24; break;
                default: break;
            }
        }
        return total + (ranged ? 12 : 0) + (magic ? 12 : 0) + (melee ? 24 : 0);
    }

    static String detail(int points,int bonus,int drain,int restores,int max)
    {
        if (points <= 0) return "0 pp / 0s";
        if (drain == 0) return points + " pp / No drain";
        return points + " pp / ~" + seconds(points,bonus,drain,restores,max) + "s";
    }

    static int seconds(int points,int bonus,int drain,int restores,int max)
    {
        if (points <= 0) return 0;
        if (drain <= 0) return Integer.MAX_VALUE;
        int perPoint = Math.max(1,60+2*bonus);
        long units = (long)points * perPoint;
        // A regeneration dose restores at most one point every twelve game ticks.
        for (int i=1;i<=Math.min(restores,66) && 12*i*drain<units;i++)
        {
            if (units-12*i*drain <= (long)(max-1)*perPoint) units += perPoint;
        }
        return (int)((units*3 + 5*drain-1)/(5*drain));
    }
}
