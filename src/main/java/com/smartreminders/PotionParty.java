package com.smartreminders;

import java.awt.*;
import java.awt.image.BufferedImage;
import net.runelite.api.Player;
import net.runelite.client.ui.overlay.*;
import static com.smartreminders.Rule.*;

final class PotionParty extends Overlay
{
    private final SmartRemindersPlugin plugin;
    private static final BufferedImage[] FRAMES = new BufferedImage[16];

    static
    {
        for (int i=0;i<FRAMES.length;i++) FRAMES[i] = frame(i);
    }

    PotionParty(SmartRemindersPlugin plugin)
    {
        super(plugin);
        this.plugin = plugin;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);
    }

    static boolean potion(Rule r)
    {
        return r.type == Type.BOOST && r.potionBoost() ||
            r.type == Type.TIMER && !r.ready && (r.group.equals("Potions") ||
                r.title.equals("Liquid adrenaline") || r.title.startsWith("Overload") ||
                r.title.startsWith("Prayer enhance"));
    }

    static boolean due(Engine.Alert alert, Engine.Input input)
    {
        return !alert.passive && input.present && potion(alert.rule) &&
            (alert.rule.type != Type.TIMER || input.value == 0);
    }

    @Override public Dimension render(Graphics2D graphics)
    {
        if (!plugin.dancing || plugin.paused) return null;
        Player player = plugin.client.getLocalPlayer();
        if (player == null) return null;
        net.runelite.api.Point feet = player.getCanvasTextLocation(graphics,"",0);
        if (feet == null) return null;
        int x = feet.getX(), y = feet.getY();
        int right = plugin.client.getViewportXOffset() + plugin.client.getViewportWidth();
        int side = x+80 < right ? 1 : -1;
        BufferedImage image = FRAMES[(int)(System.nanoTime()/75000000L) & 15];
        graphics.drawImage(image,x+side*50-30,y-64,null);
        return null;
    }

    // One two-step loop. The planted foot stays fixed while the other kicks.
    static BufferedImage frame(int i)
    {
        BufferedImage image = new BufferedImage(60,68,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.scale(2,2);
        double beat = Math.sin(i*Math.PI/8);
        int sway = (int)Math.round(2*beat), lift = Math.abs(sway);
        Color ink = new Color(0x191729), gold = new Color(0xffc549);
        Color mint = new Color(0x52f7ce), pink = new Color(0xff557c);
        g.setColor(new Color(0,0,0,85));
        g.fillOval(7,29,16,3);
        for (int j=0;j<8;j++)
        {
            g.setColor(j%3==0 ? gold : j%3==1 ? mint : pink);
            g.fillRect((j%2==0 ? 1 : 25)+(i+j*3)%4,2+(i*2+j*7)%24,1,2);
        }
        g.translate(15+sway,23-lift);
        for (int side : new int[]{-1,1})
        {
            int kick = Math.max(0,-side*sway);
            int foot = side*(3+kick)-sway, bottom = 7+lift-2*kick;
            g.setColor(ink);
            g.setStroke(new BasicStroke(2));
            g.drawLine(side*3,2,foot,bottom);
            g.fillRoundRect(foot-2,bottom-1,5,3,2,2);
            g.setColor(gold);
            g.fillRect(foot-1,bottom,3,1);
            int hand = -5-side*sway*2;
            g.setColor(ink);
            g.drawLine(side*5,-1,side*10,hand);
            g.fillOval(side*10-2,hand-2,5,5);
            g.setColor(Color.WHITE);
            g.fillOval(side*10-1,hand-1,3,3);
        }
        g.setColor(ink);
        g.fillOval(-7,-9,15,14);
        g.fillRect(-3,-12,7,6);
        g.setColor(new Color(0xd3faff));
        g.fillOval(-6,-8,13,12);
        g.fillRect(-2,-11,5,6);
        g.setColor(new Color(0x008873));
        g.fillOval(-5,-6,11,9);
        g.setColor(mint);
        g.fillOval(-5,-6,11,7);
        g.setColor(ink);
        g.fillRect(-3,-4,2,2);
        g.fillRect(2,-4,2,2);
        g.fillRect(-1,-1,3,1);
        g.fillPolygon(new int[]{-5,0,6},new int[]{-10,-21,-10},3);
        g.setColor(pink);
        g.fillPolygon(new int[]{-4,0,5},new int[]{-11,-19,-11},3);
        g.setColor(gold);
        g.fillRect(-2,-15,5,2);
        g.fillOval(-1,-21,3,3);
        g.setColor(Color.WHITE);
        g.fillRect(-4,-6,2,1);
        g.dispose();
        return image;
    }
}
