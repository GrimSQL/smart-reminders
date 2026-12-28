package com.smartreminders;

import java.util.*;
import net.runelite.api.*;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.events.InteractingChanged;
import net.runelite.client.game.ItemManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static com.smartreminders.Rule.*;
import static com.smartreminders.Engine.*;

public class SmartRemindersTest
{
    final Catalogue cat = new Catalogue();
    final Client client = mock(Client.class);
    final Tracker t = new Tracker(client,mock(ItemManager.class),cat);
    Rule find(String title) { return cat.rules.stream().filter(r -> r.title.equals(title)).findFirst().orElseThrow(); }
    Alert poll(Rule r, Options o) { return t.engine.update(r,o,t.read(r,o),++t.tick); }
    void bit(int key, int value) { when(client.getVarbitValue(key)).thenReturn(value); }

    @Test public void cannonCannotHideDivineExpiry()
    {
        Rule r=find("Divine super combat potion");
        Options o=new Options(r);
        t.bag.weapon="abyssal whip";
        t.bag.add(r.title+"(4)",23685,1);
        assertNull(poll(r,o));
        t.signals.combat=t.tick;
        assertEquals("Not active",poll(r,o).detail);
        bit(r.bit,10);
        assertNull(poll(r,o));
        t.initial=false;
        when(client.getVarpValue(net.runelite.api.gameval.VarPlayerID.DROPCANNON)).thenReturn(4);
        t.signals.xp.put("RANGED",100);
        t.xp(Skill.RANGED,130);
        bit(r.bit,0);
        assertEquals("0s - Pot now",poll(r,o).detail);
        for(int i=0;i<60;i++)
        {
            t.signals.combat=t.tick;
            assertFalse(poll(r,o).notify);
        }
        t.bag.weapon="magic shortbow";
        assertNull(poll(r,o));
    }

    @Test public void carriedSuperCombatRequiresMatchingActivityAndMissingBoost()
    {
        Rule r=find("Super combat potion");
        Options o=new Options(r);
        assertTrue(o.enabled);
        o.combat=true;
        t.bag.weapon="abyssal whip";
        t.bag.add("Super combat potion(3)",12697,1);
        when(client.getRealSkillLevel(Skill.STRENGTH)).thenReturn(90);
        when(client.getBoostedSkillLevel(Skill.STRENGTH)).thenReturn(90);
        assertNull(poll(r,o));
        t.signals.combat=t.tick;
        assertEquals("Not boosted",poll(r,o).detail);
        when(client.getBoostedSkillLevel(Skill.STRENGTH)).thenReturn(101);
        assertNull(poll(r,o));
        when(client.getBoostedSkillLevel(Skill.STRENGTH)).thenReturn(90);
        assertTrue(poll(r,o).notify);
        t.bag.weapon="trident of the seas";
        assertNull(poll(r,o));
        t.bag=new Inventory();
        assertNull(poll(r,o));
    }

    @Test public void individualSoundsAndWarnings()
    {
        Rule a=find("Goading potion"), b=find("Divine super combat potion");
        Preferences prefs=new Preferences(null,new com.google.gson.Gson());
        Options before=prefs.copy(a);
        before.sound=true;
        before.file="goading.wav";
        before.warn=9;
        prefs.save(a,before);
        assertEquals(9,prefs.get(a).warn);
        assertEquals(5,prefs.get(b).warn);
        assertEquals("",prefs.get(b).file);
        assertFalse(prefs.get(b).sound);
        assertTrue(prefs.get(b).pulse);
    }

    @Test public void zeroWarningAndHiddenSecondsSurviveCustomisation()
    {
        Rule r=find("Divine super combat potion");
        Preferences prefs=new Preferences(null,new com.google.gson.Gson());
        Options o=prefs.copy(r);
        o.warn=0;
        prefs.save(r,o);
        Input in=new Input();
        in.present=true;
        in.value=8;
        in.seconds=5;
        assertNull(t.engine.update(r,prefs.get(r),in,1));
        in.value=0;
        assertEquals("Pot now",t.engine.update(r,prefs.get(r),in,9).detail);
        o.warn=5;
        o.countdown=false;
        in.value=8;
        assertEquals("Soon",t.engine.update(r,o,in,10).detail);
        in.value=0;
        assertEquals("Pot now",t.engine.update(r,o,in,18).detail);
        assertEquals(60,new Options(find("Cannon despawn")).warn);
        assertEquals(0,new Options(find("Super combat potion")).warn);
    }

    @Test public void fineCountdownAndEarlyWarning()
    {
        Rule r=find("Prayer regeneration potion");
        Options o=new Options(r);
        o.showActive=true;
        assertEquals(5,o.warn);
        t.bag.add(r.title+"(4)",30125,1);
        t.signals.combat=0;
        bit(r.bit,1);
        assertEquals("0:08",poll(r,o).detail);
        assertEquals("0:07",poll(r,o).detail);
        assertEquals("0:06",poll(r,o).detail);
        assertEquals("0:06",poll(r,o).detail);
        for (String seconds : List.of("5s","5s","4s","3s","3s","2s","2s","1s"))
        {
            Alert a = poll(r,o);
            assertEquals(seconds,a.detail);
            assertEquals(Cue.POTION,a.cue);
            assertEquals(t.tick == 5,a.notify);
        }
        bit(r.bit,0);
        Alert due = poll(r,o);
        assertEquals("0s - Pot now",due.detail);
        assertTrue(due.notify);
        Alert stillDue = poll(r,o);
        assertEquals("Pot now",stillDue.detail);
        assertEquals(Cue.EXPIRED,due.cue);
        assertEquals(due.startedAt,stillDue.startedAt);
        assertEquals(60,SmartRemindersOverlay.pulseAlpha(due,due.startedAt+450_000_000L));
        assertEquals(0,SmartRemindersOverlay.pulseAlpha(stillDue,due.startedAt+900_000_000L));
        o.pulse=false;
        assertEquals(0,SmartRemindersOverlay.pulseAlpha(due,due.startedAt+450_000_000L));
        assertFalse(stillDue.notify);
    }

    @Test public void specialAttackThreshold()
    {
        Rule r=find("Special attack");
        Options o=new Options(r);
        assertFalse(o.enabled);
        assertEquals(100,o.limit);
        o.enabled=true;
        o.limit=75;
        t.lastSpec=749;
        assertNull(poll(r,o));
        t.lastSpec=750;
        assertEquals("75%",poll(r,o).detail);
        t.lastSpec=1000;
        assertFalse(poll(r,o).notify);
        t.lastSpec=500;
        assertNull(poll(r,o));
        t.lastSpec=800;
        assertTrue(poll(r,o).notify);
    }

    @Test public void activeTimerDoesNotNotify()
    {
        Rule r=find("Saturated heart");
        Options o=new Options(r);
        o.showActive=true;
        t.signals.combat=0;
        t.bag.add("Saturated heart",27641,1);
        bit(r.bit,11);
        Alert a=poll(r,o);
        assertEquals("1:06",a.detail);
        assertFalse(a.notify);
        bit(r.bit,0);
        assertTrue(poll(r,o).notify);
    }

    @Test public void aetherRuneSubstitution()
    {
        t.bag.runes.put(30843,1);
        assertTrue(t.bag.canCast("Thrall"));
        assertTrue(t.bag.canCast("Mark of Darkness"));
        assertFalse(t.bag.canCast("Vengeance"));
    }

    @Test public void idleFilter()
    {
        Rule r=find("Prayer");
        Options o=new Options(r);
        o.idleHide=true;
        t.signals.active=0;
        assertTrue(t.read(r,o).allowed);
        t.tick=26;
        assertFalse(t.read(r,o).allowed);
        t.action("walk here","");
        assertTrue(t.read(r,o).allowed);
    }

    @Test public void independentDivineAfterCombo()
    {
        Rule r=find("Divine super attack potion");
        Options o=new Options(r);
        t.signals.combat=0;
        t.bag.add(r.item+"(4)",1,1);
        bit(r.bit,1);
        bit(VarbitID.DIVINECOMBAT_POTION_TIME,1);
        assertNull(poll(r,o));
        t.signals.uses.put(r.item,t.tick);
        bit(r.bit,15);
        assertNull(poll(r,o));
        t.tick+=5;
        bit(r.bit,10);
        assertNull(poll(r,o));
        bit(VarbitID.DIVINECOMBAT_POTION_TIME,0);
        bit(r.bit,0);
        assertNotNull(poll(r,o));
    }

    @Test public void overlappingGraphicsDoNotExtendAStun()
    {
        Actor p=mock(Actor.class);
        when(p.hasSpotAnim(net.runelite.api.gameval.SpotanimID.BIND_IMPACT)).thenReturn(true);
        t.signals.effects(p, 3);
        t.signals.effects(p, 5);
        assertEquals(6,t.signals.remaining("Bind",5));
    }

    @Test public void keysAndDefaults()
    {
        Set<String> keys = new HashSet<>();
        for (Rule r : cat.rules)
        {
            assertTrue(r.id,keys.add(r.id));
            Options o = new Options(r);
            assertTrue(o.limit >= 0 && o.limit <= r.max);
            if (r.group.equals("Random events")) assertFalse(o.enabled);
        }
        assertEquals(25,new HashSet<>(cat.random.values()).size());
        assertEquals(33,cat.random.size());
        assertEquals(500,new Options(find("Amulet of blood fury")).limit);
        assertEquals(30000,find("Amulet of blood fury").max);
    }

    @Test public void onlyOwnRandom() throws Exception
    {
        SmartRemindersPlugin p = new SmartRemindersPlugin();
        p.client=client;
        p.tracker=t;
        NPC npc = mock(NPC.class);
        Player player = mock(Player.class);
        when(client.getLocalPlayer()).thenReturn(player);
        when(npc.getId()).thenReturn(net.runelite.api.gameval.NpcID.MACRO_GENI);
        p.onInteractingChanged(new InteractingChanged(npc,mock(Player.class)));
        assertTrue(t.visitors.isEmpty());
        when(player.getInteracting()).thenReturn(npc);
        p.onInteractingChanged(new InteractingChanged(npc,player));
        assertTrue(t.visitors.isEmpty());
        when(player.getInteracting()).thenReturn(null);
        p.onInteractingChanged(new InteractingChanged(npc,player));
        assertEquals(1,t.visitors.size());
        p.onNpcDespawned(new net.runelite.api.events.NpcDespawned(npc));
        assertTrue(t.visitors.isEmpty());
    }

    @Test public void staleMelee()
    {
        Rule r=find("Divine super combat potion");
        Options o=new Options(r);
        t.bag.add(r.title+"(3)",23688,1);
        t.bag.weapon="abyssal whip";
        t.signals.combat=0;
        bit(r.bit,12);
        assertNull(poll(r,o));
        bit(r.bit,0);
        assertEquals(r.title,poll(r,o).text);
        t.bag.weapon="tumeken's shadow";
        assertNull(poll(r,o));
        t.bag = new Inventory();
        assertNull(poll(r,o));
        t.bag.weapon="abyssal whip";
        t.bag.add(r.title+"(4)",23685,1);
        assertEquals("Not active",poll(r,o).detail);
    }

    @Test public void divineComboDoesNotArmChild()
    {
        Rule r=find("Divine super attack potion");
        Options o=new Options(r);
        t.signals.combat=0;
        t.bag.add(r.item+"(4)",1,1);
        bit(r.bit,1);
        bit(VarbitID.DIVINECOMBAT_POTION_TIME,1);
        assertNull(poll(r,o));
        bit(r.bit,0);
        bit(VarbitID.DIVINECOMBAT_POTION_TIME,0);
        assertNull(poll(r,o));
    }

    @Test public void prayerAndGoadingSeparate()
    {
        Rule p=find("Prayer regeneration potion"),g=find("Goading potion");
        t.bag.add(p.item+"(1)",1,1);
        t.bag.add(g.item+"(4)",2,1);
        t.signals.combat=0;
        bit(p.bit,2);
        bit(g.bit,1);
        Options po=new Options(p),go=new Options(g);
        assertNull(poll(p,po));
        assertEquals("4s",poll(g,go).detail);
        bit(g.bit,0);
        assertTrue(poll(g,go).notify);
        assertFalse(poll(g,go).notify);
        assertNull(poll(p,po));
        bit(p.bit,0);
        assertTrue(poll(p,po).notify);
        t.area=Area.TOA;
        assertNull(poll(g,go));
    }

    @Test public void raids()
    {
        assertEquals(Area.TOA,Tracker.area(14160,false));
        assertEquals(Area.TOA,Tracker.area(15696,false));
        assertEquals(Area.COX,Tracker.area(100,true));
        assertEquals(Area.NMZ,Tracker.area(9033,false));
        assertEquals(Area.OUTSIDE,Tracker.area(1234,false));
        Rule r=find("Smelling salts");
        Options o=new Options(r);
        t.area=Area.TOA;
        t.bag.add("Smelling salts (2)",27343,1);
        bit(r.bit,2);
        assertNull(poll(r,o));
        bit(r.bit,0);
        assertNotNull(poll(r,o));
        t.area=Area.OUTSIDE;
        assertNull(poll(r,o));
        t.area=Area.TOA;
        assertNull(poll(r,o));
    }

    @Test public void thievingTimeout()
    {
        Rule r=find("Shadow veil");
        Options o=new Options(r);
        bit(VarbitID.SPELLBOOK,3);
        t.signals.theft=0;
        bit(r.bit,1);
        assertNull(poll(r,o));
        bit(r.bit,0);
        assertNotNull(poll(r,o));
        t.tick=51;
        assertNull(poll(r,o));
        t.signals.theft=51;
        assertNotNull(poll(r,o));
        bit(VarbitID.SPELLBOOK,2);
        assertNull(poll(r,o));
    }

    @Test public void earlyExpiryAndRepeat()
    {
        Rule r=find("Goading potion");
        Options o=new Options(r);
        o.warn=5; o.repeat=3; o.duration=7;
        t.signals.combat=0;
        t.bag.add("Goading potion(1)",30146,1);
        bit(r.bit,1);
        assertEquals("4s",poll(r,o).detail);
        assertFalse(poll(r,o).notify);
        bit(r.bit,0);
        assertTrue(poll(r,o).notify);
        t.tick+=4;
        assertTrue(poll(r,o).notify);
        t.tick+=8;
        assertNull(poll(r,o));
    }

    @Test public void lastDoseIsFinite()
    {
        Rule r=find("Prayer regeneration potion");
        Options o=new Options(r);
        o.lastDose=true;
        t.signals.last.add(r.item);
        t.signals.combat=0;
        bit(r.bit,2);
        assertNull(poll(r,o));
        bit(r.bit,0);
        assertEquals("0s - Last dose",poll(r,o).detail);
        t.tick+=12;
        assertNull(poll(r,o));
    }

    @Test public void chargeCheck()
    {
        Rule r=find("Amulet of blood fury");
        Options o=new Options(r);
        o.enabled=true;
        t.bag.add(r.item,24780,1);
        assertNull(poll(r,o));
        t.signals.message("Your Amulet of blood fury will work for 9,016 more hits.",1,99,t.bag,cat.rules);
        assertNull(poll(r,o));
        t.signals.message("Your Amulet of blood fury can perform 500 more hits.",2,99,t.bag,cat.rules);
        assertEquals("Seen 500",poll(r,o).detail);
        t.signals.message("Darts: Rune dart x 7,050. Scales: 31 (0.2%).",3,99,t.bag,cat.rules);
        assertEquals(7050,(int)t.signals.charges.get("blowpipe darts"));
        assertEquals(31,(int)t.signals.charges.get("toxic blowpipe"));
    }

    @Test public void dosesAndPlus()
    {
        assertEquals("anti-venom+",Inventory.base("Anti-venom+(2)"));
        assertEquals("overload (+)",Inventory.base("Overload (+)(4)"));
        t.bag.add("Prayer potion(1)",1,1);
        t.bag.add("Prayer potion(4)",2,1);
        assertEquals(5,(int)t.bag.amounts.get("prayer potion"));
    }

    @Test public void settingsAreIndependent()
    {
        Preferences p=new Preferences(null,new com.google.gson.Gson());
        Rule r=find("Genie");
        Options o=p.copy(r);
        o.enabled=true; o.file="genie.wav"; o.volume=32;
        p.save(r,o);
        assertTrue(p.get(r).enabled);
        assertEquals("genie.wav",p.get(r).file);
        assertFalse(p.get(find("Maze")).enabled);
        assertEquals(30000,p.decode(find("Amulet of blood fury"),"{\"style\":\"DEFAULT\",\"message\":\"\",\"file\":\"\",\"limit\":99999}").limit);
        assertFalse(p.decode(r,"invalid").enabled);
    }

    @Test public void soundFiles()
    {
        assertTrue(AudioQueue.safe("Prayer (low).wav"));
        assertFalse(AudioQueue.safe("../outside.wav"));
        assertFalse(AudioQueue.safe("C:\\bad.wav"));
        assertFalse(AudioQueue.safe("url.mp3"));
    }

    @Test public void partialCannonCoverage()
    {
        assertTrue(Overlap.cannon(true,false,5).contains("Keep it"));
        assertTrue(Overlap.cannon(false,true,5).contains("Keep it"));
        assertTrue(Overlap.cannon(true,true,5).contains("infobox"));
    }

    @Test public void markAndStaff()
    {
        t.bag.weapon="purging staff";
        t.signals.message("You have placed a Mark of Darkness upon yourself.",1,99,t.bag,cat.rules);
        assertEquals(1485,t.signals.remaining("Mark of Darkness",1));
        assertEquals(10,t.signals.remaining("Mark cooldown",1));
    }

    @Test public void allRulesCanBeSampled()
    {
        for (Rule r : cat.rules)
        {
            t.area = r.area;
            if (r.book >= 0) bit(VarbitID.SPELLBOOK,r.book);
            Options o=new Options(r);
            o.enabled=true;
            Input in=t.read(r,o);
            if (r.type!=Type.CHARGES) assertNotEquals(r.title,UNKNOWN,in.value);
        }
    }
}
