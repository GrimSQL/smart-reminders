package com.smartreminders;

import java.io.InputStream;
import java.nio.file.*;
import java.util.*;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.util.Text;
import org.junit.Test;
import static org.junit.Assert.*;

public class DiscoveryTest
{
    @Test public void searchTermsMatchPluginHub() throws Exception
    {
        Properties p = new Properties();
        try (InputStream stream = Files.newInputStream(Paths.get("runelite-plugin.properties")))
        {
            p.load(stream);
        }
        PluginDescriptor d = SmartRemindersPlugin.class.getAnnotation(PluginDescriptor.class);
        assertEquals(d.name(), p.getProperty("displayName"));
        assertEquals(d.description(), p.getProperty("description"));
        assertEquals(SmartRemindersPlugin.class.getName(), p.getProperty("plugins"));
        assertArrayEquals(d.tags(), p.getProperty("tags").split(","));
        Set<String> words = new HashSet<>(Arrays.asList(d.tags()));
        assertEquals(d.tags().length, words.size());
        for (String query : List.of("divine super combat", "prayer regeneration", "blood fury charges",
            "goading potion", "cannon ammo", "random events", "shadow veil", "custom sounds"))
            assertTrue(query, Text.matchesSearchTerms(Arrays.asList(query.split(" ")), words));
    }
}
