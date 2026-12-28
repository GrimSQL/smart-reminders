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
import static com.smartreminders.Engine.Cue;
import static com.smartreminders.Rule.*;

final class SmartRemindersOverlay extends Overlay
{
    private static final Color RED = new Color(0xffaaaa);
    private static final Color YELLOW = new Color(0xffda67);
    private static final java.util.Map<BufferedImage,Color> TINTS = new java.util.WeakHashMap<>();

    // Sample the liquid rather than the grey glass and brown stopper. Item sprites load asynchronously.
    static Color potionTint(BufferedImage icon)
    {
        if (icon == null) return null;
        Color cached = TINTS.get(icon);
        if (cached != null) return cached;
        int red = 0, green = 0, blue = 0, total = 0;
        for (int y = icon.getHeight()/3; y < icon.getHeight(); y++)
            for (int x = icon.getWidth()/4; x < icon.getWidth()*3/4; x++)
            {
                int pixel = icon.getRGB(x,y);
                if ((pixel >>> 24) < 128) continue;
                int r = pixel >> 16 & 255, g = pixel >> 8 & 255, b = pixel & 255;
                int weight = Math.max(r,Math.max(g,b)) - Math.min(r,Math.min(g,b));
                if (weight < 25) continue;
                red += r * weight;
                green += g * weight;
                blue += b * weight;
                total += weight;
            }
        if (total == 0) return null;
        float[] hsb = Color.RGBtoHSB(red/total,green/total,blue/total,null);
        Color tint = Color.getHSBColor(hsb[0],Math.min(0.30f,hsb[1]),1f);
        TINTS.put(icon,tint);
        return tint;
    }

    static int pulseAlpha(Alert alert, long now)
    {
        if (!alert.options.pulse || alert.passive) return 0;
        if (alert.cue == Cue.EXPIRED)
        {
            double progress = (now - alert.startedAt) / 900_000_000.0;
            return progress < 0 || progress >= 1 ? 0 : (int)(60 * Math.sin(progress * Math.PI));
        }
        if (alert.rule.type != Type.TIMER && alert.rule.type != Type.BOOST && !alert.rule.cannonAmmo()) return 0;
        return 32 + (int)(28 * Math.sin(now / 1_000_000_000.0 * Math.PI));
    }

    private final SmartRemindersPlugin plugin;
    private final IntFunction<BufferedImage> image;
    private volatile List<Hit> hits = List.of();

    static final class Hit
    {
        final Alert alert;
        final Rectangle bounds;
        Hit(Alert alert, Rectangle bounds) { this.alert = alert; this.bounds = bounds; }
    }

    final net.runelite.client.input.MouseAdapter clicks = new net.runelite.client.input.MouseAdapter()
    {
        private boolean captured;
        @Override public java.awt.event.MouseEvent mousePressed(java.awt.event.MouseEvent e)
        {
            if (e.getButton() != java.awt.event.MouseEvent.BUTTON1) return e;
            captured = false;
            if (e.isConsumed() || e.isAltDown() || e.isControlDown() || e.isShiftDown()) return e;
            Rectangle area = getBounds();
            for (Hit hit : hits)
            {
                if (hit.bounds.contains(e.getX()-area.x,e.getY()-area.y) && plugin.visible.contains(hit.alert))
                {
                    plugin.dismissed.add(hit.alert);
                    captured = true;
                    e.consume();
                    break;
                }
            }
            return e;
        }

        @Override public java.awt.event.MouseEvent mouseReleased(java.awt.event.MouseEvent e)
        {
            if (captured && e.getButton() == java.awt.event.MouseEvent.BUTTON1) e.consume();
            return e;
        }

        @Override public java.awt.event.MouseEvent mouseClicked(java.awt.event.MouseEvent e)
        {
            if (captured && e.getButton() == java.awt.event.MouseEvent.BUTTON1) { e.consume(); captured=false; }
            return e;
        }
    };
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
        if (all.isEmpty()) { hits = List.of(); return null; }
        List<Hit> next = new ArrayList<>();
        Dimension size = paint(g,all,plugin.prefs.rows,plugin.page,image,next,System.nanoTime());
        hits = next;
        return size;
    }

    static Dimension paint(Graphics2D original, List<Alert> all, int rows, int page, IntFunction<BufferedImage> image)
    {
        return paint(original,all,rows,page,image,null,System.nanoTime());
    }

    static Dimension paint(Graphics2D original,List<Alert> all,int rows,int page,IntFunction<BufferedImage> image,List<Hit> hits,long now)
    {
        Graphics2D g = (Graphics2D)original.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int y = 0, w = 298;
        for (Alert alert : page(all, rows, page))
        {
            Options o = alert.options;
            boolean compact = o.style == Style.COMPACT, paper = o.style == Style.PARCHMENT;
            boolean minimal = o.style == Style.MINIMAL;
            boolean bold = o.style == Style.BOLD, custom = o.style == Style.CUSTOM;
            int size = custom ? o.size : compact ? 12 : bold ? 16 : 14;
            Color bg = custom ? new Color(o.background) : ColorScheme.DARKER_GRAY_COLOR;
            Color fg = custom ? new Color(o.foreground) : paper ? new Color(0xffedca) : new Color(0xfafafa);
            Color accent = paper ? new Color(0xf1cc86) : bold ? new Color(0xffdb94) : new Color(o.colour);
            boolean showIcon = o.icon && !minimal;
            boolean tintPotion = !custom && alert.cue == Cue.POTION && alert.icon > 0;
            BufferedImage icon = showIcon || tintPotion ? image.apply(alert.icon) : null;
            int alpha = pulseAlpha(alert,now);
            if (!custom)
            {
                if (alert.cue == Cue.EMPTY || alert.cue == Cue.EXPIRED && alpha > 0) accent = RED;
                else if (alert.cue == Cue.LOW_AMMO) accent = YELLOW;
                else if (tintPotion)
                {
                    Color tint = potionTint(icon);
                    if (tint != null) accent = tint;
                }
            }
            Font label = new Font(paper ? Font.SERIF : Font.SANS_SERIF, Font.BOLD, size);
            Font value = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(11, size - 1));
            FontMetrics metrics = g.getFontMetrics(label);
            int x = o.icon && !minimal ? (compact ? 30 : 41) : 13;
            int valueWidth = g.getFontMetrics(value).stringWidth(alert.detail);
            int width = w - x - 12;
            String name = alert.text;
            boolean wrap = metrics.stringWidth(name) + valueWidth + 10 > width;
            while (metrics.stringWidth(name) > width && name.length() > 1)
                name = name.substring(0, name.length() - 2) + "…";
            int line = metrics.getHeight();
            int h = line + (minimal ? 5 : compact ? 8 : 18) + (wrap ? line : 0);
            if (hits != null) hits.add(new Hit(alert,new Rectangle(0,y,w,h)));
            int radius = paper ? 3 : compact ? 4 : 10;
            g.setColor(new Color(0,0,0,110));
            g.fillRoundRect(1, y + 2, w, h, radius, radius);
            g.setColor(new Color(bg.getRed(), bg.getGreen(), bg.getBlue(), custom ? o.opacity : minimal ? 178 : 255));
            g.fillRoundRect(0,y,w,h,radius,radius);
            if (alpha > 0)
            {
                g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), alpha));
                g.fillRoundRect(0,y,w,h,radius,radius);
                g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), alpha * 4));
                g.drawRoundRect(0,y,w-1,h-1,radius,radius);
            }
            g.setColor(accent);
            if (minimal) g.fillRect(6,y+h-2,w-12,1);
            else g.fillRoundRect(1, y + 4, bold ? 5 : 3, h - 8, 3,3);
            if (showIcon)
            {
                int d = compact ? 19 : 26;
                if (o.pulse && alert.rule.cannonAmmo())
                {
                    int glow = (int)(95 + 85*Math.sin(now/1_000_000_000.0*Math.PI));
                    g.setColor(new Color((accent.getRGB() & 0xffffff) | glow << 24,true));
                    g.fillOval(6,y+(h-d)/2-2,d+4,d+4);
                }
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
            ScreenFlash current = plugin.effect;
            if (current != null) current.paint(g,plugin.client.getCanvasWidth(),plugin.client.getCanvasHeight(),System.nanoTime());
            return null;
        }
    }
}
