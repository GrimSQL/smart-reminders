package com.smartreminders;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.Skill;
import net.runelite.api.gameval.VarPlayerID;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static com.smartreminders.Engine.*;
import static com.smartreminders.Rule.*;

public class PlaytestTest
{
    final Catalogue catalogue = new Catalogue();
    final Client client = mock(Client.class);
    final Tracker t = new Tracker(client,null,catalogue);

    Rule rule(String title)
    {
        return catalogue.rules.stream().filter(r -> r.title.equals(title)).findFirst().orElseThrow();
    }

    Alert sample(Rule r,Options o)
    {
        return t.engine.update(r,o,t.read(r,o),++t.tick);
    }

    @Test public void mageAlertsStayUntilUsedOrDismissed()
    {
        t.bag.weapon="ancient staff";
        t.bag.add("Prayer regen. potion(3)",30128,1);
        for (String name : List.of("Prayer regeneration potion","Imbued heart","Saturated heart"))
        {
            Rule r=rule(name);
            if (r.heart()) t.bag.add(name,name.startsWith("Imbued")?20724:27641,1);
            Options o=new Options(r);
            assertFalse(o.previous);
            t.signals.combat=t.tick;
            Alert first=sample(r,o);
            assertNotNull(name,first);
            assertTrue(first.notify);
            t.tick+=150;
            t.signals.combat=t.tick;
            Alert still=sample(r,o);
            assertNotNull(still);
            assertFalse(still.notify);
            t.engine.dismiss(still);
            assertNull(sample(r,o));
            when(client.getVarbitValue(r.bit)).thenReturn(10,0);
            assertNull(sample(r,o));
            assertTrue(sample(r,o).notify);
        }
        for (Rule r : catalogue.rules) assertEquals(r.title,0,new Options(r).duration);
    }

    @Test public void heartAndPrayerReadouts()
    {
        HeartTimer timer = new HeartTimer(new SmartRemindersPlugin(),new BufferedImage(1,1,2),20724,"Imbued heart");
        timer.seconds=366;
        assertEquals("6:06",timer.getText());
        timer.seconds=9;
        assertEquals("0:09",timer.getText());
        when(client.getVarbitValue(net.runelite.api.Prayer.PROTECT_FROM_MELEE.getVarbit())).thenReturn(1);
        assertEquals(12,PrayerEstimate.drain(client));
        assertEquals("12 pp / ~36s",PrayerEstimate.detail(12,0,12,0,99));
        assertEquals("12 pp / ~54s",PrayerEstimate.detail(12,15,12,0,99));
        assertEquals("12 pp / ~42s",PrayerEstimate.detail(12,0,12,2,99));
        assertEquals("12 pp / No drain",PrayerEstimate.detail(12,0,0,0,99));
        assertEquals("0 pp / 0s",PrayerEstimate.detail(0,0,0,0,99));
    }

    @Test public void partyAndFlashOverrides()
    {
        Preferences prefs=new Preferences(null,new com.google.gson.Gson());
        Rule r=rule("Divine super combat potion");
        Options local=prefs.copy(r);
        local.partyChoice=PartyChoice.Off;
        prefs.save(r,local);
        Options g=prefs.copy(GLOBAL);
        g.potionParty=true;
        g.partySize=175;
        g.partySide=PartySide.Left;
        g.flashByType=true;
        prefs.save(GLOBAL,g);
        assertFalse(prefs.get(r).danceEnabled());
        assertTrue(prefs.get(rule("Magic potion")).danceEnabled());
        assertEquals(175,prefs.get(r).partySize);
        assertEquals(-1,PotionParty.side(prefs.get(r).partySide,500,900,88));
        assertEquals(1,PotionParty.side(PartySide.Right,890,900,88));
        assertEquals(-1,PotionParty.side(PartySide.Auto,890,900,88));
        assertEquals(g.combatRgb,ScreenFlash.colour(r,prefs.get(r),0));
        assertEquals(g.prayerRgb,ScreenFlash.colour(rule("Prayer regeneration potion"),g,0));
        assertEquals(g.hpRgb,ScreenFlash.colour(rule("Hitpoints"),g,0));
        local=prefs.copy(r);
        local.flash=true;
        local.flashRgb=0x123456;
        local.partyChoice=PartyChoice.On;
        prefs.save(r,local);
        prefs.reset(GLOBAL);
        assertTrue(prefs.get(r).danceEnabled());
        assertEquals(0x123456,ScreenFlash.colour(r,prefs.get(r),0));
    }

    @Test public void actualPrayerDrainOnly()
    {
        Rule r = rule("Prayer depleted");
        Options o = new Options(r);
        assertNull(sample(r,o));
        t.signals.message("You deactivate your prayers.",t.tick,90,t.bag,catalogue.rules);
        assertNull(sample(r,o));
        t.signals.message("You have run out of prayer points, you can recharge them at an altar.",t.tick,90,t.bag,catalogue.rules);
        assertTrue(sample(r,o).notify);
        assertFalse(sample(r,o).notify);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(25);
        assertNull(sample(r,o));
    }

    @Test public void cannonCountAndSeparateEmptyPhase()
    {
        Rule low=rule("Cannon low"), empty=rule("Cannon empty");
        Options warning=new Options(low), reload=new Options(empty);
        assertEquals(5,warning.limit);
        when(client.getVarpValue(VarPlayerID.DROPCANNON)).thenReturn(4);
        when(client.getVarpValue(VarPlayerID.ROCKTHROWER)).thenReturn(5);
        Alert a=sample(low,warning);
        assertEquals("5 left",a.detail);
        assertEquals(Engine.Cue.LOW_AMMO,a.cue);
        assertEquals(2,a.icon);
        t.engine.dismiss(a);
        assertNull(sample(low,warning));
        when(client.getVarpValue(VarPlayerID.ROCKTHROWER)).thenReturn(0);
        assertNull(sample(low,warning));
        assertEquals("0 left",sample(empty,reload).detail);
        when(client.getVarpValue(VarPlayerID.ROCKTHROWER)).thenReturn(30);
        assertNull(sample(empty,reload));
        assertNull(sample(low,warning));
        warning.limit=8;
        when(client.getVarpValue(VarPlayerID.ROCKTHROWER)).thenReturn(7);
        assertEquals("7 left",sample(low,warning).detail);
    }

    @Test public void earlyCriticalDoesNotSuppressEmpty()
    {
        Rule r = rule("Cannon empty");
        Options o = new Options(r);
        o.limit=2;
        when(client.getVarpValue(VarPlayerID.DROPCANNON)).thenReturn(4);
        when(client.getVarpValue(VarPlayerID.ROCKTHROWER)).thenReturn(2,1,0);
        Alert warning = sample(r,o);
        assertEquals("Cannon critical",warning.text);
        assertEquals("2 left",warning.detail);
        assertEquals(Engine.Cue.LOW_AMMO,warning.cue);
        t.engine.dismiss(warning);
        assertNull(sample(r,o));
        Alert empty = sample(r,o);
        assertEquals("Cannon empty",empty.text);
        assertEquals("0 left",empty.detail);
        assertEquals(Engine.Cue.EMPTY,empty.cue);
        assertTrue(empty.notify);
    }

    @Test public void potionThresholds()
    {
        Rule r=rule("Ranging potion");
        Options o=new Options(r);
        assertTrue(o.enabled && o.percentage);
        assertEquals(70,o.limit);
        t.signals.combat=0;
        t.bag.weapon="magic shortbow";
        t.bag.add("Ranging potion(3)",169,1);
        when(client.getRealSkillLevel(Skill.RANGED)).thenReturn(98);
        when(client.getBoostedSkillLevel(Skill.RANGED)).thenReturn(111,108,107);
        assertNull(sample(r,o));
        assertNull(sample(r,o));
        assertEquals("70%",sample(r,o).detail);
        assertTrue(rule("Divine ranging potion").enabled);
        assertTrue(new Options(rule("Magic potion")).percentage);
        assertEquals(70,new Options(rule("Magic potion")).limit);
        assertTrue(rule("Prayer").enabled);
        for (Rule item : catalogue.rules)
        {
            assertFalse(new Options(item).flash);
            if ("Potions".equals(RulePicker.group(item))) assertTrue(item.title,item.enabled);
        }
    }

    @Test public void clickOnlyDismissesCurrentOccurrence()
    {
        Rule r=rule("Divine super combat potion");
        Options o=new Options(r);
        o.repeat=1;
        t.bag.add(r.title+"(4)",23685,1);
        t.bag.weapon="abyssal whip";
        t.signals.combat=0;
        Alert a=sample(r,o);
        SmartRemindersPlugin plugin=new SmartRemindersPlugin();
        plugin.prefs=new Preferences(null,new com.google.gson.Gson());
        plugin.visible=List.of(a);
        SmartRemindersOverlay overlay=new SmartRemindersOverlay(plugin,id -> null);
        Graphics2D g=new BufferedImage(330,120,BufferedImage.TYPE_INT_RGB).createGraphics();
        overlay.render(g);
        g.dispose();
        overlay.getBounds().setLocation(100,100);
        Canvas source=new Canvas();
        assertFalse(overlay.clicks.mousePressed(new MouseEvent(source,501,0,0,20,20,1,false,1)).isConsumed());
        assertFalse(overlay.clicks.mousePressed(new MouseEvent(source,501,0,MouseEvent.ALT_DOWN_MASK,120,120,1,false,1)).isConsumed());
        assertTrue(overlay.clicks.mousePressed(new MouseEvent(source,501,0,0,120,120,1,false,1)).isConsumed());
        t.engine.dismiss(plugin.dismissed.remove());
        t.tick+=3;
        assertNull(sample(r,o));
        when(client.getVarbitValue(r.bit)).thenReturn(10,0);
        assertNull(sample(r,o));
        assertTrue(sample(r,o).notify);
    }

    @Test public void globalFlashAndOverrides()
    {
        SmartRemindersConfig config=new SmartRemindersConfig(){};
        Options o=new Options(rule("Prayer"));
        assertNull(ScreenFlash.create(o,config,0));
        SmartRemindersConfig global=new SmartRemindersConfig(){ public boolean flashAll(){return true;} };
        assertNotNull(ScreenFlash.create(o,global,0));
        o.suppressFlash=true;
        assertNull(ScreenFlash.create(o,global,0));
        o.flash=true;
        o.flashRgb=0xabcdef;
        for (SmartRemindersConfig.FlashStyle style:SmartRemindersConfig.FlashStyle.values())
        {
            o.flashStyle=style;
            ScreenFlash flash=ScreenFlash.create(o,config,0);
            BufferedImage img=new BufferedImage(80,80,BufferedImage.TYPE_INT_ARGB);
            Graphics2D g=img.createGraphics();
            flash.paint(g,80,80,450000000L);
            g.dispose();
            assertTrue((img.getRGB(0,0)>>>24)>0);
            assertEquals(style==SmartRemindersConfig.FlashStyle.BORDER,img.getRGB(40,40)==0);
            assertFalse(flash.active(900000000L));
        }
    }
}
