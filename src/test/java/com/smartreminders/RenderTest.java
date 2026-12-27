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
        String[] values={"8s","Expired","Random","5","Seen 500"};
        for (int i=0;i<5;i++)
        {
            String name=names[i];
            Rule r=cat.rules.stream().filter(x -> x.title.equals(name)).findFirst().orElseThrow();
            Options o=new Options(r);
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
                p.prefs=new Preferences(null);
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
                JButton help = findButton(panel,"Idle timeout (s)");
                assertEquals("?", help.getText());
                assertTrue(help.getWidth() - help.getInsets().left - help.getInsets().right
                    >= help.getFontMetrics(help.getFont()).stringWidth("?"));
                help.doClick(0);
                assertTrue(panel.getPreferredSize().height > height);
                panel.setSize(242,panel.getPreferredSize().height);
                layout(panel);
                BufferedImage expanded = new BufferedImage(242,panel.getHeight(),BufferedImage.TYPE_INT_RGB);
                Graphics2D gHelp = expanded.createGraphics();
                panel.printAll(gHelp);
                gHelp.dispose();
                ImageIO.write(expanded,"png",new File(dir,"help.png"));
                help.doClick(0);
                assertEquals(height,panel.getPreferredSize().height);
                assertNotNull(findButton(panel,"Fuzzy search"));
                JTextField search = (JTextField)java.util.Arrays.stream(panel.getComponents())
                    .filter(JTextField.class::isInstance).findFirst().get();
                assertTrue(p.prefs.fuzzy);
                search.setText("goadign");
                JComboBox<?> results = (JComboBox<?>)java.util.Arrays.stream(panel.getComponents())
                    .filter(JComboBox.class::isInstance).skip(1).findFirst().get();
                assertEquals("Goading potion", ((Rule)results.getSelectedItem()).title);
                search.setText("potion goading");
                assertEquals("Goading potion", ((Rule)results.getSelectedItem()).title);
                search.setText("goadign");
                Container box = findButton(panel,"Fuzzy search").getParent();
                JPanel row = (JPanel)((BorderLayout)box.getLayout()).getLayoutComponent(BorderLayout.CENTER);
                JCheckBox toggle = (JCheckBox)((BorderLayout)row.getLayout()).getLayoutComponent(BorderLayout.EAST);
                assertTrue(toggle.isSelected());
                toggle.doClick(0);
                assertFalse(p.prefs.fuzzy);
                assertNull(findButton(panel,"Conditions"));
                search.setText("GOADING");
                assertNotNull(findButton(panel,"Conditions"));
                search.setText("");
                JButton delivery = findButton(panel,"Delivery");
                assertEquals(0xffdc8a00,delivery.getForeground().getRGB());
                delivery.doClick(0);
                assertTrue(panel.getPreferredSize().height > height);
                delivery.doClick(0);
                assertEquals(height,panel.getPreferredSize().height);
            }
            catch(Exception e) { throw new RuntimeException(e); }
        });
        StringBuilder doc = new StringBuilder("# Smart Reminders rule index\n\n"+cat.rules.size()+" independent rules. All random events start off.\n\n");
        doc.append("|Category|Rule|Default|Threshold|\n|---|---|---|---|\n");
        for (Rule r : cat.rules)
            doc.append("|").append(r.group).append("|").append(r.title).append("|").append(r.enabled?"On":"Off")
                .append("|").append(r.max>0?r.threshold+" / "+r.max:"").append("|\n");
        java.nio.file.Files.writeString(new File(dir,"rules.md").toPath(),doc.toString());
    }
}
