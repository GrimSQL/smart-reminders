package com.smartreminders;

import java.awt.*;
import static com.smartreminders.SmartRemindersConfig.FlashStyle;

final class ScreenFlash
{
    private final FlashStyle style;
    private final int rgb, width, strength;
    private final long start, duration;

    private ScreenFlash(FlashStyle style, int rgb, int width, int strength, int millis, long now)
    {
        this.style = style;
        this.rgb = rgb & 0xffffff;
        this.width = Math.max(1,Math.min(30,width));
        this.strength = Math.max(1,Math.min(100,strength));
        start = now;
        duration = Math.max(200,Math.min(3000,millis))*1_000_000L;
    }

    static ScreenFlash create(Rule.Options o, SmartRemindersConfig settings, long now)
    {
        return create(Rule.GLOBAL,o,settings,now);
    }

    static int colour(Rule r,Rule.Options o,int fallback)
    {
        if (o.flash) return o.flashRgb;
        if (!o.flashByType) return fallback;
        if (r.title.startsWith("Prayer") || r.title.equals("Super restore")) return o.prayerRgb;
        if (r.title.equals("Hitpoints")) return o.hpRgb;
        switch (r.activity)
        {
            case MELEE: case MAGIC: case RANGED: case COMBAT: return o.combatRgb;
            default: return r.heart() || r.cannonAmmo() || r.title.equals("Special attack")
                || r.group.equals("Raid boosts") || r.title.startsWith("Overload") ? o.combatRgb : fallback;
        }
    }

    static ScreenFlash create(Rule r,Rule.Options o, SmartRemindersConfig settings, long now)
    {
        if (o.flash) return new ScreenFlash(o.flashStyle,o.flashRgb,o.flashWidth,o.flashStrength,o.flashMillis,now);
        if (o.suppressFlash || !settings.flashAll()) return null;
        return new ScreenFlash(settings.flashStyle(),colour(r,o,settings.flashRgb().getRGB()),settings.flashWidth(),
            settings.flashStrength(),settings.flashMillis(),now);
    }

    boolean active(long now) { return now-start < duration; }

    void paint(Graphics2D graphics,int w,int h,long now)
    {
        if (!active(now)) return;
        Graphics2D g = (Graphics2D)graphics.create();
        double progress = (double)(now-start)/duration;
        double intensity = strength/100.0 * (style == FlashStyle.BORDER ? 1 : Math.sin(progress*Math.PI));
        if (style != FlashStyle.BORDER)
        {
            int alpha = (int)Math.round(intensity * (style == FlashStyle.FULL ? 110 : 40));
            g.setColor(new Color(rgb | alpha << 24,true));
            g.fillRect(0,0,w,h);
        }
        if (style != FlashStyle.FULL)
        {
            g.setColor(new Color(rgb | (int)Math.round(255*intensity) << 24,true));
            g.fillRect(0,0,w,width);
            g.fillRect(0,h-width,w,width);
            g.fillRect(0,width,width,h-2*width);
            g.fillRect(w-width,width,width,h-2*width);
        }
        g.dispose();
    }
}
