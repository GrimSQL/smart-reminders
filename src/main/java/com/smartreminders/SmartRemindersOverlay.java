package com.smartreminders;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.ArrayList;
import java.util.function.IntFunction;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.ui.overlay.*;
import net.runelite.client.ui.ColorScheme;
import static com.smartreminders.Engine.Alert;
import static com.smartreminders.Rule.*;

final class SmartRemindersOverlay extends Overlay
{
    private final SmartRemindersPlugin plugin;
    private final IntFunction<BufferedImage> image;
    SmartRemindersOverlay(SmartRemindersPlugin plugin, IntFunction<BufferedImage> image)
    {
        super(plugin);
        this.plugin = plugin;
        this.image = image;
        setPosition(OverlayPosition.TOP_CENTER);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
    }

    static List<Alert> page(List<Alert> all, int rows, int page)
    {
        if (all.size() <= rows) return all;
        int offset = Math.floorMod(page, (all.size() + rows - 1) / rows) * rows;
        return new ArrayList<>(all.subList(offset, Math.min(offset + rows, all.size())));
    }

    @Override public Dimension render(Graphics2D g)
    {
        List<Alert> all = plugin.visible;
        if (all.isEmpty()) return null;
        return paint(g, all, plugin.prefs.rows, plugin.page, image);
    }

    static Dimension paint(Graphics2D original, List<Alert> all, int rows, int page, IntFunction<BufferedImage> image)
    {
        Graphics2D g = (Graphics2D)original.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int y = 0, w = 298;
        for (Alert alert : page(all, rows, page))
        {
            Options o = alert.options;
            boolean compact = o.style == Style.COMPACT, paper = o.style == Style.PARCHMENT;
            boolean bold = o.style == Style.BOLD, custom = o.style == Style.CUSTOM;
            int size = custom ? o.size : compact ? 12 : bold ? 16 : 14;
            Color bg = custom ? new Color(o.background) : ColorScheme.DARKER_GRAY_COLOR;
            Color fg = custom ? new Color(o.foreground) : paper ? new Color(0xffedca) : new Color(0xfafafa);
            Color accent = paper ? new Color(0xf1cc86) : bold ? new Color(0xffdb94) : new Color(o.colour);
            Font label = new Font(paper ? Font.SERIF : Font.SANS_SERIF, Font.BOLD, size);
            Font value = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(11, size - 1));
            FontMetrics metrics = g.getFontMetrics(label);
            int x = o.icon ? (compact ? 30 : 41) : 13;
            int valueWidth = g.getFontMetrics(value).stringWidth(alert.detail);
            int width = w - x - 12;
            String name = alert.text;
            boolean wrap = metrics.stringWidth(name) + valueWidth + 10 > width;
            while (metrics.stringWidth(name) > width && name.length() > 1)
                name = name.substring(0, name.length() - 2) + "…";
            int line = metrics.getHeight();
            int h = line + (compact ? 8 : 18) + (wrap ? line : 0);
            int radius = paper ? 3 : compact ? 4 : 10;
            g.setColor(new Color(0,0,0,110));
            g.fillRoundRect(1, y + 2, w, h, radius, radius);
            g.setColor(new Color(bg.getRed(), bg.getGreen(), bg.getBlue(), custom ? o.opacity : 255));
            g.fillRoundRect(0,y,w,h,radius,radius);
            if (o.pulse && !alert.passive && (alert.rule.type == Type.TIMER || alert.rule.type == Type.BOOST))
            {
                double phase = System.nanoTime() / 1_000_000_000.0 * Math.PI;
                int alpha = 32 + (int)(28 * Math.sin(phase));
                g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), alpha));
                g.fillRoundRect(0,y,w,h,radius,radius);
                g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), alpha * 4));
                g.drawRoundRect(0,y,w-1,h-1,radius,radius);
            }
            g.setColor(accent);
            g.fillRoundRect(1, y + 4, bold ? 5 : 3, h - 8, 3,3);
            if (o.icon)
            {
                int d = compact ? 19 : 26;
                BufferedImage icon = image.apply(alert.icon);
                if (icon != null) g.drawImage(icon, 8, y + (h - d)/2, d, d, null);
            }
            int baseline = y + (h - (wrap ? 2 : 1)*line)/2 + metrics.getAscent();
            g.setFont(label);
            g.setColor(fg);
            g.drawString(name, x, baseline);
            g.setFont(value);
            g.setColor(accent);
            g.drawString(alert.detail, w - valueWidth - 11, baseline + (wrap ? line : 0));
            y += h + (compact ? 3 : 5);
        }
        if (all.size() > rows)
        {
            int pages = (all.size()+rows-1)/rows;
            g.setColor(ColorScheme.DARKER_GRAY_COLOR);
            g.fillRoundRect(w-108,y,108,20,6,6);
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,11));
            g.drawString(all.size()+" alerts   "+(Math.floorMod(page,pages)+1)+" / "+pages, w-100,y+14);
            y += 22;
        }
        g.dispose();
        return new Dimension(w+2,y);
    }

    static final class Items extends WidgetItemOverlay
    {
        private final SmartRemindersPlugin plugin;
        Items(SmartRemindersPlugin plugin)
        {
            this.plugin = plugin;
            showOnInventory();
            showOnEquipment();
        }

        @Override public void renderItemOverlay(Graphics2D g, int id, WidgetItem item)
        {
            for (Alert a : plugin.highlights)
            {
                if (a.icon != id) continue;
                Rectangle b = item.getCanvasBounds();
                g.setColor(new Color(a.options.colour));
                g.drawRoundRect(b.x, b.y, b.width - 1, b.height - 1, 6, 6);
                break;
            }
        }
    }

    static final class Flash extends Overlay
    {
        private final SmartRemindersPlugin plugin;
        Flash(SmartRemindersPlugin plugin)
        {
            this.plugin = plugin;
            setPosition(OverlayPosition.DYNAMIC);
            setLayer(OverlayLayer.ABOVE_WIDGETS);
        }
        @Override public Dimension render(Graphics2D g)
        {
            if (System.nanoTime() < plugin.flashUntil)
            {
                g.setColor(new Color(plugin.flashColour & 0x00ffffff | 0x30000000, true));
                g.fillRect(0,0,plugin.client.getCanvasWidth(),plugin.client.getCanvasHeight());
            }
            return null;
        }
    }
}
