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
import net.runelite.client.util.Filepath;
import net.runelite.client.util.SwingUtil;
import static com.smartreminders.Rule.*;

final class SmartRemindersPanel extends PluginPanel
{
    private final SmartRemindersPlugin plugin;
    private final Preferences prefs;
    final RulePicker picker;
    private final JPanel groupActions = new JPanel(new BorderLayout(0,4));
    final JLabel groupState = new JLabel();
    private final JLabel ruleState = new JLabel();
    private final JLabel factory = new JLabel();
    private final JPanel filters = new JPanel(new DynamicGridLayout(0,1,0,5));
    private final JButton defaults = button("Global defaults",this::toggleDefaults);
    private boolean globalMode;
    private final JButton enableGroup = button("Enable group",() -> confirmGroup(true));
    private final JButton disableGroup = button("Disable group",() -> confirmGroup(false));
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

    private Rule current;
    private Options o;

    SmartRemindersPanel(SmartRemindersPlugin plugin)
    {
        setBackground(ColorScheme.DARK_GRAY_COLOR);
        setBorder(BorderFactory.createEmptyBorder(10,10,10,10));
        setLayout(new DynamicGridLayout(0,1,0,5));
        sections.setOpaque(false);

        this.plugin = plugin;
        prefs = plugin.prefs;
        JLabel heading = new JLabel("Smart Reminders");
        heading.setFont(FontManager.getRunescapeBoldFont());
        heading.setForeground(Color.WHITE);
        add(withHelp(heading, "Smart Reminders"));
        JPanel actions = new JPanel(new GridLayout(1,2,4,0));
        actions.setOpaque(false);
        actions.add(pause);
        actions.add(button("Reset alerts", () -> {
            if (JOptionPane.showConfirmDialog(this,
                "Clear current alerts and tracking history?\nYour settings will be kept. Active conditions may alert again.",
                "Reset alerts?",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION)
                plugin.resetRequested = true;
        }));
        pause.addActionListener(e -> { plugin.toggle(); syncPause(); });
        syncPause();
        add(actions);
        add(defaults);
        defaults.setToolTipText(wrap("Set shared options for all reminders. Change any setting on a reminder to override it."));
        filters.setOpaque(false);
        add(filters);
        picker = new RulePicker(plugin, r -> { if (!globalMode) { current = r; edit(); } });
        JLabel groupLabel = new JLabel("Search categories");
        groupLabel.setFont(FontManager.getRunescapeBoldFont());
        groupLabel.setForeground(ColorScheme.BRAND_ORANGE);
        groupLabel.setLabelFor(picker.category.input);
        filters.add(groupLabel);
        JPanel categories = new JPanel(new BorderLayout(0,5));
        categories.setOpaque(false);
        categories.add(picker.category,BorderLayout.CENTER);
        groupActions.setOpaque(false);
        groupState.setForeground(Color.WHITE);
        groupActions.add(groupState,BorderLayout.NORTH);
        JPanel actionsRow = new JPanel(new GridLayout(1,2,4,0));
        actionsRow.setOpaque(false);
        actionsRow.add(enableGroup);
        actionsRow.add(disableGroup);
        groupActions.add(actionsRow,BorderLayout.CENTER);
        categories.add(groupActions,BorderLayout.SOUTH);
        filters.add(categories);
        JLabel searchLabel = new JLabel("Search reminders");
        searchLabel.setFont(FontManager.getRunescapeBoldFont());
        searchLabel.setForeground(ColorScheme.BRAND_ORANGE);
        searchLabel.setLabelFor(picker.input);
        filters.add(searchLabel);
        filters.add(picker);
        JPanel fuzzy = new JPanel(new BorderLayout());
        fuzzy.setOpaque(false);
        JLabel hint = new JLabel("Fuzzy search (allow typos)");
        hint.setLabelFor(picker.fuzzy);
        hint.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { picker.fuzzy.doClick(); }
        });
        fuzzy.add(hint,BorderLayout.CENTER);
        fuzzy.add(picker.fuzzy,BorderLayout.EAST);
        filters.add(withHelp(fuzzy,"Fuzzy search"));
        add(sections);
        picker.category.filter();
    }

    private final JLabel live = new JLabel();
    private final javax.swing.Timer monitor = new javax.swing.Timer(600,e -> updateStatus());
    private ActivityProfiles.Mode viewed;

    @Override public void onDeactivate() { monitor.stop(); }

    private void updateStatus()
    {
        if (globalMode || current == null) return;
        if (viewed != plugin.profiles.active) { edit(); return; }
        String text = plugin.paused ? "Paused" : plugin.session.status;
        if (!plugin.session.missing.isEmpty()) text += " / Missing: " + plugin.session.missing;
        String html = wrap(viewed + " / " + text);
        boolean effective = plugin.profiles.enabled(current,o);
        ruleState.setText(effective ? "Enabled" : "Disabled");
        ruleState.setForeground(effective ? new Color(0x83dcaa) : Color.LIGHT_GRAY);
        if (!html.equals(live.getText())) live.setText(html);
    }

    private void activityTools(Rule r)
    {
        ActivityProfiles profiles = plugin.profiles;
        ActivityProfiles.Data data = profiles.data;
        viewed = profiles.active;
        ActivityProfiles.Mode mode = viewed;
        form = section("Profiles and tools");
        choice("Activity",ActivityProfiles.Mode.values(),data.mode,v -> {
            profiles.change(p -> p.mode = v);
            edit();
        });
        form.add(button("Quick setup",this::setup));
        check(form,"Quiet (priority 4-5)",data.quiet,v -> profiles.change(p -> p.quiet=v));
        check(form,"Keep 50 events",data.history,v -> profiles.change(p -> p.history=v));
        form.add(button("View session history",() -> showText("Session history",plugin.session.history(),false)));
        check(form,"Prefer one potion",data.prioritise,v -> profiles.change(p -> p.prioritise=v));
        check(form,"Use next if missing",data.fallback,v -> profiles.change(p -> p.fallback=v));
        check(form,"Hide covered boosts",data.hideActive,v -> profiles.change(p -> p.hideActive=v));
        form.add(button("Export profiles and settings",() -> showText("Copy settings",exportSettings(),false)));
        form.add(button("Import profiles and settings",() -> showText("Paste settings to replace yours","",true)));
        if (globalMode) return;

        plugin.session.inspect = r;
        plugin.session.status = "Waiting for game data";
        form = section("Live status and snooze");
        form.add(live);
        live.setForeground(Color.WHITE);
        updateStatus();
        form.add(button("Snooze reminder",() -> snooze(java.util.List.of(r))));
        if (picker.grouped()) form.add(button("Snooze category",() -> snooze(picker.groupRules())));
        check(form,"Favourite",data.favourites.contains(r.id),v -> profiles.change(p -> {
            if (v) p.favourites.add(r.id); else p.favourites.remove(r.id);
        }));
        if (mode != ActivityProfiles.Mode.Standard)
        {
            Boolean value = data.changes.getOrDefault(mode,Collections.emptyMap()).get(r.id);
            choice(mode+" rule",new String[]{"Inherit","On","Off"},value==null?"Inherit":value?"On":"Off",v ->
                profiles.change(p -> {
                    Map<String,Boolean> map = p.changes.computeIfAbsent(mode,k -> new HashMap<>());
                    if (v.equals("Inherit")) map.remove(r.id); else map.put(r.id,v.equals("On"));
                }));
        }
        if (!r.item.isEmpty())
        {
            check(form,"Pack for "+mode,data.checklist.getOrDefault(mode,Collections.emptySet()).contains(r.item),
                v -> profiles.change(p -> {
                    Set<String> pack = p.checklist.computeIfAbsent(mode,k -> new LinkedHashSet<>());
                    if (v) pack.add(r.item); else pack.remove(r.item);
                }));
            form.add(new JLabel(wrap("Check for this item after closing the bank.")));
        }
        if (!ReminderSession.family(r).isEmpty())
        {
            number(form,"Prefer (9 first)",o.preference,0,9,n -> o.preference=n);
            form.add(new JLabel(wrap("Enable Prefer one potion in Profiles and tools. Higher ranks win.")));
        }
        form = section("Setting sources");
        form.add(new JLabel(wrap("Select a field to see its source or restore inheritance.")));
        Set<String> ordered = new LinkedHashSet<>(prefs.changed(r));
        ordered.addAll(prefs.keys(r));
        JComboBox<String> keys = new JComboBox<>(ordered.toArray(new String[0]));
        keys.setRenderer(new DefaultListCellRenderer()
        {
            @Override public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean selected,boolean focus)
            {
                String label = value.toString().replaceAll("([a-z])([A-Z])","$1 $2");
                return super.getListCellRendererComponent(list,Character.toUpperCase(label.charAt(0))+label.substring(1),index,selected,focus);
            }
        });
        JLabel source = new JLabel();
        JButton reset = button("Reset selected field",() -> {
            prefs.inherit(r,(String)keys.getSelectedItem());
            edit();
        });
        Runnable display = () -> {
            String origin = prefs.source(r,(String)keys.getSelectedItem());
            source.setText("Value from: " + origin);
            reset.setEnabled(origin.equals("Custom"));
        };
        keys.addActionListener(e -> display.run());
        refreshSource = display;
        display.run();
        form.add(keys);
        form.add(source);
        form.add(reset);
    }

    private Runnable refreshSource = () -> {};

    private void snooze(java.util.List<Rule> rules)
    {
        ReminderSession.Snooze selection = (ReminderSession.Snooze)JOptionPane.showInputDialog(this,
            "Apply to " + rules.size()+" reminder(s)", "Snooze",JOptionPane.PLAIN_MESSAGE,null,
            ReminderSession.Snooze.values(),ReminderSession.Snooze.Minute1);
        if (selection != null) for (Rule rule : rules) plugin.session.snooze(rule,selection);
    }

    private void setup()
    {
        ActivityProfiles.Mode mode = (ActivityProfiles.Mode)JOptionPane.showInputDialog(this,
            "Choose an activity. Standard keeps your current rules.\nAuto follows raids, recent combat and skilling.\nCustom starts empty.",
            "Quick setup 1 of 2",JOptionPane.PLAIN_MESSAGE,null,ActivityProfiles.Mode.values(),plugin.profiles.data.mode);
        if (mode == null) return;
        int result = JOptionPane.showConfirmDialog(this,
            "Use " + mode + " with quiet mode?\nYes shows only priorities 4 and 5. No allows all priorities.",
            "Quick setup 2 of 2",JOptionPane.YES_NO_CANCEL_OPTION);
        if (result != JOptionPane.YES_OPTION && result != JOptionPane.NO_OPTION) return;
        plugin.profiles.change(p -> { p.mode=mode; p.quiet=result==JOptionPane.YES_OPTION; });
        edit();
    }

    private String exportSettings()
    {
        return prefs.exportSettings(plugin.profiles,plugin.catalogue.rules);
    }

    private void showText(String title,String value,boolean importing)
    {
        JTextArea area = new JTextArea(value,14,34);
        area.setEditable(importing);
        area.setLineWrap(true);
        area.setCaretPosition(0);
        JScrollPane pane = new JScrollPane(area);
        if (!importing) { JOptionPane.showMessageDialog(this,pane,title,JOptionPane.PLAIN_MESSAGE); return; }
        if (JOptionPane.showConfirmDialog(this,pane,title,JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        if (!prefs.importSettings(area.getText(),plugin.profiles,plugin.catalogue.rules))
            JOptionPane.showMessageDialog(this,"Invalid settings. Check the export version and contents.");
        else { plugin.resetRequested = true; reload(); }
    }

    private void toggleDefaults()
    {
        globalMode = !globalMode;
        defaults.setText(globalMode ? "Back to reminders" : "Global defaults");
        if (globalMode)
        {
            remove(filters);
            current = GLOBAL;
            edit();
        }
        else
        {
            add(filters,getComponentCount()-1);
            picker.filter();
        }
        revalidate();
        repaint();
    }

    private void confirmGroup(boolean enabled)
    {
        int count = picker.groupRules().size();
        if (count == 0) return;
        String question = (enabled ? "Enable" : "Disable") + " the base setting for all " + count + " reminders in " +
            picker.category.getSelectedItem() + "?\nThis includes reminders hidden by your search.";
        if (JOptionPane.showConfirmDialog(this,question,"Smart Reminders",JOptionPane.YES_NO_OPTION)
            == JOptionPane.YES_OPTION) setGroup(enabled);
    }

    void setGroup(boolean enabled)
    {
        for (Rule r : picker.groupRules())
        {
            Options next = prefs.copy(r);
            next.enabled = enabled;
            prefs.save(r,next);
        }
        picker.filter();
    }

    void syncPause()
    {
        pause.setText(plugin.paused ? "Resume" : "Pause");
        pause.setForeground(plugin.paused ? Color.YELLOW : Color.WHITE);
        pause.setFont(plugin.paused ? FontManager.getRunescapeBoldFont() : FontManager.getRunescapeFont());
        pause.setToolTipText(plugin.paused ? "All alerts are paused. Click to resume." : "Pause all alerts.");
    }

    @Override public void onActivate()
    {
        monitor.start();
        refresh();
        if (!picker.grouped()) picker.filter();
    }


    private static String wrap(String text) { return "<html><body width='148'>" + text + "</body></html>"; }

    private void updateGroup()
    {
        groupActions.setVisible(picker.grouped());
        if (!picker.grouped()) return;
        java.util.List<Rule> group = picker.groupRules();
        int total = group.size();
        long enabled = group.stream().filter(r -> prefs.get(r).enabled).count();
        groupState.setText((enabled==0 ? "All off" : enabled==total ? "All on" : "Mixed") +
            "  (" + enabled + " of " + total + " on)");
        enableGroup.setEnabled(enabled<total);
        disableGroup.setEnabled(enabled>0);
    }

    private void refresh()
    {
        updateGroup();
        if (current == null) return;
        if (globalMode) { revalidate(); return; }
        boolean effective = plugin.profiles.enabled(current,o);
        ruleState.setText(effective ? "Enabled" : "Disabled");
        ruleState.setForeground(effective ? new Color(0x83dcaa) : Color.LIGHT_GRAY);
        factory.setText("Default: " + (current.enabled ? "Enabled" : "Disabled"));
        String msg = plugin.overlap.hint(current);
        note.setVisible(!msg.isEmpty());
        note.setText(wrap(msg));
        note.setForeground(new Color(0xffcc79));
        picker.list.repaint();
        revalidate();
    }

    private void save()
    {
        prefs.save(current,o);
        refreshSource.run();
        refresh();
    }

    private void edit()
    {
        sections.removeAll();
        refreshSource = () -> {};
        plugin.session.inspect = null;
        form = sections;
        if (current == null)
        {
            updateGroup();
            picker.input.setToolTipText("Search by name, category or abbreviation.");
            form.add(new JLabel(wrap("No matching rules. Try another category or clear the search.")));
            revalidate();
            repaint();
            return;
        }
        Rule r = current;
        o = prefs.copy(r);
        if (globalMode)
        {
            prefs.readFlash(o);
            JLabel title = new JLabel("Global defaults");
            title.setFont(FontManager.getRunescapeBoldFont());
            title.setForeground(ColorScheme.BRAND_ORANGE);
            form.add(title);
            form.add(new JLabel(wrap("Shared by all reminders. Individual changes take priority. Thresholds, text and enabled status stay local.")));
            form = section("Conditions");
            number(form,"Warn early (s)",o.warn,0,1800,n -> o.warn=n);
            check(form,"Only in combat",o.combat,b -> o.combat=b);
            check(form,"Hide when idle",o.idleHide,b -> o.idleHide=b);
            number(form,"Idle timeout (s)",o.idle,1,3600,n -> o.idle=n);
            check(form,"Hide at bank",o.bank,b -> o.bank=b);
            check(form,"Last dose notice",o.lastDose,b -> o.lastDose=b);
            check(form,"Check key runes",o.runes,b -> o.runes=b);
            check(form,"Match activity",o.match,b -> o.match=b);
            check(form,"Require item",o.inventory,b -> o.inventory=b);
            check(form,"Require previous use",o.previous,b -> o.previous=b);
        }
        else editRule(r);
        activityTools(r);
        editCommon(r);
    }

    private void editRule(Rule r)
    {
        String hint = SettingHelp.rule(r);
        picker.input.setToolTipText(hint);
        picker.setToolTipText(hint);
        ruleState.setToolTipText(hint);
        JPanel status = new JPanel(new BorderLayout(6,0));
        status.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        status.setBorder(BorderFactory.createEmptyBorder(5,6,5,6));
        ruleState.setFont(FontManager.getRunescapeBoldFont());
        factory.setForeground(Color.LIGHT_GRAY);
        factory.setToolTipText("The original setting for this reminder. Your current choice is on the left.");
        status.add(ruleState,BorderLayout.WEST);
        status.add(factory,BorderLayout.EAST);
        form.add(status);
        form = section("Conditions");
        if (r.type == Type.STOCK) form.add(new JLabel("Remaining supply"));
        if (r.group.equals("Random events")) form.add(new JLabel(wrap("Only when the visitor targets you.")));
        if (r.type == Type.TIMER && r.ready) form.add(new JLabel("Cooldown ready"));
        if (!picker.input.getText().equals(RulePicker.name(r)))
        {
            JLabel title = new JLabel(wrap(RulePicker.name(r)));
            title.setToolTipText(hint);
            form.add(title);
        }
        check(form,plugin.profiles.active == ActivityProfiles.Mode.Standard ? "Enabled" : "Base enabled",o.enabled,b -> o.enabled=b);
        form.add(note);
        if (r.type == Type.CHARGES)
            form.add(new JLabel(wrap("Last reported count. Use Check on the item to refresh.")));
        if (r.title.equals("Prayer"))
            check(form,"Use seconds left",o.prayerSeconds,b -> { o.prayerSeconds=b; o.limit=b?30:15; });
        if (r.title.equals("Special attack")) specialAttack();
        else if (r.title.equals("Prayer") && o.prayerSeconds)
            number(form,"Time left (s)",o.limit,0,1800,n -> o.limit=n);
        else if (r.max > 0)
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
    }

    private void editCommon(Rule r)
    {
        form = section("Delivery");
        if (globalMode)
        {
            check(form,"Party Pete dance",o.potionParty,b -> o.potionParty=b);
            number(form,"Pete size (%)",o.partySize,25,250,n -> o.partySize=n);
            choice("Pete side",PartySide.values(),o.partySide,v -> o.partySide=v);
        }
        else if (PotionParty.potion(r))
            choice("Party Pete",PartyChoice.values(),o.partyChoice,v -> o.partyChoice=v);
        if (r.heart()) check(form,"Cooldown infobox",o.heartTimer,b -> o.heartTimer=b);
        check(form,"Show on screen",o.banner,b -> o.banner=b);
        form.add(new JLabel(wrap("Shows a row on the game screen. Multiple reminders stack vertically.")));
        if (r.type == Type.TIMER || r.type == Type.BOOST || r.cannonAmmo())
            check(form,"Pulse alert slowly",o.pulse,b -> o.pulse=b);
        check(form,"Show icon",o.icon,b -> o.icon=b);
        if (globalMode || r.type == Type.TIMER && (r.scale > 0 || r.title.equals("Thrall") || r.title.equals("Liquid adrenaline")))
        {
            check(form,"Show seconds",o.countdown,b -> o.countdown=b);
            check(form,"Show timer while active",o.showActive,b -> o.showActive=b);
        }
        check(form,"Highlight item",o.highlight,b -> o.highlight=b);
        check(form,globalMode ? "Flash for all reminders" : "Custom screen flash",o.flash,b -> { o.flash=b; if (b) o.suppressFlash=false; });
        if (!o.flash && !globalMode) check(form,"Ignore global flash",o.suppressFlash,b -> o.suppressFlash=b);
        if (o.flash)
        {
            JComboBox<SmartRemindersConfig.FlashStyle> effects = new JComboBox<>(SmartRemindersConfig.FlashStyle.values());
            effects.setSelectedItem(o.flashStyle);
            effects.setBackground(ColorScheme.DARKER_GRAY_COLOR);
            effects.addActionListener(e -> { o.flashStyle=(SmartRemindersConfig.FlashStyle)effects.getSelectedItem(); save(); });
            form.add(effects);
            form.add(button("Flash colour",() -> colour("Flash",o.flashRgb,n -> o.flashRgb=n)));
            if (globalMode)
            {
                check(form,"Colours by type",o.flashByType,b -> o.flashByType=b);
                if (o.flashByType)
                {
                    form.add(button("Combat colour",() -> colour("Combat",o.combatRgb,n -> o.combatRgb=n)));
                    form.add(button("Prayer colour",() -> colour("Prayer",o.prayerRgb,n -> o.prayerRgb=n)));
                    form.add(button("HP colour",() -> colour("HP",o.hpRgb,n -> o.hpRgb=n)));
                }
            }
            number(form,"Strength (%)",o.flashStrength,1,100,n -> o.flashStrength=n);
            number(form,"Length (ms)",o.flashMillis,200,3000,n -> o.flashMillis=n);
            number(form,"Border width (px)",o.flashWidth,1,30,n -> o.flashWidth=n);
        }
        check(form,"RuneLite notification",o.desktop,b -> o.desktop=b);
        check(form,"Chat message",o.chat,b -> o.chat=b);
        number(form,"Priority (5 high)",o.priority,1,5,n -> o.priority=n);
        number(form,"Repeat (s)",o.repeat,0,3600,n -> o.repeat=n);
        number(form,"Show for (s)",o.duration,0,3600,n -> o.duration=n);
        form.add(new JLabel(wrap("Repeat 0 sends one alert per phase. Show for 0 keeps it visible until resolved.")));
        form = section("Sound");
        check(form,"Play sound",o.sound,b -> o.sound=b);
        String[] library = new String[AudioQueue.BUILT_INS.length+1];
        library[0] = "Custom WAV";
        System.arraycopy(AudioQueue.BUILT_INS,0,library,1,AudioQueue.BUILT_INS.length);
        choice("Sound",library,AudioQueue.isBuiltIn(o.file) ? o.file : library[0],v -> {
            o.file = v.equals(library[0]) ? "" : v;
            o.sound = !o.file.isEmpty();
            save();
            edit();
        });
        form.add(new JLabel(wrap(globalMode ? "Default sound for all reminders" : "Sound for " + RulePicker.name(r))));
        if (!AudioQueue.isBuiltIn(o.file)) field("WAV filename",o.file,v -> o.file=v);
        JPanel files = new JPanel(new GridLayout(1,2,4,0));
        files.setOpaque(false);
        files.add(button("Choose WAV",() -> sounds(false)));
        files.add(button("Show path",() -> sounds(true)));
        form.add(files);
        if (!globalMode && picker.grouped())
            form.add(button("Copy sound to group",this::confirmSound));
        number(form,"Volume (%)",o.volume,0,100,n -> o.volume=n);
        form.add(button("Test sound",() -> plugin.audio.play(o.file,o.volume,this::feedback)));
        feedback.setText("");
        form.add(feedback);
        form = section("Appearance");
        form.add(new JLabel(globalMode ? "Default reminder design" : "Reminder design"));
        if (!globalMode) field("Custom text",o.message,v -> o.message=v);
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
        JButton preview = button("Preview stack",() -> plugin.preview = current);
        preview.setToolTipText(wrap("Show a sample row on the game screen for about six seconds, including any configured flash. No sound or chat message is sent."));
        sections.add(preview);
        JButton restore = button(globalMode ? "Restore global defaults" : "Restore rule defaults",() -> {
            if (JOptionPane.showConfirmDialog(this,globalMode ? "Remove all shared changes?" :
                "Reset " + RulePicker.name(current) + " to inherited settings?","Restore defaults",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            prefs.reset(current);
            edit();
        });
        restore.setToolTipText(wrap(globalMode ?
            "Remove shared overrides. Individual reminder changes are preserved." :
            "Reset this reminder only. Restore its original enabled status and thresholds. Shared settings will follow Global defaults again."));
        sections.add(restore);
        refresh();
        repaint();
    }

    private void confirmSound()
    {
        if (o.sound && !AudioQueue.safe(o.file)) { feedback("Choose a WAV first."); return; }
        String text = "Replace sound, file and volume for all " + picker.groupRules().size()
            + " reminders in " + picker.category.getSelectedItem() + "?";
        if (JOptionPane.showConfirmDialog(this,text,"Smart Reminders",JOptionPane.YES_NO_OPTION)
            != JOptionPane.YES_OPTION) return;
        applySound();
    }

    void applySound()
    {
        for (Rule r : picker.groupRules())
        {
            Options next = prefs.copy(r);
            next.sound = o.sound;
            next.file = o.file;
            next.volume = o.volume;
            prefs.save(r,next);
        }
        feedback("Sound copied to " + picker.category.getSelectedItem() + ".");
    }

    private void sounds(boolean showPath)
    {
        try
        {
            Filepath dir = plugin.soundDirectory();
            if (showPath)
            {
                JTextField path = new JTextField(dir.toString(), 32);
                path.setEditable(false);
                path.selectAll();
                JOptionPane.showMessageDialog(this, path, "Smart Reminders sounds", JOptionPane.PLAIN_MESSAGE);
                return;
            }
            java.util.List<Filepath> files = new Filepath.Chooser().setIsOpen().setAcceptsFiles()
                .setCurrentDirectory(dir).addExtensionFilter("WAV audio", "wav").showDialog(this);
            if (files == null || files.isEmpty()) return;
            Filepath file = files.get(0);
            String name = file.getFileName();
            if (!AudioQueue.safeWav(name))
            {
                feedback("Choose a WAV with a simple filename.");
                return;
            }
            if (!dir.joinSegment(name).equals(file) && JOptionPane.showConfirmDialog(this,
                "Copy " + name + " into the Smart Reminders sounds folder?", "Import WAV",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            AudioQueue.importWav(file, dir);
            o.file = name;
            o.sound = true;
            save();
            edit();
        }
        catch (java.nio.file.FileAlreadyExistsException ex) { feedback("Name already in use. Rename the WAV or select the existing file."); }
        catch (java.io.IOException | IllegalArgumentException ex) { feedback("Check the sounds folder and WAV file (PCM, 5s, 4 MB max)."); }
    }

    void feedback(String msg) { SwingUtilities.invokeLater(() -> feedback.setText(wrap(msg))); }
    void reload() { picker.fuzzy.setSelected(prefs.fuzzy); picker.filter(); if (globalMode) edit(); syncPause(); }

    private void colour(String name, int rgb, IntConsumer update)
    {
        Color c = JColorChooser.showDialog(this,name,new Color(rgb));
        if (c != null) { update.accept(c.getRGB() & 0xffffff); save(); }
    }

    private void field(String label, String value, Consumer<String> update)
    {
        JTextField f = new JTextField(value);
        f.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        f.setToolTipText(wrap(SettingHelp.explain(label,current)));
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

    private JComponent withHelp(JComponent row, String name)
    {
        String explanation = wrap(SettingHelp.explain(name,current));
        row.setToolTipText(explanation);
        for (Component child : row.getComponents())
            if (child instanceof JComponent) ((JComponent)child).setToolTipText(explanation);
        return row;
    }

    private void specialAttack()
    {
        JSlider slider = new JSlider(1,100,o.limit);
        slider.setOpaque(false);
        slider.getAccessibleContext().setAccessibleName("Special attack threshold");
        JLabel label = new JLabel("At or above " + slider.getValue() + "%");
        label.setLabelFor(slider);
        slider.addChangeListener(e -> {
            label.setText("At or above " + slider.getValue() + "%");
            if (!slider.getValueIsAdjusting()) { o.limit = slider.getValue(); save(); }
        });
        form.add(withHelp(label,"At or above"));
        form.add(withHelp(slider,"At or above"));
    }


    private <T> void choice(String name,T[] values,T value,Consumer<T> update)
    {
        JPanel line = new JPanel(new BorderLayout());
        line.setOpaque(false);
        JComboBox<T> box = new JComboBox<>(values);
        box.setSelectedItem(value);
        box.addActionListener(e -> { update.accept(box.getItemAt(box.getSelectedIndex())); save(); });
        line.add(new JLabel(name),BorderLayout.WEST);
        line.add(box,BorderLayout.EAST);
        form.add(withHelp(line,name));
    }

    private void check(JPanel p, String name, boolean value, Consumer<Boolean> change)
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
        b.addActionListener(e -> { change.accept(b.isSelected()); save(); if (name.equals("Use seconds left") || name.startsWith("Use %") || name.equals("Custom screen flash") || name.equals("Flash for all reminders") || name.equals("Colours by type")) edit(); });
        p.add(withHelp(line,name));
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
        spin.addChangeListener(e -> { change.accept((Integer)spin.getValue()); save(); });
        line.add(label,BorderLayout.CENTER);
        line.add(spin,BorderLayout.EAST);
        p.add(withHelp(line,name));
    }
}
