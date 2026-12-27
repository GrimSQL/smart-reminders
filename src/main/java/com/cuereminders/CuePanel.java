package com.cuereminders;

import java.awt.*;
import java.util.*;
import java.util.function.*;
import javax.swing.*;
import javax.swing.event.*;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.ColorScheme;
import static com.cuereminders.Rule.*;

final class CuePanel extends PluginPanel
{
    private final CuePlugin plugin;
    private final Preferences prefs;
    private final JTextField search = new JTextField();
    private final JComboBox<String> category = new JComboBox<>();
    private final JComboBox<Rule> rule = new JComboBox<>();
    private final JPanel form = new JPanel(new net.runelite.client.ui.DynamicGridLayout(0, 1, 0, 3));
    private final JButton pause = new JButton();
    private final JLabel note = new JLabel();
    private final JLabel feedback = new JLabel();
    private boolean loading;
    private Rule current;
    private Options o;

    CuePanel(CuePlugin plugin)
    {
        setBackground(ColorScheme.DARK_GRAY_COLOR);
        form.setOpaque(false);
        search.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        category.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        rule.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        this.plugin = plugin;
        prefs = plugin.prefs;
        header(this,"Cue Reminders");
        JPanel actions = new JPanel(new GridLayout(1,2,4,0));
        actions.setOpaque(false);
        actions.add(pause);
        actions.add(button("Reset alerts", () -> plugin.resetRequested = true));
        pause.addActionListener(e -> { plugin.toggle(); syncPause(); });
        syncPause();
        add(actions);
        number(this, "Stack rows", prefs.rows,1,12,n -> prefs.general(n,prefs.hints));
        check(this,"Check other plugins",prefs.hints,b -> { prefs.general(prefs.rows,b); refresh(); });
        category.addItem("All rules");
        category.addItem("Enabled");
        category.addItem("Possible duplicates");
        plugin.catalogue.rules.stream().map(r -> r.group).distinct().forEach(category::addItem);
        add(category);
        add(new JLabel("Search reminders"));
        add(search);
        rule.setRenderer(new DefaultListCellRenderer()
        {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean selected, boolean focus)
            {
                Rule r = (Rule)v;
                return super.getListCellRendererComponent(l, r == null ? "No results" :
                    (prefs.get(r).enabled ? "✓ " : "   ") + (r.type == Type.STOCK ? "Stock · " : "") + r.title, i, selected, focus);
            }
        });
        add(rule);
        add(form);
        category.addActionListener(e -> filter());
        rule.addActionListener(e -> { if (!loading) edit(); });
        search.getDocument().addDocumentListener(new DocumentListener()
        {
            public void changedUpdate(DocumentEvent e) { filter(); }
            public void insertUpdate(DocumentEvent e) { filter(); }
            public void removeUpdate(DocumentEvent e) { filter(); }
        });
        filter();
    }

    void syncPause() { pause.setText(plugin.paused ? "Resume" : "Pause"); }

    @Override public void onActivate()
    {
        refresh();
        if ("Possible duplicates".equals(category.getSelectedItem())) filter();
    }

    private void filter()
    {
        loading = true;
        String group = (String)category.getSelectedItem();
        String query = search.getText().trim().toLowerCase(Locale.ROOT);
        rule.removeAllItems();
        for (Rule r : plugin.catalogue.rules)
        {
            if (!(r.title + " " + r.group).toLowerCase(Locale.ROOT).contains(query)) continue;
            if ("All rules".equals(group) || r.group.equals(group)
                || ("Enabled".equals(group) && prefs.get(r).enabled)
                || ("Possible duplicates".equals(group) && !plugin.overlap.hint(r).isEmpty()))
                rule.addItem(r);
        }
        loading = false;
        edit();
    }

    private static String wrap(String text) { return "<html><body width='148'>" + text + "</body></html>"; }

    private void refresh()
    {
        if (current == null) return;
        String msg = plugin.overlap.hint(current);
        note.setVisible(!msg.isEmpty());
        note.setText(wrap(msg));
        note.setForeground(new Color(0xffcc79));
        rule.repaint();
        revalidate();
    }

    private void save()
    {
        prefs.save(current,o);
        refresh();
    }

    private void edit()
    {
        form.removeAll();
        current = (Rule)rule.getSelectedItem();
        if (current == null)
        {
            form.add(new JLabel(wrap("No matching rules. Try another category or clear the search.")));
            revalidate();
            repaint();
            return;
        }
        Rule r = current;
        o = prefs.copy(r);
        header(form, r.group);
        if (r.type == Type.STOCK) form.add(new JLabel("Remaining supply"));
        if (r.group.equals("Random events")) form.add(new JLabel(wrap("Only when the visitor targets you.")));
        if (r.type == Type.TIMER && r.ready) form.add(new JLabel("Cooldown ready"));
        form.add(new JLabel(wrap(r.title)));
        check(form,"Enabled",o.enabled,b -> o.enabled=b);
        form.add(note);
        if (r.type == Type.CHARGES)
            form.add(new JLabel(wrap("Last reported count. Use Check on the item to refresh.")));
        if (r.max > 0)
        {
            if (r.type == Type.BOOST) check(form,"Use % boost remaining",o.percentage,b -> { o.percentage=b; o.limit=0; });
            String label = r.type == Type.BOOST ? "Level (0 = base)" : r.type == Type.HIGH ? "At or above" : "At or below";
            number(form,o.percentage ? "Remaining %" : label,o.limit,0,o.percentage ? 100 : r.max,n -> o.limit=n);
        }
        if (r.type == Type.TIMER && (r.scale > 0 || r.title.equals("Thrall") || r.title.equals("Liquid adrenaline"))) number(form,"Warn early (s)",o.warn,0,1800,n -> o.warn=n);
        if (r.activity != Activity.ANY)
        {
            check(form,"Match " + r.activity.name().toLowerCase(Locale.ROOT),o.match,b -> o.match=b);
        }
        check(form,"Only in combat",o.combat,b -> o.combat=b);
        check(form,"Hide when idle",o.idleHide,b -> o.idleHide=b);
        number(form,"Idle timeout (s)",o.idle,1,3600,n -> o.idle=n);
        check(form,"Hide at bank",o.bank,b -> o.bank=b);
        if (!r.item.isEmpty())
        {
            check(form,"Require item",o.inventory,b -> o.inventory=b);
            if (r.type == Type.TIMER) check(form,"Last dose notice",o.lastDose,b -> o.lastDose=b);
        }
        if (java.util.Set.of("Thrall","Death charge","Mark of Darkness","Vengeance","Magic imbue","Ward of Arceuus","Shadow veil").contains(r.title)) check(form,"Check key runes",o.runes,b -> o.runes=b);
        if (r.type == Type.TIMER || r.type == Type.BOOST || r.type == Type.STOCK)
            check(form,"Require previous use",o.previous,b -> o.previous=b);
        header(form,"Delivery");
        check(form,"Show in stack",o.banner,b -> o.banner=b);
        check(form,"Show icon",o.icon,b -> o.icon=b);
        if (r.type == Type.TIMER && (r.scale > 0 || r.title.equals("Thrall") || r.title.equals("Liquid adrenaline")))
        {
            check(form,"Show seconds",o.countdown,b -> o.countdown=b);
            check(form,"Show timer while active",o.showActive,b -> o.showActive=b);
        }
        check(form,"Highlight item",o.highlight,b -> o.highlight=b);
        check(form,"Flash screen once",o.flash,b -> o.flash=b);
        check(form,"RuneLite notification",o.desktop,b -> o.desktop=b);
        check(form,"Chat message",o.chat,b -> o.chat=b);
        number(form,"Priority (5 high)",o.priority,1,5,n -> o.priority=n);
        number(form,"Repeat (s)",o.repeat,0,3600,n -> o.repeat=n);
        number(form,"Show for (s)",o.duration,0,3600,n -> o.duration=n);
        form.add(new JLabel(wrap("0 disables repeats or keeps the row until resolved.")));
        header(form,"Sound");
        check(form,"Custom WAV",o.sound,b -> o.sound=b);
        field(".runelite/notifications/",o.file,v -> o.file=v);
        number(form,"Volume (%)",o.volume,0,100,n -> o.volume=n);
        form.add(button("Test sound",() -> plugin.audio.play(o.file,o.volume,this::feedback)));
        feedback.setText("");
        form.add(feedback);
        header(form,"Appearance");
        field("Custom text",o.message,v -> o.message=v);
        JComboBox<Style> styles = new JComboBox<>(Style.values());
        styles.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        styles.setSelectedItem(o.style);
        styles.addActionListener(e -> { o.style=(Style)styles.getSelectedItem(); save(); edit(); });
        form.add(styles);
        form.add(button("Accent colour",() -> colour("Accent",o.colour,n -> o.colour=n)));
        if (o.style == Style.CUSTOM)
        {
            form.add(button("Background colour",() -> colour("Background",o.background,n -> o.background=n)));
            form.add(button("Text colour",() -> colour("Text",o.foreground,n -> o.foreground=n)));
            number(form,"Font size",o.size,11,22,n -> o.size=n);
            number(form,"Opacity",o.opacity,80,255,n -> o.opacity=n);
        }
        form.add(button("Preview stack",() -> plugin.preview = current));
        form.add(button("Restore rule defaults",() -> { prefs.save(current, new Options(current)); edit(); }));
        refresh();
        repaint();
    }

    void feedback(String msg) { SwingUtilities.invokeLater(() -> feedback.setText(wrap(msg))); }
    void reload() { filter(); syncPause(); }

    private void colour(String name, int rgb, IntConsumer update)
    {
        Color c = JColorChooser.showDialog(this,name,new Color(rgb));
        if (c != null) { update.accept(c.getRGB() & 0xffffff); save(); }
    }

    private void field(String label, String value, Consumer<String> update)
    {
        JTextField f = new JTextField(value);
        f.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        form.add(new JLabel(label));
        form.add(f);
        f.getDocument().addDocumentListener(new DocumentListener()
        {
            private void change() { update.accept(f.getText().strip()); save(); }
            public void insertUpdate(DocumentEvent e) { change(); }
            public void removeUpdate(DocumentEvent e) { change(); }
            public void changedUpdate(DocumentEvent e) { change(); }
        });
    }

    private static JButton button(String name, Runnable click)
    {
        JButton b = new JButton(name);
        b.addActionListener(e -> click.run());
        return b;
    }

    private static void header(JPanel p, String name)
    {
        JLabel title = new JLabel(name);
        title.setBorder(BorderFactory.createEmptyBorder(8,0,3,0));
        title.setForeground(new Color(0x71e5ce));
        title.setFont(title.getFont().deriveFont(Font.BOLD,14f));
        p.add(title);
    }

    private void check(JPanel p, String name, boolean value, Consumer<Boolean> change)
    {
        JCheckBox b = new JCheckBox(name,value);
        b.setOpaque(false);
        b.addActionListener(e -> { change.accept(b.isSelected()); if (p==form) save(); if (name.startsWith("Use %")) edit(); });
        p.add(b);
    }

    private void number(JPanel p,String name,int value,int min,int max,IntConsumer change)
    {
        JPanel line = new JPanel(new BorderLayout());
        line.setOpaque(false);
        JLabel label = new JLabel(name);
        JSpinner spin = new JSpinner(new SpinnerNumberModel(Math.min(max, Math.max(min,value)),min,max,1));
        ((JSpinner.DefaultEditor)spin.getEditor()).getTextField().setBackground(ColorScheme.DARKER_GRAY_COLOR);
        spin.setPreferredSize(new Dimension(max > 99999 ? 105 : 82,25));
        spin.setToolTipText(min+" to "+max);
        spin.addChangeListener(e -> { change.accept((Integer)spin.getValue()); if (p==form) save(); });
        line.add(label,BorderLayout.CENTER);
        line.add(spin,BorderLayout.EAST);
        p.add(line);
    }
}
