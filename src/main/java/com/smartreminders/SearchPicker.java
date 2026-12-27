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

abstract class SearchPicker<T> extends JPanel
{
    final JTextField input = new JTextField();
    final JList<T> list = new JList<>()
    {
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
    };
    private final JPopupMenu popup = new JPopupMenu();
    final JScrollPane scroll = new JScrollPane(list);
    final SmartRemindersPlugin plugin;
    private boolean filling, typing;
    String query = "";
    private T selected;

    SearchPicker(SmartRemindersPlugin plugin,String label)
    {
        super(new BorderLayout());
        this.plugin = plugin;
        setBackground(ColorScheme.DARKER_GRAY_COLOR);
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
            BorderFactory.createEmptyBorder(3,5,3,2)));
        setPreferredSize(new Dimension(200,30));
        input.setBackground(getBackground());
        input.setBorder(BorderFactory.createEmptyBorder());
        input.setForeground(Color.WHITE);
        input.getAccessibleContext().setAccessibleName(label);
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
        arrow.getAccessibleContext().setAccessibleName("Browse " + label);
        arrow.addActionListener(e -> { if (popup.isVisible()) popup.setVisible(false); else { input.requestFocusInWindow(); showList(); } });
        add(arrow,BorderLayout.EAST);
        popup.setFocusable(false);
        list.setFocusable(false);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFixedCellHeight(23);
        list.setBackground(getBackground());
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

    abstract void filter();
    abstract String display(T value);
    abstract void chosen(T value);

    T getSelectedItem() { return list.getSelectedValue(); }

    void setSelectedItem(T value)
    {
        selected = value;
        query = "";
        filter();
    }

    void setResults(List<T> direct)
    {
        DefaultListModel<T> model = new DefaultListModel<>();
        model.addAll(direct);
        list.setModel(model);
        if (!direct.isEmpty()) list.setSelectedIndex(Math.max(0,direct.indexOf(selected)));
        T r = list.getSelectedValue();
        if (!typing && (selected != null || query.isEmpty()))
        {
            filling = true;
            input.setText(r == null ? "" : display(r));
            input.setCaretPosition(0);
            filling = false;
        }
        chosen(r);
    }
}
