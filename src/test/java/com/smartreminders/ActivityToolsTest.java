package com.smartreminders;

import com.google.gson.Gson;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.client.config.ConfigManager;
import org.junit.Test;
import static com.smartreminders.ActivityProfiles.Mode;
import static com.smartreminders.Engine.*;
import static com.smartreminders.ReminderSession.Snooze;
import static com.smartreminders.Rule.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ActivityToolsTest
{
    private final Catalogue catalogue = new Catalogue();
    private final Tracker tracker = new Tracker(null,null,catalogue);
    private final ActivityProfiles profiles = new ActivityProfiles(null,new Gson());
    private final ReminderSession session = new ReminderSession();
    private final Preferences prefs = new Preferences(null,new Gson());
    private final Rule divine = rule("Divine magic potion",Type.TIMER);
    private final Rule magic = rule("Magic potion",Type.BOOST);
    private final Rule prayer = rule("Prayer",Type.LOW);

    private Rule rule(String title,Type type)
    {
        return catalogue.rules.stream().filter(r -> r.type == type && r.title.equals(title))
            .findFirst().orElseThrow();
    }

    private void begin(int tick)
    {
        tracker.tick = tick;
        session.begin(tracker,profiles);
    }

    private String filter(Rule rule,Input input)
    {
        return session.filter(rule,prefs.get(rule),input,profiles.data);
    }

    @Test public void passiveDismissalDoesNotSilenceWarningOrExpiry()
    {
        Options o = new Options(divine);
        o.showActive = true;
        o.warn = 10;
        Input in = new Input();
        in.present = true;
        in.value = 105;
        in.seconds = 63;
        Engine engine = tracker.engine;
        Alert timer = engine.update(divine,o,in,1);
        assertTrue(timer.passive);
        assertFalse(timer.notify);
        assertEquals("1:03",timer.detail);
        engine.dismiss(timer);
        assertNull(engine.update(divine,o,in,2));
        in.seconds = 10;
        Alert early = engine.update(divine,o,in,90);
        assertFalse(early.passive);
        assertTrue(early.notify);
        assertEquals("10s",early.detail);
        engine.dismiss(early);
        assertNull(engine.update(divine,o,in,91));
        in.value = in.seconds = 0;
        Alert expired = engine.update(divine,o,in,106);
        assertTrue(expired.notify);
        assertEquals("0s - Pot now",expired.detail);
        in.value = 500;
        in.seconds = 300;
        assertTrue(engine.update(divine,o,in,107).passive);
    }

    @Test public void historyTracksTransitionsWithoutRepeatingEveryTick()
    {
        profiles.data.history = true;
        begin(1);
        Options o = new Options(divine);
        o.showActive = true;
        Input in = new Input();
        in.present = true;
        in.value = 0;
        for (int tick = 1; tick <= 3; tick++)
            session.observe(divine,o,in,tracker.engine.update(divine,o,in,tick),tracker);
        assertEquals(0,session.rank(divine));
        in.value = 500;
        in.seconds = 300;
        session.observe(divine,o,in,tracker.engine.update(divine,o,in,4),tracker);
        session.observe(divine,o,in,null,tracker);
        String[] events = session.history().split("\n");
        assertEquals(2,events.length);
        assertTrue(events[0].endsWith(" ended"));
        assertTrue(events[1].endsWith(" due"));
        for (int i=0;i<55;i++) session.record("event " + i);
        assertEquals(50,session.history().lines().count());
        assertTrue(session.history().endsWith("event 5"));
        profiles.data.history = false;
        begin(5);
        session.record("private");
        assertTrue(session.history().isEmpty());
    }

    @Test public void snoozesEndOnTheChosenTickOrEventAndStayLocalToTheRule()
    {
        Input in = new Input();
        begin(100);
        session.snooze(magic,Snooze.Seconds30);
        assertTrue(filter(divine,in).isEmpty());
        begin(149);
        assertTrue(filter(magic,in).contains("1s"));
        begin(150);
        assertTrue(filter(magic,in).isEmpty());
        tracker.signals.combat = 150;
        session.snooze(magic,Snooze.CombatEnd);
        session.snooze(divine,Snooze.Bank);
        session.snooze(prayer,Snooze.Logout);
        begin(175);
        assertFalse(filter(magic,in).isEmpty());
        assertFalse(filter(divine,in).isEmpty());
        tracker.banking = true;
        begin(176);
        assertTrue(filter(magic,in).isEmpty());
        assertTrue(filter(divine,in).isEmpty());
        assertFalse(filter(prayer,in).isEmpty());
        session.snooze(magic,Snooze.Minutes10);
        session.snooze(magic,Snooze.Resume);
        assertTrue(filter(magic,in).isEmpty());
        session.reset();
        assertTrue(filter(prayer,in).isEmpty());
    }

    @Test public void bankChecklistOnlyReportsMissingItemsOnExit()
    {
        profiles.data.history = true;
        profiles.data.checklist.put(Mode.Standard,Set.of(magic.item,divine.item));
        begin(1);
        assertTrue(session.missing.isEmpty());
        tracker.banking = true;
        begin(2);
        tracker.bag.ids.put(magic.item,1);
        tracker.banking = false;
        begin(3);
        begin(4);
        assertEquals(divine.item,session.missing);
        assertEquals(1,session.history().lines().count());
        tracker.banking = true;
        begin(5);
        assertTrue(session.missing.isEmpty());
        tracker.bag.ids.put(divine.item,2);
        tracker.banking = false;
        begin(6);
        assertTrue(session.missing.isEmpty());
    }

    @Test public void profileRoundTripPreservesExplicitOverridesAndChecklist()
    {
        profiles.change(d -> {
            d.mode = Mode.Custom;
            d.changes.put(Mode.Custom,Map.of(magic.id,true,prayer.id,false));
            d.favourites.add(magic.id);
            d.checklist.put(Mode.Custom,Set.of(magic.item));
        });
        ConfigManager config = mock(ConfigManager.class);
        ActivityProfiles copy = new ActivityProfiles(config,new Gson());
        assertTrue(copy.replace(profiles.export(),catalogue.rules,true));
        verify(config).setConfiguration(Preferences.GROUP,"activityProfiles",copy.export());
        assertEquals(Mode.Custom,copy.active);
        assertEquals(Set.of(magic.id),copy.data.favourites);
        assertEquals(Set.of(magic.item),copy.data.checklist.get(Mode.Custom));
        Options disabled = new Options(magic);
        disabled.enabled = false;
        assertTrue(copy.enabled(magic,disabled));
        assertFalse(copy.enabled(prayer,prefs.get(prayer)));
        assertFalse(copy.enabled(divine,prefs.get(divine)));
    }

    @Test public void invalidImportsNeverReplaceOrPersistTheCurrentProfile()
    {
        ConfigManager config = mock(ConfigManager.class);
        ActivityProfiles copy = new ActivityProfiles(config,new Gson());
        profiles.change(d -> d.mode = Mode.AFK);
        assertTrue(copy.replace(profiles.export(),catalogue.rules,false));
        String before = copy.export();
        for (String raw : List.of("{}", "{\"format\":", "{\"format\":null}", "{\"nested\":{\"format\":1}}",
            "{\"format\":2}", "{\"format\":1,\"mode\":\"Unknown\"}",
            "{\"format\":1,\"favourites\":[\"unknown\"]}",
            "{\"format\":1,\"changes\":{\"Magic\":{\"unknown\":true}}}",
            "{\"format\":1,\"changes\":{\"Magic\":{\"" + magic.id + "\":null}}}",
            "{\"format\":1,\"checklist\":{\"Magic\":[\"unknown\"]}}",
            "{\"format\":1}" + " ".repeat(200000)))
        {
            assertFalse(raw.substring(0,Math.min(100,raw.length())),copy.replace(raw,catalogue.rules,true));
            assertEquals(before,copy.export());
            assertEquals(Mode.AFK,copy.active);
        }
        verifyNoInteractions(config);
    }

    @Test public void autoUsesAreaThenBankedProfileThenRecentActivity()
    {
        profiles.change(d -> d.mode = Mode.Auto);
        tracker.tick = 100;
        tracker.signals.combat = tracker.signals.styleAt = 75;
        tracker.signals.style = Activity.MAGIC;
        profiles.detect(tracker);
        assertEquals(Mode.Magic,profiles.active);
        assertTrue(profiles.enabled(divine,prefs.get(divine)));
        Rule ranged = rule("Divine ranging potion",Type.TIMER);
        assertFalse(profiles.enabled(ranged,prefs.get(ranged)));
        tracker.banking = true;
        tracker.tick++;
        profiles.detect(tracker);
        assertEquals(Mode.Magic,profiles.active);
        tracker.area = Area.TOA;
        profiles.detect(tracker);
        assertEquals(Mode.ToA,profiles.active);
        Rule raid = rule("Liquid adrenaline",Type.TIMER);
        Options off = new Options(raid);
        off.enabled = false;
        assertTrue(profiles.enabled(raid,off));
        tracker.area = Area.OUTSIDE;
        tracker.banking = false;
        tracker.signals.theft = 51;
        profiles.detect(tracker);
        assertEquals(Mode.Skilling,profiles.active);
        assertFalse(profiles.enabled(divine,prefs.get(divine)));
        tracker.tick++;
        profiles.detect(tracker);
        assertEquals(Mode.Standard,profiles.active);
    }

    @Test public void settingsBundleReplacesStaleOverridesOnlyAfterFullValidation()
    {
        List<Rule> rules = List.of(magic,prayer);
        Options global = prefs.copy(GLOBAL);
        global.priority = 4;
        prefs.save(GLOBAL,global);
        Options local = prefs.copy(magic);
        local.preference = 6;
        prefs.save(magic,local);
        profiles.change(d -> d.mode = Mode.Magic);
        String bundle = prefs.exportSettings(profiles,rules);

        Preferences target = new Preferences(null,new Gson());
        ActivityProfiles modes = new ActivityProfiles(null,new Gson());
        Options old = target.copy(prayer);
        old.sound = true;
        target.save(prayer,old);
        String original = target.exportSettings(modes,rules);
        for (String invalid : List.of(
            bundle.replace("\"priority\":4","\"enabled\":true"),
            bundle.replace("\"preference\":6","\"preference\":10"),
            bundle.replace("\"preference\":6","\"file\":\"../bad.wav\""),
            bundle.replace(magic.id,"unrecognised_rule"),
            bundle.replace("\"format\":1","\"format\":2")))
        {
            assertNotEquals(bundle,invalid);
            assertFalse(target.importSettings(invalid,modes,rules));
            assertEquals(original,target.exportSettings(modes,rules));
        }
        assertTrue(target.importSettings(bundle,modes,rules));
        assertEquals(Mode.Magic,modes.active);
        assertEquals(6,target.get(magic).preference);
        assertEquals(4,target.get(prayer).priority);
        assertTrue(target.changed(prayer).isEmpty());
        assertFalse(target.get(prayer).sound);
    }

    @Test public void preferredPotionFallsBackAndActiveBoostSuppressesItsAlternatives()
    {
        profiles.data.prioritise = true;
        Options higher = prefs.copy(divine);
        higher.preference = 5;
        prefs.save(divine,higher);
        Input normal = new Input(), preferred = new Input();
        normal.present = true;
        preferred.value = 0;
        for (int tick = 1;tick <= 3;tick++)
        {
            begin(tick);
            preferred.present = tick == 2;
            preferred.value = tick == 3 ? 100 : 0;
            session.consider(magic,prefs.get(magic),normal,profiles.data,prefs);
            session.consider(divine,prefs.get(divine),preferred,profiles.data,prefs);
            if (tick == 1) assertTrue(filter(magic,normal).isEmpty());
            if (tick == 2) assertTrue(filter(magic,normal).contains(divine.title));
            if (tick == 3) assertTrue(filter(magic,normal).contains("active"));
            assertTrue(filter(divine,preferred).isEmpty());
            assertTrue(filter(rule("Magic potion",Type.STOCK),normal).isEmpty());
        }
    }

    @Test public void removingOneOverrideRestoresLiveInheritanceAndQuietModeUsesEffectivePriority()
    {
        profiles.data.quiet = true;
        Options global = prefs.copy(GLOBAL);
        global.priority = 4;
        prefs.save(GLOBAL,global);
        assertEquals("Global",prefs.source(prayer,"priority"));
        assertTrue(filter(prayer,new Input()).isEmpty());
        Options custom = prefs.copy(prayer);
        custom.priority = 3;
        custom.sound = true;
        prefs.save(prayer,custom);
        assertEquals("Custom",prefs.source(prayer,"priority"));
        assertFalse(filter(prayer,new Input()).isEmpty());
        prefs.inherit(prayer,"priority");
        assertEquals(Set.of("sound"),prefs.changed(prayer));
        global.priority = 5;
        prefs.save(GLOBAL,global);
        assertEquals(5,prefs.get(prayer).priority);
        assertTrue(prefs.get(prayer).sound);
        assertTrue(filter(prayer,new Input()).isEmpty());
        prefs.reset(GLOBAL);
        assertEquals("Default",prefs.source(prayer,"priority"));
        assertEquals(new Options(prayer).priority,prefs.get(prayer).priority);
    }

    @Test public void prayerEstimatesRespectBonusRestoreTimingAndCapacity()
    {
        assertEquals("0 pp / 0s",PrayerEstimate.detail(0,0,0,0,99));
        assertEquals("10 pp / No drain",PrayerEstimate.detail(10,0,0,0,99));
        assertEquals(30,PrayerEstimate.seconds(10,0,12,0,99));
        assertEquals(28,PrayerEstimate.seconds(7,10,12,0,99));
        assertEquals(45,PrayerEstimate.seconds(10,15,12,0,99));
        assertEquals(36,PrayerEstimate.seconds(10,0,12,2,99));
        assertEquals(6,PrayerEstimate.seconds(2,0,12,10,99));
        assertEquals(36,PrayerEstimate.seconds(1,0,1,1,1));
    }

    @Test public void prayerSecondsOnlyTriggerWhenDrainingOrEmpty()
    {
        Client client = mock(Client.class);
        Tracker t = new Tracker(client,null,catalogue);
        Options o = new Options(prayer);
        o.prayerSeconds = true;
        o.limit = 10;
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(10);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(99);
        assertNull(t.engine.update(prayer,o,t.read(prayer,o),1));
        when(client.getVarbitValue(Prayer.PROTECT_FROM_MAGIC.getVarbit())).thenReturn(1);
        when(client.getVarbitValue(Prayer.PIETY.getVarbit())).thenReturn(1);
        assertEquals(36,PrayerEstimate.drain(client));
        Input reading = t.read(prayer,o);
        assertEquals(10,reading.value);
        assertTrue(t.engine.update(prayer,o,reading,2).notify);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(0);
        assertEquals(0,t.read(prayer,o).value);
    }
}
