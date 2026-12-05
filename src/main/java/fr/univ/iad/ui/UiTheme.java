package fr.univ.iad.ui;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicToggleButtonUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;

/**
 * Cohesive dark command-console design tokens and Swing styling helpers.
 */
public final class UiTheme {

    public static final Color BG_VOID        = new Color(15, 20, 28);   // #0F141C
    public static final Color BG_SURFACE     = new Color(22, 30, 43);   // #161E2B
    public static final Color BG_CARD        = new Color(29, 39, 56);   // #1D2738
    public static final Color BG_CARD_ALT    = new Color(25, 34, 49);   // #192231
    public static final Color BORDER_SUBTLE  = new Color(43, 57, 79);   // #2B394F
    public static final Color TEXT_PRIMARY   = new Color(241, 245, 249);// #F1F5F9
    public static final Color TEXT_MUTED     = new Color(148, 163, 184);// #94A3B8

    public static final Color ACCENT_CYAN    = new Color(56, 189, 248); // #38BDF8
    public static final Color ACCENT_BLUE    = new Color(37, 99, 235);  // #2563EB
    public static final Color ACCENT_AMBER   = new Color(245, 158, 11); // #F59E0B
    public static final Color ACCENT_EMERALD = new Color(16, 185, 129); // #10B981
    public static final Color ACCENT_CRIMSON = new Color(239, 68, 68);  // #EF4444

    public static final Color AI_CARD_BG     = new Color(36, 28, 18);
    public static final Color AI_CARD_TEXT   = new Color(253, 230, 138);

    public static final Font FONT_UI         = new Font("Segoe UI", Font.PLAIN, 12);
    public static final Font FONT_UI_BOLD    = new Font("Segoe UI", Font.BOLD, 12);
    public static final Font FONT_TITLE      = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL      = new Font("Segoe UI", Font.PLAIN, 11);
    public static final Font FONT_KPI        = new Font("Consolas", Font.BOLD, 18);
    public static final Font FONT_MONO       = new Font("Consolas", Font.PLAIN, 11);

    private UiTheme() {}

    public static void installDefaults() {
        UIManager.put("Panel.background", BG_SURFACE);
        UIManager.put("Label.foreground", TEXT_PRIMARY);
        UIManager.put("Label.font", FONT_UI);
        UIManager.put("TabbedPane.background", BG_SURFACE);
        UIManager.put("TabbedPane.foreground", TEXT_MUTED);
        UIManager.put("TabbedPane.selected", BG_CARD);
        UIManager.put("TabbedPane.selectedForeground", TEXT_PRIMARY);
        UIManager.put("TabbedPane.contentAreaColor", BG_VOID);
        UIManager.put("TabbedPane.borderHightlightColor", BORDER_SUBTLE);
        UIManager.put("TabbedPane.darkShadow", BG_VOID);
        UIManager.put("TabbedPane.light", BORDER_SUBTLE);
        UIManager.put("TabbedPane.focus", BG_CARD);
        UIManager.put("ScrollPane.background", BG_SURFACE);
        UIManager.put("Viewport.background", BG_SURFACE);
        UIManager.put("ToolTip.background", BG_CARD);
        UIManager.put("ToolTip.foreground", TEXT_PRIMARY);
        UIManager.put("ToolTip.border", BorderFactory.createLineBorder(BORDER_SUBTLE));
        UIManager.put("OptionPane.background", BG_SURFACE);
        UIManager.put("OptionPane.messageForeground", TEXT_PRIMARY);
        UIManager.put("TextField.background", BG_VOID);
        UIManager.put("TextField.foreground", TEXT_PRIMARY);
        UIManager.put("TextField.caretForeground", ACCENT_CYAN);
        UIManager.put("PopupMenu.background", BG_CARD);
        UIManager.put("MenuItem.background", BG_CARD);
        UIManager.put("MenuItem.foreground", TEXT_PRIMARY);
        UIManager.put("CheckBoxMenuItem.background", BG_CARD);
        UIManager.put("CheckBoxMenuItem.foreground", TEXT_PRIMARY);
    }

    public static void styleButton(AbstractButton btn, Color bg, Color fg) {
        if (btn instanceof JToggleButton) {
            btn.setUI(new BasicToggleButtonUI());
        } else {
            btn.setUI(new BasicButtonUI());
        }
        btn.setFont(FONT_UI_BOLD);
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setBorderPainted(true);
        btn.setFocusPainted(false);
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(bg.brighter(), 1),
                new EmptyBorder(5, 11, 5, 11)
        ));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public static void styleGhostButton(AbstractButton btn) {
        if (btn instanceof JToggleButton) {
            btn.setUI(new BasicToggleButtonUI());
        } else {
            btn.setUI(new BasicButtonUI());
        }
        btn.setFont(FONT_UI);
        btn.setBackground(BG_CARD);
        btn.setForeground(TEXT_PRIMARY);
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setBorderPainted(true);
        btn.setFocusPainted(false);
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                new EmptyBorder(5, 10, 5, 10)
        ));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public static Border cardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                new EmptyBorder(8, 10, 8, 10)
        );
    }

    public static JPanel createSectionCard(String title, JComponent content) {
        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setBackground(BG_CARD);
        card.setBorder(cardBorder());

        if (title != null && !title.isBlank()) {
            JLabel hdr = new JLabel(title);
            hdr.setFont(FONT_UI_BOLD);
            hdr.setForeground(ACCENT_CYAN);
            hdr.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_SUBTLE),
                    new EmptyBorder(0, 0, 4, 0)
            ));
            card.add(hdr, BorderLayout.NORTH);
        }
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    public static void styleTable(JTable table) {
        table.setFont(FONT_SMALL);
        table.setRowHeight(24);
        table.setBackground(BG_SURFACE);
        table.setForeground(TEXT_PRIMARY);
        table.setGridColor(BORDER_SUBTLE);
        table.setSelectionBackground(ACCENT_BLUE);
        table.setSelectionForeground(Color.WHITE);
        table.setShowVerticalLines(false);
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setBackground(BG_CARD);
        header.setForeground(TEXT_MUTED);
        header.setFont(FONT_UI_BOLD);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_SUBTLE));

        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean focus, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, val, sel, focus, row, col);
                if (!sel) {
                    c.setBackground(row % 2 == 0 ? BG_SURFACE : BG_CARD_ALT);
                    c.setForeground(TEXT_PRIMARY);
                }
                setBorder(new EmptyBorder(0, 6, 0, 6));
                return c;
            }
        };
        table.setDefaultRenderer(Object.class, cellRenderer);
    }

    public static void styleScrollPane(JScrollPane scroll) {
        scroll.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE, 1));
        scroll.getViewport().setBackground(BG_SURFACE);
        scroll.getViewport().setScrollMode(JViewport.BACKINGSTORE_SCROLL_MODE);
        scroll.setBackground(BG_SURFACE);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
    }
}
