package com.smartreminders;

import java.awt.*;
import java.awt.image.BufferedImage;
import net.runelite.api.Player;
import net.runelite.client.ui.overlay.*;
import static com.smartreminders.Rule.*;

final class PotionParty extends Overlay
{
    private final SmartRemindersPlugin plugin;
    private static final class Dance
    {
        static final BufferedImage[] FRAMES = new BufferedImage[48];
        static
        {
            BufferedImage pete = net.runelite.client.util.ImageUtil.loadImageResource(PotionParty.class,"party-pete.png");
            for (int i=0;i<FRAMES.length;i++) FRAMES[i] = pose(pete,i);
        }
    }

    static BufferedImage frame(int i) { return Dance.FRAMES[Math.floorMod(i,48)]; }

    // Joint pivots and silhouettes in the supplied 360 x 980 portrait.
    private static void part(Graphics2D parent,BufferedImage pete,int... xy)
    {
        Graphics2D g = (Graphics2D)parent.create();
        Polygon shape = new Polygon();
        for (int i=0;i<xy.length;i+=2) shape.addPoint(xy[i],xy[i+1]);
        g.clip(shape);
        g.drawImage(pete,0,0,360,980,null);
        g.dispose();
    }

    private static void leg(Graphics2D g,BufferedImage p,boolean left,double thigh,double shin)
    {
        Graphics2D l = (Graphics2D)g.create();
        l.rotate(Math.toRadians(thigh),left?145:225,480);
        if (left) part(l,p,94,447,180,452,187,533,170,694,55,681);
        else part(l,p,165,449,280,452,315,686,211,691,188,532);
        l.rotate(Math.toRadians(shin-thigh),left?119:261,664);
        if (left) part(l,p,0,630,166,632,182,980,0,980);
        else part(l,p,207,634,360,635,360,950,237,951);
        l.dispose();
    }

    private static BufferedImage pose(BufferedImage p,int i)
    {
        BufferedImage result = new BufferedImage(88,108,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double beat = Math.sin(i*Math.PI/6), kick = Math.max(0,beat), step = Math.max(0,-beat);
        double disco = (1+Math.tanh(4*Math.sin((i+2)*Math.PI/24)))/2;
        g.setColor(new Color(0,0,0,80));
        g.fillOval(20,99,47,6);
        g.translate(43+beat*2,102);
        g.scale(.092,.092);
        g.translate(-180,-967+24*Math.abs(beat));
        leg(g,p,false,-10-29*step,-2+13*step);
        leg(g,p,true,13+45*kick,1-12*kick);
        g.rotate(Math.toRadians(beat*5-3),180,457);
        part(g,p,110,0,260,0,269,223,256,316,300,457,264,509,109,500,104,415,124,340,99,283,93,191,126,185);
        Graphics2D arm = (Graphics2D)g.create();
        arm.rotate(Math.toRadians(18+9*beat),85,235);
        part(arm,p,25,188,104,187,101,288,118,334,75,360,9,296);
        arm.rotate(Math.toRadians(-109+18*beat),81,318);
        part(arm,p,0,332,70,299,117,322,87,491,0,493);
        arm.dispose();
        g.rotate(Math.toRadians(-22-46*disco-10*beat),278,248);
        part(g,p,249,199,360,201,360,369,275,359,250,310);
        g.rotate(Math.toRadians(-88+10*beat),313,351);
        part(g,p,274,330,359,360,360,545,280,552,276,409,293,370);
        g.dispose();
        return result;
    }

    PotionParty(SmartRemindersPlugin plugin)
    {
        super(plugin);
        this.plugin = plugin;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);
    }

    static int side(PartySide side,int x,int right,int width)
    {
        if (side == PartySide.Left) return -1;
        if (side == PartySide.Right) return 1;
        return x+18+width < right ? 1 : -1;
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
        Options options = plugin.prefs.get(GLOBAL);
        int right = plugin.client.getViewportXOffset() + plugin.client.getViewportWidth();
        int width = 88*options.partySize/100, height = 108*options.partySize/100;
        int side = side(options.partySide,x,right,width);
        BufferedImage image = frame((int)((System.nanoTime()/70000000L)%48));
        graphics.drawImage(image,x+side*(18+width/2)-width/2,y-102*options.partySize/100,width,height,null);
        return null;
    }
}
