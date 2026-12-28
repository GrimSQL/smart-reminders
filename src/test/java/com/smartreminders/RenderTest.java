package com.smartreminders;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.smartreminders.Engine.*;
import static com.smartreminders.Rule.*;

public class RenderTest
{
    static void layout(Container c)
    {
        c.doLayout();
        for (Component child : c.getComponents()) if (child instanceof Container) layout((Container) child);
    }

    private static JButton findButton(Container parent,String name)
    {
        for (Component child : parent.getComponents())
        {
            if (child instanceof JButton && (name.equals(((JButton)child).getText()) || name.equals(child.getName()))) return (JButton)child;
            if (child instanceof Container)
            {
                JButton result = findButton((Container)child,name);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static JSlider findSlider(Container c)
    {
        for (Component child : c.getComponents())
        {
            if (child instanceof JSlider) return (JSlider)child;
            if (child instanceof Container)
            {
                JSlider found = findSlider((Container)child);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test public void countdownAndCannonColours() throws Exception
    {
        BufferedImage sprite = new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
        assertNull(SmartRemindersOverlay.potionTint(sprite));
        for (int y=14;y<25;y++) for (int x=10;x<22;x++) sprite.setRGB(x,y,0xff3366ff);
        Color blue = SmartRemindersOverlay.potionTint(sprite);
        assertTrue(blue.getBlue() > blue.getRed());
        Catalogue cat = new Catalogue();
        List<Alert> alerts = new ArrayList<>();
        String[] names={"Prayer regeneration potion","Goading potion","Cannon low","Cannon empty"};
        String[] values={"5s","0s - Pot now","3 left","0 left"};
        Cue[] cues={Cue.POTION,Cue.EXPIRED,Cue.LOW_AMMO,Cue.EMPTY};
        for (int i=0;i<names.length;i++)
        {
            String name=names[i];
            Rule r=cat.rules.stream().filter(x -> x.title.equals(name)).findFirst().orElseThrow();
            Options o=new Options(r);
            o.icon=false;
            alerts.add(new Alert(r,o,name,values[i],1,1,false,false,cues[i],0));
        }
        BufferedImage frame = new BufferedImage(330,215,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=frame.createGraphics();
        g.setColor(net.runelite.client.ui.ColorScheme.DARK_GRAY_COLOR);
        g.fillRect(0,0,330,215);
        g.translate(15,14);
        List<SmartRemindersOverlay.Hit> hits=new ArrayList<>();
        SmartRemindersOverlay.paint(g,alerts,5,0,id -> sprite,hits,450_000_000L);
        g.dispose();
        int[] colours={blue.getRGB(),0xffffaaaa,0xffffda67,0xffffaaaa};
        for (int i=0;i<4;i++) assertEquals(colours[i],frame.getRGB(17,24+hits.get(i).bounds.y));
        File dir = new File("build/screens");
        dir.mkdirs();
        ImageIO.write(frame,"png",new File(dir,"countdown.png"));
    }

    @Test public void render() throws Exception
    {
        BufferedImage bell = ImageIO.read(new File("icon.png"));
        assertEquals(48,bell.getWidth());
        assertTrue(bell.getColorModel().hasAlpha());
        assertEquals(0,bell.getRGB(0,0) >>> 24);
        Catalogue cat = new Catalogue();
        File dir = new File("build/screens");
        dir.mkdirs();
        List<Alert> alerts = new ArrayList<>();
        String[] names={"Prayer regeneration potion","Goading potion","Genie","Cannon low","Amulet of blood fury"};
        String[] values={"5s","0s - Pot now","Random","5 left","Seen 500"};
        for (int i=0;i<5;i++)
        {
            String name=names[i];
            Rule r=cat.rules.stream().filter(x -> x.title.equals(name)).findFirst().orElseThrow();
            Options o=new Options(r);
            o.pulse=false;
            o.style=Style.values()[i];
            if (i==4) { o.colour=0xf1adff; }
            alerts.add(new Alert(r,o,name,values[i],0,i,false));
        }
        assertEquals(2,SmartRemindersOverlay.page(alerts,2,0).size());
        assertEquals(1,SmartRemindersOverlay.page(alerts,2,2).size());
        assertSame(alerts.get(0),SmartRemindersOverlay.page(alerts,2,3).get(0));
        BufferedImage img = new BufferedImage(330,260,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=img.createGraphics();
        g.setColor(net.runelite.client.ui.ColorScheme.DARK_GRAY_COLOR);
        g.fillRect(0,0,330,260);
        g.translate(15,14);
        Dimension d=SmartRemindersOverlay.paint(g,alerts,5,0,id -> bell);
        assertTrue(d.height<245);
        g.dispose();
        assertEquals(0xff282828,img.getRGB(1,1));
        assertEquals(0xff1e1e1e,img.getRGB(150,19));
        ImageIO.write(img,"png",new File(dir,"styles.png"));
        SwingUtilities.invokeAndWait(() -> {
            try
            {
                assertTrue(net.runelite.client.ui.laf.RuneLiteLAF.setup());
                SmartRemindersPlugin p = new SmartRemindersPlugin();
                p.prefs=new Preferences(null,new com.google.gson.Gson());
                p.profiles=new ActivityProfiles(null,new com.google.gson.Gson());
                p.overlap=new Overlap(null,null,p.catalogue,p.prefs);
                SmartRemindersPanel panel = new SmartRemindersPanel(p);
                panel.setSize(242,panel.getPreferredSize().height);
                layout(panel);
                BufferedImage ui = new BufferedImage(242,panel.getHeight(),BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics=ui.createGraphics();
                panel.printAll(graphics);
                graphics.dispose();
                assertEquals(0xff282828,ui.getRGB(1,1));
                ImageIO.write(ui,"png",new File(dir,"sidebar.png"));
                assertEquals(0xff1e1e1e,ui.getRGB(21,48));
                int height = panel.getPreferredSize().height;
                assertNull(findButton(panel,"?"));
                RulePicker picker = panel.picker;
                assertTrue(picker.fuzzy.isSelected());
                assertTrue(picker.fuzzy.getToolTipText().contains("goadign"));
                for (int i=1;i<picker.list.getModel().getSize();i++)
                    assertTrue(RulePicker.name(picker.list.getModel().getElementAt(i-1)).compareToIgnoreCase(
                        RulePicker.name(picker.list.getModel().getElementAt(i))) <= 0);
                picker.input.setText("goadign");
                assertEquals("Goading potion",picker.list.getSelectedValue().title);
                picker.input.setText("potion goading");
                assertEquals("Goading potion",picker.list.getSelectedValue().title);
                picker.input.setText("goadign");
                picker.fuzzy.doClick(0);
                assertFalse(p.prefs.fuzzy);
                assertNull(findButton(panel,"Conditions"));
                picker.input.setText("GOADING");
                picker.input.postActionEvent();
                assertEquals("Goading potion",picker.input.getText());
                assertNotNull(findButton(panel,"Conditions"));
                picker.category.input.setText("toa");
                picker.category.input.postActionEvent();
                assertEquals("Tombs of Amascut",picker.category.input.getText());
                picker.category.input.setText("cox");
                picker.category.input.postActionEvent();
                assertEquals("Chambers of Xeric",picker.category.input.getText());
                picker.category.input.setText("nmz");
                picker.category.input.postActionEvent();
                assertEquals("Nightmare Zone",picker.category.input.getText());
                assertEquals(1,picker.groupRules().stream().filter(r -> r.title.equals("Overload")).count());
                picker.category.setSelectedItem("All reminders");
                picker.input.setText("spec");
                assertEquals("Special attack",picker.list.getSelectedValue().title);
                picker.input.setText("divine scb");
                assertEquals("Divine super combat potion",picker.list.getSelectedValue().title);
                picker.input.setText("scb");
                assertEquals("Super combat potion",picker.list.getSelectedValue().title);
                picker.input.setText("dscp");
                assertEquals("Divine super combat potion",picker.list.getSelectedValue().title);
                picker.input.setText("task complete");
                assertTrue(picker.input.getToolTipText().contains("Slayer task completion"));
                picker.category.setSelectedItem("Disabled");
                for (int i=0;i<picker.list.getModel().getSize();i++)
                    assertFalse(p.prefs.get(picker.list.getModel().getElementAt(i)).enabled);
                picker.category.setSelectedItem("Random events");
                assertTrue(panel.groupState.getText().contains("All off"));
                assertEquals(25,picker.groupRules().size());
                panel.setGroup(true);
                assertTrue(panel.groupState.getText().contains("All on"));
                assertTrue(picker.groupRules().stream().allMatch(r -> p.prefs.get(r).enabled));
                picker.category.setSelectedItem("Tombs of Amascut");
                assertFalse(picker.groupRules().isEmpty());
                assertTrue(picker.groupRules().stream().allMatch(r -> r.area == Area.TOA));
                panel.setGroup(false);
                picker.category.setSelectedItem("Random events");
                assertTrue(picker.groupRules().stream().allMatch(r -> p.prefs.get(r).enabled));
                Rule genie = picker.groupRules().stream().filter(r -> r.title.equals("Genie")).findFirst().get();
                Options custom = p.prefs.copy(genie);
                custom.sound = true;
                custom.file = "genie.wav";
                p.prefs.save(genie,custom);
                picker.input.setText("Genie");
                picker.input.postActionEvent();
                panel.applySound();
                assertTrue(picker.groupRules().stream().allMatch(r -> p.prefs.get(r).file.equals("genie.wav")));
                picker.category.setSelectedItem("Potions");
                assertTrue(picker.groupRules().stream().noneMatch(r -> p.prefs.get(r).sound));
                picker.fuzzy.doClick(0);
                picker.input.setText("Divine super combat");
                picker.input.postActionEvent();
                panel.setSize(242,panel.getPreferredSize().height);
                layout(panel);
                BufferedImage expanded = new BufferedImage(242,panel.getHeight(),BufferedImage.TYPE_INT_RGB);
                Graphics2D gHelp = expanded.createGraphics();
                panel.printAll(gHelp);
                gHelp.dispose();
                ImageIO.write(expanded,"png",new File(dir,"help.png"));
                String[] tools = {"Profiles and tools","Live status and snooze","Setting sources","Sound"};
                for (String tool : tools) findButton(panel,tool).doClick(0);
                panel.setSize(242,panel.getPreferredSize().height);
                layout(panel);
                assertNotNull(findButton(panel,"Choose WAV"));
                assertNotNull(findButton(panel,"Show path"));
                assertNull(findButton(panel,"Open folder"));
                BufferedImage toolsImage = new BufferedImage(242,panel.getHeight(),BufferedImage.TYPE_INT_RGB);
                Graphics2D gTools = toolsImage.createGraphics();
                panel.printAll(gTools);
                gTools.dispose();
                ImageIO.write(toolsImage,"png",new File(dir,"tools.png"));
                for (String tool : tools) findButton(panel,tool).doClick(0);
                height = panel.getPreferredSize().height;
                JButton delivery = findButton(panel,"Delivery");
                assertEquals(0xffdc8a00,delivery.getForeground().getRGB());
                delivery.doClick(0);
                assertTrue(panel.getPreferredSize().height > height);
                delivery.doClick(0);
                assertEquals(height,panel.getPreferredSize().height);
                picker.category.setSelectedItem("Vitals");
                picker.input.setText("Special attack");
                picker.input.postActionEvent();
                JSlider spec = findSlider(panel);
                assertEquals(1,spec.getMinimum());
                assertEquals(100,spec.getMaximum());
                spec.setValue(55);
                assertEquals(55,p.prefs.get(picker.list.getSelectedValue()).limit);
                picker.category.setSelectedItem("Random events");
                p.prefs.get(picker.list.getModel().getElementAt(1)).enabled=false;
                picker.category.setSelectedItem("All reminders");
                picker.scroll.setSize(220,23*8);
                layout(picker.scroll);
                assertEquals(picker.scroll.getViewport().getWidth(),picker.list.getWidth());
                assertTrue(picker.list.getWidth()<220);
                picker.category.setSelectedItem("Random events");
                layout(picker.scroll);
                assertEquals(picker.scroll.getViewport().getWidth(),picker.list.getWidth());
                BufferedImage dropdown = new BufferedImage(220,23*8,BufferedImage.TYPE_INT_RGB);
                Graphics2D gList = dropdown.createGraphics();
                picker.scroll.printAll(gList);
                gList.dispose();
                int namePixels = 0, states = 0;
                for (int x=0;x<220;x++) for (int y=0;y<23;y++)
                {
                    if (x<180 && dropdown.getRGB(x,y)==Color.WHITE.getRGB()) namePixels++;
                    if (x>=160 && dropdown.getRGB(x,y)==net.runelite.client.ui.ColorScheme.BRAND_ORANGE.getRGB()) states++;
                }
                assertTrue(namePixels > 5 && states > 5);
                ImageIO.write(dropdown,"png",new File(dir,"dropdown.png"));
                assertTrue(findButton(panel,"Preview stack").getToolTipText().contains("six seconds"));
                assertTrue(findButton(panel,"Restore rule defaults").getToolTipText().contains("only"));
                findButton(panel,"Global defaults").doClick(0);
                findButton(panel,"Appearance").doClick(0);
                findButton(panel,"Delivery").doClick(0);
                p.paused=true;
                panel.syncPause();
                assertEquals(Color.YELLOW,findButton(panel,"Resume").getForeground());
                panel.setSize(242,panel.getPreferredSize().height);
                layout(panel);
                BufferedImage global = new BufferedImage(242,panel.getHeight(),BufferedImage.TYPE_INT_RGB);
                Graphics2D gg = global.createGraphics();
                panel.printAll(gg);
                gg.dispose();
                ImageIO.write(global,"png",new File(dir,"global.png"));
                findButton(panel,"Back to reminders").doClick(0);
                assertNotNull(findButton(panel,"Restore rule defaults"));
            }
            catch(Exception e) { throw new RuntimeException(e); }
        });
        StringBuilder doc = new StringBuilder("# Smart Reminders rule index\n\n"+cat.rules.size()+" independent rules. All random events start off.\n\n");
        doc.append("|Category|Rule|Default|Threshold|\n|---|---|---|---|\n");
        for (Rule r : cat.rules)
            doc.append("|").append(RulePicker.group(r)).append("|").append(RulePicker.name(r)).append("|").append(r.enabled?"On":"Off")
                .append("|").append(new Options(r).percentage ? new Options(r).limit + "% remaining" : r.max>0?r.threshold+" / "+r.max:"").append("|\n");
        java.nio.file.Files.writeString(new File(dir,"rules.md").toPath(),doc.toString());
    }
}
