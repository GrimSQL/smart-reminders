package com.smartreminders;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import net.runelite.client.ui.ColorScheme;

final class RulePicker extends SearchPicker<Rule>
{
    static final List<String> FILTERS = List.of("All reminders","Enabled","Disabled","Favourites","Recently used","Modified reminders","Possible duplicates");
    final SearchPicker<String> category;
    final JCheckBox fuzzy = new JCheckBox();
    private final Consumer<Rule> select;

    static String group(Rule r)
    {
        if (r.type == Rule.Type.STOCK && !r.group.equals("Barbarian mixes")) return "Dose warnings";
        if (r.area == Rule.Area.TOA) return "Tombs of Amascut";
        if (r.area == Rule.Area.COX) return "Chambers of Xeric";
        if (r.area == Rule.Area.NMZ) return "Nightmare Zone";
        if (r.potionBoost()) return "Potions";
        return r.group;
    }

    static String name(Rule r)
    {
        String title = r.title;
        if (r.area == Rule.Area.COX) title += " (CoX)";
        if (r.area == Rule.Area.NMZ && title.equals("Overload")) title += " (NMZ)";
        if (r.type == Rule.Type.STOCK && !r.group.equals("Barbarian mixes")) title += " - low supply";
        return title;
    }

    @Override String display(Rule r) { return name(r); }
    @Override void chosen(Rule r) { select.accept(r); }
    boolean grouped() { return category.getSelectedItem()!=null && !FILTERS.contains(category.getSelectedItem()); }

    RulePicker(SmartRemindersPlugin plugin,Consumer<Rule> select)
    {
        super(plugin,"Search reminders");
        this.select = select;
        List<String> groups = new ArrayList<>(FILTERS);
        plugin.catalogue.rules.stream().map(RulePicker::group).distinct().sorted(String.CASE_INSENSITIVE_ORDER).forEach(groups::add);
        category = new SearchPicker<String>(plugin,"Search categories")
        {
            @Override String display(String value) { return value; }
            @Override void chosen(String value) { RulePicker.this.setSelectedItem(null); }
            @Override void filter()
            {
                List<String> results = new ArrayList<>();
                for (int rank=0;rank<3;rank++)
                    for (String group : groups)
                        if (SearchTerms.rank(query,group,SearchTerms.aliases(group),plugin.prefs.fuzzy)==rank)
                            results.add(group);
                setResults(results);
            }
        };
        category.input.setToolTipText("Type a category or abbreviation, such as ToA, CoX or NMZ.");
        fuzzy.setSelected(plugin.prefs.fuzzy);
        fuzzy.setOpaque(false);
        fuzzy.addActionListener(e -> { plugin.prefs.setFuzzy(fuzzy.isSelected()); filter(); });
        list.setCellRenderer(new DefaultListCellRenderer()
        {
            private boolean on;

            @Override public Component getListCellRendererComponent(JList<?> source,Object value,int index,boolean active,boolean focus)
            {
                Rule r = (Rule)value;
                super.getListCellRendererComponent(source,RulePicker.name(r),index,active,focus);
                on = plugin.prefs.get(r).enabled;
                setBorder(BorderFactory.createEmptyBorder(0,5,0,34));
                setBackground(active ? ColorScheme.MEDIUM_GRAY_COLOR : source.getBackground());
                setForeground(Color.WHITE);
                setToolTipText(SettingHelp.rule(r));
                return this;
            }

            @Override protected void paintComponent(Graphics g)
            {
                super.paintComponent(g);
                g.setFont(getFont());
                FontMetrics fm = g.getFontMetrics();
                g.setColor(on ? ColorScheme.BRAND_ORANGE : Color.LIGHT_GRAY);
                String status = on ? "On" : "Off";
                g.drawString(status,getWidth()-7-fm.stringWidth(status),(getHeight()-fm.getHeight())/2+fm.getAscent());
            }
        });
    }

    List<Rule> groupRules()
    {
        List<Rule> rules = new ArrayList<>();
        if (grouped())
            for (Rule r : plugin.catalogue.rules) if (group(r).equals(category.getSelectedItem())) rules.add(r);
        return rules;
    }

    @Override void filter()
    {
        String mode = category.getSelectedItem();
        List<List<Rule>> results = List.of(new ArrayList<>(),new ArrayList<>(),new ArrayList<>(),new ArrayList<>());
        if (mode != null) for (Rule r : plugin.catalogue.rules)
        {
            if (("Enabled".equals(mode) && !plugin.prefs.get(r).enabled)
                || ("Disabled".equals(mode) && plugin.prefs.get(r).enabled)
                || ("Favourites".equals(mode) && !plugin.profiles.data.favourites.contains(r.id))
                || ("Recently used".equals(mode) && plugin.session.rank(r)<0)
                || ("Modified reminders".equals(mode) && plugin.prefs.changed(r).isEmpty())
                || ("Possible duplicates".equals(mode) && plugin.overlap.hint(r).isEmpty())
                || (grouped() && !group(r).equals(mode))) continue;
            String aliases = SearchTerms.aliases(r.title);
            int rank = SearchTerms.rank(query,name(r),aliases,false);
            if (rank == 0 && !query.isEmpty() && !name(r).equalsIgnoreCase(query)
                && (r.type == Rule.Type.STOCK || r.title.endsWith(" mix")
                    || !(aliases+" ").startsWith(query.toLowerCase(Locale.ROOT)+" "))) rank = 1;
            if (rank == 3)
            {
                int broad = SearchTerms.rank(query,name(r)+" "+group(r),
                    aliases+" "+SearchTerms.aliases(group(r)),plugin.prefs.fuzzy);
                if (broad == 3) continue;
                rank = broad == 2 ? 3 : 2;
            }
            results.get(rank).add(r);
        }
        List<Rule> sorted = new ArrayList<>();
        for (List<Rule> batch : results)
        {
            batch.sort(Comparator.comparing(RulePicker::name,String.CASE_INSENSITIVE_ORDER));
            sorted.addAll(batch);
        }
        if ("Recently used".equals(mode) && query.isEmpty()) sorted.sort(Comparator.comparingInt(plugin.session::rank));
        setResults(sorted);
    }
}
