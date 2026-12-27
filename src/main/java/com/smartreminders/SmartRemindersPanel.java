package com.smartreminders;

import java.awt.*;
import java.util.*;
import java.util.function.*;
import javax.swing.*;
import javax.swing.event.*;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.SwingUtil;
import static com.smartreminders.Rule.*;

final class SmartRemindersPanel extends PluginPanel
{
    private final SmartRemindersPlugin plugin;
    private final Preferences prefs;
    private final JCheckBox fuzzy;
    private final JTextField search = new JTextField();
    private final JComboBox<String> category = new JComboBox<>();
    private final JComboBox<Rule> rule = new JComboBox<>();
    private final JPanel sections = new JPanel(new DynamicGridLayout(0,1,0,5));
    private final Set<String> expanded = new HashSet<>(Set.of("Conditions"));
    private JPanel form;
    private static final ImageIcon CLOSED = new ImageIcon(ImageUtil.luminanceOffset(
        ImageUtil.loadImageResource(SmartRemindersPanel.class, "/util/arrow_right.png"), -121));
    private static final ImageIcon OPEN = new ImageIcon(ImageUtil.rotateImage(
        (java.awt.image.BufferedImage)CLOSED.getImage(), Math.PI/2));
    private final JButton pause = new JButton();
    private final JLabel note = new JLabel();
    private final JLabel feedback = new JLabel();
    private boolean loading;
    private Rule current;
    private Options o;

    SmartRemindersPanel(SmartRemindersPlugin plugin)
    {
        setBackground(ColorScheme.DARK_GRAY_COLOR);
        setBorder(BorderFactory.createEmptyBorder(10,10,10,10));
        setLayout(new DynamicGridLayout(0,1,0,5));
        sections.setOpaque(false);
        search.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        category.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        rule.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        this.plugin = plugin;
        prefs = plugin.prefs;
        JLabel heading = new JLabel("Smart Reminders");
        heading.setFont(FontManager.getRunescapeBoldFont());
        heading.setForeground(Color.WHITE);
        add(withHelp(heading, "Smart Reminders"));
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
        JLabel searchLabel = new JLabel("Search reminders");
        searchLabel.setForeground(Color.WHITE);
        searchLabel.setLabelFor(search);
        add(searchLabel);
        add(search);
        fuzzy = check(this,"Fuzzy search",prefs.fuzzy,b -> { prefs.setFuzzy(b); filter(); });
        rule.setRenderer(new DefaultListCellRenderer()
        {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean selected, boolean focus)
            {
                Rule r = (Rule)v;
                return super.getListCellRendererComponent(l, r == null ? "No results" :
                    (i >= 0 && prefs.get(r).enabled ? "+ " : "") + (r.type == Type.STOCK ? "Stock / " : "") + r.title, i, selected, focus);
            }
        });
        add(rule);
        add(sections);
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
        java.util.List<String> terms = Arrays.asList(query.split("\\s+"));
        Vector<Rule> results = new Vector<>();
        java.util.List<Rule> similar = new ArrayList<>();
        for (Rule r : plugin.catalogue.rules)
        {
            String text = (r.title + " " + r.group).toLowerCase(Locale.ROOT);
            if ("All rules".equals(group) || r.group.equals(group)
                || ("Enabled".equals(group) && prefs.get(r).enabled)
                || ("Possible duplicates".equals(group) && !plugin.overlap.hint(r).isEmpty()))
            {
                if (text.contains(query)) results.add(r);
                else if (prefs.fuzzy && net.runelite.client.util.Text.matchesSearchTerms(
                    terms, Arrays.asList(text.split("\\s+")))) similar.add(r);
            }
        }
        results.addAll(similar);
        rule.setModel(new DefaultComboBoxModel<>(results));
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
        sections.removeAll();
        form = sections;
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
        form = section("Conditions");
        if (r.type == Type.STOCK) form.add(new JLabel("Remaining supply"));
        if (r.group.equals("Random events")) form.add(new JLabel(wrap("Only when the visitor targets you.")));
        if (r.type == Type.TIMER && r.ready) form.add(new JLabel("Cooldown ready"));
        rule.setToolTipText(r.group + " / " + r.title);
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
        form = section("Delivery");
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
        form = section("Sound");
        check(form,"Custom WAV",o.sound,b -> o.sound=b);
        field(".runelite/notifications/",o.file,v -> o.file=v);
        number(form,"Volume (%)",o.volume,0,100,n -> o.volume=n);
        form.add(button("Test sound",() -> plugin.audio.play(o.file,o.volume,this::feedback)));
        feedback.setText("");
        form.add(feedback);
        form = section("Appearance");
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
        sections.add(button("Preview stack",() -> plugin.preview = current));
        sections.add(button("Restore rule defaults",() -> { prefs.save(current, new Options(current)); edit(); }));
        refresh();
        repaint();
    }

    void feedback(String msg) { SwingUtilities.invokeLater(() -> feedback.setText(wrap(msg))); }
    void reload() { fuzzy.setSelected(prefs.fuzzy); filter(); syncPause(); }

    private void colour(String name, int rgb, IntConsumer update)
    {
        Color c = JColorChooser.showDialog(this,name,new Color(rgb));
        if (c != null) { update.accept(c.getRGB() & 0xffffff); save(); }
    }

    private void field(String label, String value, Consumer<String> update)
    {
        JTextField f = new JTextField(value);
        f.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        form.add(withHelp(new JLabel(label),label));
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

    private JPanel section(String name)
    {
        JPanel group = new JPanel(new BorderLayout());
        group.setOpaque(false);
        JPanel body = new JPanel(new DynamicGridLayout(0,1,0,5));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(6,0,6,0));
        body.setVisible(expanded.contains(name));
        JButton header = new JButton(name, body.isVisible() ? OPEN : CLOSED);
        SwingUtil.removeButtonDecorations(header);
        header.setHorizontalAlignment(SwingConstants.LEFT);
        header.setIconTextGap(5);
        header.setFont(FontManager.getRunescapeBoldFont());
        header.setForeground(ColorScheme.BRAND_ORANGE);
        header.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0,0,1,0,ColorScheme.MEDIUM_GRAY_COLOR),
            BorderFactory.createEmptyBorder(0,0,3,0)));
        header.setBorderPainted(true);
        header.addActionListener(e -> {
            boolean open = !body.isVisible();
            if (open) expanded.add(name); else expanded.remove(name);
            body.setVisible(open);
            header.setIcon(open ? OPEN : CLOSED);
            revalidate();
            repaint();
        });
        group.add(header, BorderLayout.NORTH);
        group.add(body, BorderLayout.CENTER);
        sections.add(group);
        return body;
    }

    private JPanel withHelp(JComponent row, String name)
    {
        JPanel box = new JPanel(new BorderLayout(3,3));
        box.setOpaque(false);
        JButton help = new JButton("?");
        SwingUtil.removeButtonDecorations(help);
        help.setFont(FontManager.getRunescapeBoldFont());
        help.setMargin(new Insets(0,0,0,0));
        help.setBorder(BorderFactory.createEmptyBorder());
        help.setPreferredSize(new Dimension(13,20));
        help.setForeground(Color.LIGHT_GRAY);
        help.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        help.setName(name);
        help.getAccessibleContext().setAccessibleName("Help for " + name);
        String explanation = wrap(SettingHelp.explain(name,current));
        help.setToolTipText(explanation);
        help.addActionListener(e -> {
            BorderLayout layout = (BorderLayout)box.getLayout();
            Component details = layout.getLayoutComponent(BorderLayout.SOUTH);
            if (details == null)
            {
                JLabel text = new JLabel(explanation);
                text.setOpaque(true);
                text.setBackground(ColorScheme.DARKER_GRAY_COLOR);
                text.setForeground(Color.WHITE);
                text.setBorder(BorderFactory.createEmptyBorder(5,6,5,6));
                box.add(text,BorderLayout.SOUTH);
                help.setForeground(ColorScheme.BRAND_ORANGE);
                help.setToolTipText("Close help");
            }
            else
            {
                box.remove(details);
                help.setForeground(Color.LIGHT_GRAY);
                help.setToolTipText(explanation);
            }
            revalidate();
            repaint();
        });
        box.add(help,BorderLayout.WEST);
        box.add(row,BorderLayout.CENTER);
        return box;
    }

    private JCheckBox check(JPanel p, String name, boolean value, Consumer<Boolean> change)
    {
        JPanel line = new JPanel(new BorderLayout());
        line.setOpaque(false);
        JCheckBox b = new JCheckBox();
        b.setSelected(value);
        b.getAccessibleContext().setAccessibleName(name);
        JLabel text = new JLabel(name);
        text.setForeground(Color.WHITE);
        text.setLabelFor(b);
        text.addMouseListener(new java.awt.event.MouseAdapter()
        {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { b.doClick(); }
        });
        line.add(text, BorderLayout.CENTER);
        line.add(b, BorderLayout.EAST);
        b.setOpaque(false);
        b.addActionListener(e -> { change.accept(b.isSelected()); if (p!=this) save(); if (name.startsWith("Use %")) edit(); });
        p.add(withHelp(line,name));
        return b;
    }

    private void number(JPanel p,String name,int value,int min,int max,IntConsumer change)
    {
        JPanel line = new JPanel(new BorderLayout());
        line.setOpaque(false);
        JLabel label = new JLabel(name);
        label.setForeground(Color.WHITE);
        JSpinner spin = new JSpinner(new SpinnerNumberModel(Math.min(max, Math.max(min,value)),min,max,1));
        ((JSpinner.DefaultEditor)spin.getEditor()).getTextField().setBackground(ColorScheme.DARKER_GRAY_COLOR);
        spin.setPreferredSize(new Dimension(max > 99999 ? 104 : 88,22));
        spin.setToolTipText(min+" to "+max);
        spin.addChangeListener(e -> { change.accept((Integer)spin.getValue()); if (p!=this) save(); });
        line.add(label,BorderLayout.CENTER);
        line.add(spin,BorderLayout.EAST);
        p.add(withHelp(line,name));
    }
}
