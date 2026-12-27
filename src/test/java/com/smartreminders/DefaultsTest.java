package com.smartreminders;

import com.google.gson.Gson;
import java.util.*;
import java.nio.file.*;
import net.runelite.api.Client;
import net.runelite.client.config.ConfigManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static com.smartreminders.Rule.*;

public class DefaultsTest
{
    final Catalogue catalogue = new Catalogue();

    Rule rule(String title)
    {
        return catalogue.rules.stream().filter(r -> r.title.equals(title)).findFirst().orElseThrow();
    }

    @Test public void independentOverridesSurviveReload()
    {
        ConfigManager config = mock(ConfigManager.class);
        Map<String,String> data = new HashMap<>();
        when(config.getConfiguration(eq(Preferences.GROUP),anyString())).thenAnswer(i -> data.get(i.getArgument(1)));
        doAnswer(i -> { data.put(i.getArgument(1),i.getArgument(2)); return null; })
            .when(config).setConfiguration(eq(Preferences.GROUP),anyString(),anyString());
        Rule r = rule("Magic potion");
        Options legacy = new Options(r);
        legacy.file = "magic.wav";
        legacy.sound = true;
        data.put(r.id,new Gson().toJson(legacy));
        Preferences prefs = new Preferences(config,new com.google.gson.Gson());
        Options g = prefs.copy(GLOBAL);
        g.style = Style.MINIMAL;
        prefs.save(GLOBAL,g);
        assertEquals(Style.MINIMAL,prefs.get(r).style);
        Options local = prefs.copy(r);
        local.style = Style.BOLD;
        prefs.save(r,local);
        g.style = Style.COMPACT;
        g.volume = 35;
        prefs.save(GLOBAL,g);
        prefs.reload();
        assertEquals(Style.COMPACT,prefs.get(rule("Prayer")).style);
        assertEquals(Style.BOLD,prefs.get(r).style);
        assertEquals("magic.wav",prefs.get(r).file);
        assertEquals(35,prefs.get(r).volume);
        prefs.reset(r);
        assertEquals(Style.COMPACT,prefs.get(r).style);
        assertFalse(prefs.get(r).sound);
        prefs.reset(GLOBAL);
        assertEquals(Style.DEFAULT,prefs.get(r).style);
    }

    @Test public void previousProfileDefaults()
    {
        ConfigManager config = mock(ConfigManager.class);
        for (String title : List.of("Prayer regeneration potion","Imbued heart","Saturated heart"))
        {
            Rule r = rule(title);
            Options old = new Options(r);
            old.previous = true;
            old.duration = r.heart() ? 8 : 0;
            old.chat = true;
            when(config.getConfiguration(Preferences.GROUP,r.id)).thenReturn(new Gson().toJson(old));
            Options migrated = new Preferences(config,new com.google.gson.Gson()).get(r);
            assertFalse(migrated.previous);
            assertTrue(migrated.chat);
            assertEquals(0,migrated.duration);
            if (r.heart()) assertTrue(migrated.heartTimer);
            when(config.getConfiguration(Preferences.GROUP,r.id)).thenReturn("{\"overrides\":{\"previous\":true}}");
            assertTrue(new Preferences(config,new com.google.gson.Gson()).get(r).previous);
        }
    }

    @Test public void boostDefaults()
    {
        assertTrue(rule("Prayer").enabled);
        Options o = new Options(rule("Magic potion"));
        assertTrue(o.percentage);
        assertEquals(70,o.limit);
        Client client = mock(Client.class);
        Tracker t = new Tracker(client,null,catalogue);
        int count = 0;
        for (Rule r : catalogue.rules)
        {
            if (r.type != Type.TIMER || !r.title.startsWith("Divine ")) continue;
            when(client.getVarbitValue(r.bit)).thenReturn(500);
            assertEquals(r.title,300,t.read(r,new Options(r)).seconds);
            count++;
        }
        assertEquals(8,count);
    }

    @Test public void partyOnlyWhenDrinkIsDue() throws Exception
    {
        Preferences prefs = new Preferences(null,new com.google.gson.Gson());
        assertFalse(prefs.get(GLOBAL).potionParty);
        Options g = prefs.copy(GLOBAL);
        g.potionParty = true;
        prefs.save(GLOBAL,g);
        assertTrue(prefs.get(GLOBAL).potionParty);
        Rule r = rule("Divine super combat potion");
        Engine.Input input = new Engine.Input();
        input.present = true;
        Options o = prefs.get(r);
        Engine.Alert alert = new Engine.Alert(r,o,"","",0,1,true);
        input.value = 2;
        assertFalse(PotionParty.due(alert,input));
        input.value = 0;
        assertTrue(PotionParty.due(alert,input));
        input.present = false;
        assertFalse(PotionParty.due(alert,input));
        assertTrue(PotionParty.potion(rule("Magic potion")));
        assertFalse(PotionParty.potion(rule("Summer pie")));
        assertFalse(PotionParty.potion(rule("Cannon low")));
        assertFalse(PotionParty.potion(rule("Prayer")));
        for (Rule item : catalogue.rules)
            if (item.type == Type.STOCK) assertFalse(PotionParty.potion(item));
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(528,108,2);
        java.awt.Graphics2D graphics = image.createGraphics();
        for (int i=0;i<6;i++) graphics.drawImage(PotionParty.frame(i*8+3),i*88,0,null);
        assertSame(PotionParty.frame(0),PotionParty.frame(48));
        java.awt.image.BufferedImage sprite = javax.imageio.ImageIO.read(
            PotionParty.class.getResource("party-pete.png"));
        assertTrue(sprite.getWidth() * sprite.getHeight() * 4 <= 65536);
        graphics.dispose();
        Files.createDirectories(Path.of("build/screens"));
        Files.createDirectories(Path.of("build/dance"));
        for (int i=0;i<48;i++)
        {
            java.awt.image.BufferedImage pose = PotionParty.frame(i);
            int pixels = 0;
            for (int y=0;y<pose.getHeight();y++) for (int x=0;x<pose.getWidth();x++)
                if ((pose.getRGB(x,y) >>> 24) > 128) pixels++;
            assertTrue("Empty dance frame "+i,pixels>700);
            javax.imageio.ImageIO.write(pose,"png",new java.io.File(String.format("build/dance/%02d.png",i)));
        }
        javax.imageio.ImageIO.write(image,"png",new java.io.File("build/screens/party.png"));
    }

    @Test public void searchIndex() throws Exception
    {
        List<String> missing = new ArrayList<>();
        List<Rule> rules = new ArrayList<>(catalogue.rules);
        rules.sort(Comparator.comparing(RulePicker::name,String.CASE_INSENSITIVE_ORDER));
        StringBuilder doc = new StringBuilder("# Smart Reminders search index\n\nCommon shorthand and additional search keywords. Some terms match several reminders.\n\n| Reminder | Category | Search terms |\n|---|---|---|\n");
        for (Rule r : rules)
        {
            String terms = SearchTerms.aliases(r.title);
            if (terms.isBlank()) missing.add(r.title);
            doc.append("|").append(RulePicker.name(r)).append("|").append(RulePicker.group(r)).append("|").append(terms).append("|\n");
        }
        Files.createDirectories(Path.of("build/screens"));
        Files.writeString(Path.of("build/screens/aliases.md"),doc);
        assertTrue(missing.toString(),missing.isEmpty());
    }
}
