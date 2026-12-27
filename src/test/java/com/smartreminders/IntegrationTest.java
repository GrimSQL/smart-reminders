package com.smartreminders;

import javax.swing.SwingUtilities;
import net.runelite.api.*;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.Notification;
import net.runelite.client.game.ItemManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.cannon.CannonPlugin;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.*;
import org.mockito.*;
import java.util.List;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static com.smartreminders.Rule.*;

public class IntegrationTest
{
    @org.junit.Rule public org.mockito.junit.MockitoRule mocks = org.mockito.junit.MockitoJUnit.rule().silent();
    @Mock Client client;
    @Mock ConfigManager config;
    @Mock ItemManager items;
    @Mock ClientToolbar toolbar;
    @Mock PluginManager plugins;
    @Mock OverlayManager overlays;
    @Mock KeyManager keys;
    @Mock net.runelite.client.input.MouseManager mouse;
    @Mock SmartRemindersConfig settings;
    @InjectMocks SmartRemindersPlugin plugin;

    com.smartreminders.Rule rule(String title)
    {
        return plugin.catalogue.rules.stream().filter(r -> r.title.equals(title)).findFirst().orElseThrow();
    }

    @Test public void pluginLifecycle() throws Exception
    {
        SwingUtilities.invokeAndWait(() -> {
            plugin.gson = new com.google.gson.Gson();
            plugin.startUp();
            verify(toolbar).addNavigation(any());
            verify(keys).registerKeyListener(any());
            plugin.toggle();
            assertTrue(plugin.paused);
            plugin.shutDown();
            verify(toolbar).removeNavigation(any());
            verify(keys).unregisterKeyListener(any());
        });
    }

    @Test public void editorOpensFromRuneLiteSettings() throws Exception
    {
        net.runelite.client.events.ConfigChanged change = new net.runelite.client.events.ConfigChanged();
        change.setGroup(Preferences.GROUP);
        change.setKey("editor");
        change.setNewValue("true");
        SwingUtilities.invokeAndWait(() -> {
            plugin.gson = new com.google.gson.Gson();
            plugin.startUp();
            plugin.onConfigChanged(change);
        });
        SwingUtilities.invokeAndWait(() -> {
            verify(toolbar).openPanel(any());
            verify(config).setConfiguration(Preferences.GROUP,"editor",false);
            plugin.shutDown();
        });
    }

    @Test public void identifiesActiveCannonWithoutWriting()
    {
        CannonPlugin c = mock(CannonPlugin.class);
        when(plugins.getPlugins()).thenReturn(List.of(c));
        when(plugins.isPluginActive(c)).thenReturn(true);
        when(config.getConfiguration("cannon","showEmptyCannonNotification",Notification.class)).thenReturn(Notification.ON);
        when(config.getConfiguration("cannon","lowWarningThreshold",Integer.class)).thenReturn(5);
        Preferences prefs = new Preferences(null,new com.google.gson.Gson());
        Overlap overlap = new Overlap(config,plugins,plugin.catalogue,prefs);
        prefs.get(rule("Cannon empty")).enabled = true;
        prefs.get(rule("Cannon low")).enabled = false;
        assertTrue(overlap.hint(rule("Cannon empty")).contains("Keep it"));
        prefs.get(rule("Cannon low")).enabled = true;
        assertTrue(overlap.hint(rule("Cannon empty")).contains("infobox"));
        when(plugins.isPluginActive(c)).thenReturn(false);
        assertEquals("",overlap.hint(rule("Cannon empty")));
        verify(config,never()).setConfiguration(anyString(),anyString(),any(Object.class));
    }

    private ItemContainer container(int key, Item... list)
    {
        ItemContainer bag=mock(ItemContainer.class);
        when(client.getItemContainer(key)).thenReturn(bag);
        when(bag.getItems()).thenReturn(list);
        return bag;
    }

    private void item(int id,String name)
    {
        ItemComposition def=mock(ItemComposition.class);
        when(items.getItemComposition(id)).thenReturn(def);
        when(def.getName()).thenReturn(name);
        when(def.getNote()).thenReturn(-1);
    }

    @Test public void onlyCarriedContainersCount()
    {
        ItemContainer inv=container(InventoryID.INV,new Item(27314,1),new Item(30000,1));
        container(InventoryID.TOA_MIDRAIDLOOT_BAG,new Item(27343,1));
        container(InventoryID.PREPOT_DEVICE_INV,new Item(30125,8));
        item(27314,"Supplies"); item(30000,"Chugging barrel");
        item(27343,"Smelling salts (2)"); item(30125,"Prayer regeneration potion(4)");
        Inventory bag=new Inventory();
        bag.read(client,items);
        assertEquals(2,(int)bag.amounts.get("smelling salts"));
        assertEquals(8,(int)bag.amounts.get("prayer regeneration potion"));
        when(inv.getItems()).thenReturn(new Item[0]);
        Inventory after=new Inventory();
        after.read(client,items);
        assertTrue(after.amounts.isEmpty());
    }

    @Test public void cannonLowThenEmpty()
    {
        Tracker t=new Tracker(client,items,plugin.catalogue);
        Options low=new Options(rule("Cannon low")), empty=new Options(rule("Cannon empty"));
        low.enabled=empty.enabled=true;
        when(client.getVarpValue(VarPlayerID.DROPCANNON)).thenReturn(4);
        when(client.getVarpValue(VarPlayerID.ROCKTHROWER)).thenReturn(4);
        assertTrue(t.read(rule("Cannon low"),low).valid);
        assertEquals(0,t.read(rule("Cannon empty"),empty).value);
        when(client.getVarpValue(VarPlayerID.ROCKTHROWER)).thenReturn(0);
        assertFalse(t.read(rule("Cannon low"),low).valid);
        assertEquals(1,t.read(rule("Cannon empty"),empty).value);
        when(client.getVarbitValue(VarbitID.MCANNON_DECAYED)).thenReturn(1);
        assertEquals(0,t.read(rule("Cannon empty"),empty).value);
    }

    @Test public void magicAndMeleeInsideRaid()
    {
        Tracker t=new Tracker(client,items,plugin.catalogue);
        t.area=Area.TOA;
        t.signals.combat=0;
        com.smartreminders.Rule r=rule("Divine super combat potion");
        Options o=new Options(r);
        t.bag.weapon="osmumten's fang";
        assertFalse(t.read(r,o).present);
        t.bag.add("Divine super combat potion(3)",23688,1);
        assertTrue(t.read(r,o).present && t.read(r,o).allowed);
        t.bag.weapon="eye of ayak";
        assertFalse(t.read(r,o).allowed);
        t.banking=true;
        assertFalse(t.read(r,o).allowed);
    }

    @Test public void raidAndMixIdentification()
    {
        assertEquals("overload (+)",Inventory.key("Overload (+)(1)",20993));
        assertEquals("overload (-)",Inventory.key("Overload (-)(4)",20988));
        assertEquals("kodai",Inventory.key("Kodai potion (4)",20944));
        assertEquals("extended super antifire mix",Inventory.key("Extended super antifire mix(1)",22224));
        assertEquals(58,Inventory.MIXES.size());
    }
}
