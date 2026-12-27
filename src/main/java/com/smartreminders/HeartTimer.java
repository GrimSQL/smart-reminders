package com.smartreminders;

import java.awt.Color;
import java.awt.image.BufferedImage;
import net.runelite.client.ui.overlay.infobox.InfoBox;
import net.runelite.client.ui.overlay.infobox.InfoBoxManager;

final class HeartTimer extends InfoBox
{
    final int item;
    volatile int seconds;

    HeartTimer(SmartRemindersPlugin plugin,BufferedImage image,int id,String name)
    {
        super(image,plugin);
        item = id;
        setTooltip(name + " cooldown");
    }

    @Override public String getText()
    {
        int s = seconds;
        return s/60 + ":" + (s%60 < 10 ? "0" : "") + s%60;
    }

    @Override public Color getTextColor() { return seconds <= 10 ? Color.YELLOW : Color.WHITE; }

    static boolean alreadyShown(InfoBoxManager boxes)
    {
        for (InfoBox box : boxes.getInfoBoxes())
            if ("IMBUEDHEART".equals(box.getName()) || "Imbued/Saturated heart".equals(box.getTooltip()))
                return true;
        return false;
    }
}
