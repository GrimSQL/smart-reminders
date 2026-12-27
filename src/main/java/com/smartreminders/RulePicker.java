package com.smartreminders;

import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import java.util.function.*;
import javax.swing.*;
import javax.swing.event.*;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.util.Text;

final class RulePicker extends JPanel
{
    final JTextField input = new JTextField();
    final JList<Rule> list = new JList<>();
    final JComboBox<String> category = new JComboBox<>();
    final JCheckBox fuzzy = new JCheckBox();
    private final JPopupMenu popup = new JPopupMenu();
    private final JScrollPane scroll = new JScrollPane(list);
    private final SmartRemindersPlugin plugin;
    private final Consumer<Rule> select;
    private boolean filling, typing;
    private String query = "";
    private Rule selected;

    static String group(Rule r)
    {
        if (r.area == Rule.Area.TOA) return "ToA";
        if (r.area == Rule.Area.COX) return "CoX";
        if (r.area == Rule.Area.NMZ) return "Nightmare Zone";
        return r.group;
    }

    static String name(Rule r)
    {
        return r.title + (r.type == Rule.Type.STOCK ? " (stock)" : "");
    }

    RulePicker(SmartRemindersPlugin plugin, Consumer<Rule> select)
    {
        super(new BorderLayout());
        this.plugin = plugin;
        this.select = select;
        category.addItem("All reminders");
        category.addItem("Enabled");
        category.addItem("Possible duplicates");
        plugin.catalogue.rules.stream().map(RulePicker::group).distinct().sorted(String.CASE_INSENSITIVE_ORDER).forEach(category::addItem);
        category.setMaximumRowCount(8);
        category.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        category.addActionListener(e -> { query = ""; selected = null; filter(); });
        fuzzy.setSelected(plugin.prefs.fuzzy);
        fuzzy.setOpaque(false);
        fuzzy.addActionListener(e -> { plugin.prefs.setFuzzy(fuzzy.isSelected()); filter(); });
        setBackground(ColorScheme.DARKER_GRAY_COLOR);
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
            BorderFactory.createEmptyBorder(3,5,3,2)));
        setPreferredSize(new Dimension(200,30));
        input.setBackground(getBackground());
        input.setBorder(BorderFactory.createEmptyBorder());
        input.setForeground(Color.WHITE);
        input.getAccessibleContext().setAccessibleName("Search reminders");
        input.setToolTipText("Type to search or open the list. Enter selects the highlighted reminder.");
        JComponent lens = new JComponent()
        {
            @Override protected void paintComponent(Graphics g)
            {
                Graphics2D pen = (Graphics2D)g.create();
                pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                pen.setColor(input.isFocusOwner() ? ColorScheme.BRAND_ORANGE : Color.LIGHT_GRAY);
                pen.setStroke(new BasicStroke(1.6f));
                int y = getHeight()/2 - 6;
                pen.drawOval(1,y,8,8);
                pen.drawLine(8,y+7,12,y+11);
                pen.dispose();
            }
        };
        lens.setPreferredSize(new Dimension(18,16));
        lens.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { input.requestFocusInWindow(); input.selectAll(); }
        });
        add(lens, BorderLayout.WEST);
        add(input, BorderLayout.CENTER);
        JButton arrow = new JButton(new ImageIcon(net.runelite.client.util.ImageUtil.rotateImage(
            net.runelite.client.util.ImageUtil.loadImageResource(RulePicker.class,"/util/arrow_right.png"),Math.PI/2)));
        net.runelite.client.util.SwingUtil.removeButtonDecorations(arrow);
        arrow.setPreferredSize(new Dimension(23,22));
        arrow.setFocusable(false);
        arrow.setToolTipText("Browse reminders in this category");
        arrow.addActionListener(e -> { if (popup.isVisible()) popup.setVisible(false); else { input.requestFocusInWindow(); showList(); } });
        add(arrow,BorderLayout.EAST);
        popup.setFocusable(false);
        list.setFocusable(false);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFixedCellHeight(23);
        list.setBackground(getBackground());
        list.setCellRenderer(new DefaultListCellRenderer()
        {
            private boolean on;

            @Override public Component getListCellRendererComponent(JList<?> source,Object value,int index,boolean active,boolean focus)
            {
                Rule r = (Rule)value;
                super.getListCellRendererComponent(source,RulePicker.name(r),index,active,focus);
                on = plugin.prefs.get(r).enabled;
                setBorder(BorderFactory.createEmptyBorder(0,5,0,31));
                setBackground(active ? ColorScheme.MEDIUM_GRAY_COLOR : source.getBackground());
                setForeground(Color.WHITE);
                setToolTipText(group(r) + " / " + RulePicker.name(r));
                return this;
            }

            @Override protected void paintComponent(Graphics g)
            {
                super.paintComponent(g);
                g.setFont(getFont());
                FontMetrics fm = g.getFontMetrics();
                g.setColor(on ? ColorScheme.BRAND_ORANGE : Color.LIGHT_GRAY);
                String status = on ? "On" : "Off";
                g.drawString(status,getWidth()-6-fm.stringWidth(status),(getHeight()-fm.getHeight())/2+fm.getAscent());
            }
        });
        list.addMouseListener(new MouseAdapter()
        {
            @Override public void mouseReleased(MouseEvent e)
            {
                int i = list.locationToIndex(e.getPoint());
                if (i >= 0 && list.getCellBounds(i,i).contains(e.getPoint())) commit();
            }
        });
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        popup.add(scroll);
        input.addFocusListener(new FocusAdapter()
        {
            @Override public void focusGained(FocusEvent e) { lens.repaint(); SwingUtilities.invokeLater(input::selectAll); }
            @Override public void focusLost(FocusEvent e) { lens.repaint(); }
        });
        input.getDocument().addDocumentListener(new DocumentListener()
        {
            private void change()
            {
                if (filling) return;
                query = input.getText().strip();
                selected = null;
                typing = true;
                try { filter(); } finally { typing = false; }
                SwingUtilities.invokeLater(() -> { if (input.isFocusOwner() && selected == null) showList(); });
            }
            public void changedUpdate(DocumentEvent e) { change(); }
            public void insertUpdate(DocumentEvent e) { change(); }
            public void removeUpdate(DocumentEvent e) { change(); }
        });
        input.addActionListener(e -> commit());
        input.addKeyListener(new KeyAdapter()
        {
            @Override public void keyPressed(KeyEvent e)
            {
                int k = e.getKeyCode();
                if (k == KeyEvent.VK_ESCAPE) { popup.setVisible(false); e.consume(); }
                if (k != KeyEvent.VK_UP && k != KeyEvent.VK_DOWN) return;
                e.consume();
                if (!popup.isVisible()) { showList(); return; }
                int i = list.getSelectedIndex() + (k == KeyEvent.VK_UP ? -1 : 1);
                if (i >= 0 && i < list.getModel().getSize()) { list.setSelectedIndex(i); list.ensureIndexIsVisible(i); }
            }
        });
    }

    private void showList()
    {
        int count = list.getModel().getSize();
        popup.setVisible(false);
        if (!isShowing() || count == 0) return;
        popup.setPopupSize(getWidth(),Math.min(plugin.prefs.menuRows,count)*23+6);
        popup.show(this,0,getHeight());
        list.ensureIndexIsVisible(list.getSelectedIndex());
    }

    private void commit()
    {
        popup.setVisible(false);
        if (list.isSelectionEmpty()) return;
        selected = list.getSelectedValue();
        query = "";
        filter();
        input.selectAll();
    }

    List<Rule> groupRules()
    {
        List<Rule> rules = new ArrayList<>();
        if (category.getSelectedIndex() >= 3)
            for (Rule r : plugin.catalogue.rules) if (group(r).equals(category.getSelectedItem())) rules.add(r);
        return rules;
    }

    void filter()
    {
        String q = query.toLowerCase(Locale.ROOT);
        List<String> terms = Arrays.asList(q.split("\\s+"));
        List<Rule> direct = new ArrayList<>(), similar = new ArrayList<>();
        category.setMaximumRowCount(plugin.prefs.menuRows);
        int mode = category.getSelectedIndex();
        for (Rule r : plugin.catalogue.rules)
        {
            if ((mode == 1 && !plugin.prefs.get(r).enabled) || (mode == 2 && plugin.overlap.hint(r).isEmpty())
                || (mode >= 3 && !group(r).equals(category.getSelectedItem()))) continue;
            String text = (name(r) + " " + group(r)).toLowerCase(Locale.ROOT);
            if (r.area == Rule.Area.TOA) text += " tombs of amascut raids";
            if (r.area == Rule.Area.COX) text += " chambers of xeric raids";
            if (text.contains(q)) direct.add(r);
            else if (plugin.prefs.fuzzy && Text.matchesSearchTerms(terms,Arrays.asList(text.split("\\s+")))) similar.add(r);
        }
        Comparator<Rule> order = Comparator.comparing(RulePicker::name,String.CASE_INSENSITIVE_ORDER);
        direct.sort(order);
        similar.sort(order);
        direct.addAll(similar);
        list.setListData(direct.toArray(new Rule[0]));
        if (!direct.isEmpty()) list.setSelectedIndex(Math.max(0,direct.indexOf(selected)));
        Rule r = list.getSelectedValue();
        if (!typing && (selected != null || query.isEmpty()))
        {
            filling = true;
            input.setText(r == null ? "" : name(r));
            input.setCaretPosition(0);
            filling = false;
        }
        select.accept(r);
    }
}
