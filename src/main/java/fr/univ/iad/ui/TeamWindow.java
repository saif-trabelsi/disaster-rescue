package fr.univ.iad.ui;

import fr.univ.iad.core.SimulationSnapshot;
import fr.univ.iad.core.SimulationSnapshot.AgentSnapshot;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Separate live-updating window for Rescuers (BDI) and Drones (Reactive).
 */
public class TeamWindow extends JFrame {
    private static final long serialVersionUID = 1L;

    private final JLabel turnLabel = new JLabel("Tour 0 / 200");
    private final JLabel strategyBadge = new JLabel("EXPLORE", SwingConstants.CENTER);
    private final JPanel rescuersPanel = new JPanel();
    private final JPanel dronesPanel = new JPanel();

    private String lastRenderKey = "";

    public TeamWindow() {
        super("Équipe Terrain — Sauveteurs & Drones");
        setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        setSize(520, 560);
        setMinimumSize(new Dimension(420, 420));
        setLayout(new BorderLayout(0, 0));
        getContentPane().setBackground(UiTheme.BG_VOID);

        add(createHeader(), BorderLayout.NORTH);
        add(createBody(), BorderLayout.CENTER);
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(8, 4));
        header.setBackground(UiTheme.BG_SURFACE);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.BORDER_SUBTLE),
                new EmptyBorder(10, 14, 10, 14)
        ));

        JLabel title = new JLabel("Équipe Terrain (Sauveteurs BDI & Drones)");
        title.setFont(new Font("Segoe UI", Font.BOLD, 15));
        title.setForeground(UiTheme.ACCENT_CYAN);

        turnLabel.setFont(UiTheme.FONT_MONO);
        turnLabel.setForeground(UiTheme.TEXT_MUTED);

        JPanel left = new JPanel(new GridLayout(2, 1, 0, 2));
        left.setOpaque(false);
        left.add(title);
        left.add(turnLabel);

        strategyBadge.setFont(UiTheme.FONT_SMALL);
        strategyBadge.setOpaque(true);
        strategyBadge.setBackground(new Color(20, 48, 82));
        strategyBadge.setForeground(UiTheme.ACCENT_CYAN);
        strategyBadge.setBorder(new EmptyBorder(4, 10, 4, 10));

        header.add(left, BorderLayout.WEST);
        header.add(strategyBadge, BorderLayout.EAST);
        return header;
    }

    private JPanel createBody() {
        JPanel body = new JPanel(new GridLayout(2, 1, 0, 10));
        body.setBackground(UiTheme.BG_VOID);
        body.setBorder(new EmptyBorder(12, 12, 12, 12));

        rescuersPanel.setLayout(new BoxLayout(rescuersPanel, BoxLayout.Y_AXIS));
        rescuersPanel.setBackground(UiTheme.BG_SURFACE);
        JScrollPane rescuersScroll = new JScrollPane(rescuersPanel);
        UiTheme.styleScrollPane(rescuersScroll);
        rescuersScroll.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UiTheme.BORDER_SUBTLE, 1),
                "Sauveteurs BDI (Terrestre)",
                0, 0, UiTheme.FONT_UI_BOLD, UiTheme.TEXT_MUTED
        ));

        dronesPanel.setLayout(new BoxLayout(dronesPanel, BoxLayout.Y_AXIS));
        dronesPanel.setBackground(UiTheme.BG_SURFACE);
        JScrollPane dronesScroll = new JScrollPane(dronesPanel);
        UiTheme.styleScrollPane(dronesScroll);
        dronesScroll.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UiTheme.BORDER_SUBTLE, 1),
                "Drones Réactifs (Aérien)",
                0, 0, UiTheme.FONT_UI_BOLD, UiTheme.TEXT_MUTED
        ));

        body.add(rescuersScroll);
        body.add(dronesScroll);
        return body;
    }

    public void updateSnapshot(SimulationSnapshot snapshot) {
        if (snapshot == null || snapshot.agents == null) return;

        turnLabel.setText("Tour " + snapshot.turn + " / " + snapshot.maxTurns);
        if (snapshot.strategy != null) {
            strategyBadge.setText(snapshot.strategy.name());
            switch (snapshot.strategy) {
                case EMERGENCY:
                    strategyBadge.setBackground(UiTheme.ACCENT_CRIMSON);
                    strategyBadge.setForeground(Color.WHITE);
                    break;
                case RESCUE:
                    strategyBadge.setBackground(new Color(16, 65, 48));
                    strategyBadge.setForeground(UiTheme.ACCENT_EMERALD);
                    break;
                default:
                    strategyBadge.setBackground(new Color(20, 48, 82));
                    strategyBadge.setForeground(UiTheme.ACCENT_CYAN);
                    break;
            }
        }

        StringBuilder keyBuilder = new StringBuilder();
        for (AgentSnapshot a : snapshot.agents) {
            keyBuilder.append(a.name).append(':').append(a.position).append(':')
                    .append(a.carryingVictimId).append(':').append(a.disabledTurns).append(':')
                    .append(a.planLength).append(':').append(a.currentIntention).append(':')
                    .append(a.activeRule).append(';');
        }
        String key = keyBuilder.toString();
        if (key.equals(lastRenderKey)) return;
        lastRenderKey = key;

        List<AgentSnapshot> rescuers = new ArrayList<>();
        List<AgentSnapshot> drones = new ArrayList<>();
        for (AgentSnapshot a : snapshot.agents) {
            if ("RESCUER".equalsIgnoreCase(a.role)) rescuers.add(a);
            else if ("DRONE".equalsIgnoreCase(a.role)) drones.add(a);
        }

        rescuersPanel.removeAll();
        for (AgentSnapshot a : rescuers) {
            Color accent = GridPanel.RESCUER_COLORS[a.colorIndex % GridPanel.RESCUER_COLORS.length];
            String badgeText;
            Color badgeBg;
            Color badgeFg;
            if (a.disabledTurns > 0) {
                badgeText = "NEUTRALISÉ (" + a.disabledTurns + "t)";
                badgeBg = UiTheme.ACCENT_CRIMSON;
                badgeFg = Color.WHITE;
            } else if (a.carryingVictimId > 0) {
                badgeText = "Porte Victime #" + a.carryingVictimId;
                badgeBg = new Color(20, 48, 82);
                badgeFg = UiTheme.ACCENT_CYAN;
            } else {
                badgeText = "Disponible";
                badgeBg = new Color(16, 65, 48);
                badgeFg = UiTheme.ACCENT_EMERALD;
            }

            String detail = formatRescuerDetail(a);
            rescuersPanel.add(createAgentCard(a, accent, badgeText, badgeBg, badgeFg, detail));
            rescuersPanel.add(Box.createVerticalStrut(6));
        }
        rescuersPanel.revalidate();
        rescuersPanel.repaint();

        dronesPanel.removeAll();
        for (AgentSnapshot a : drones) {
            String badgeText = a.activeRule != null && !a.activeRule.isBlank() ? a.activeRule : "Patrouille";
            if (badgeText.length() > 26) badgeText = badgeText.substring(0, 23) + "...";
            String detail = "Règle active : " + (a.activeRule != null ? a.activeRule : "Aucune");
            dronesPanel.add(createAgentCard(a, GridPanel.DRONE_COLOR, badgeText, new Color(58, 42, 16), UiTheme.ACCENT_AMBER, detail));
            dronesPanel.add(Box.createVerticalStrut(6));
        }
        dronesPanel.revalidate();
        dronesPanel.repaint();
    }

    private String formatRescuerDetail(AgentSnapshot a) {
        String intent = a.currentIntention != null && !a.currentIntention.isBlank() ? a.currentIntention : "En veille";
        String planInfo = a.planLength > 0 ? "  •  Chemin A* : " + a.planLength + " pas" : "";
        return intent + planInfo;
    }

    private JPanel createAgentCard(AgentSnapshot a, Color accent, String badgeText, Color badgeBg, Color badgeFg, String detailText) {
        JPanel card = new JPanel(new BorderLayout(6, 4));
        card.setOpaque(true);
        card.setBackground(UiTheme.BG_VOID);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiTheme.BORDER_SUBTLE, 1),
                new EmptyBorder(7, 10, 7, 10)
        ));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

        JPanel topRow = new JPanel(new BorderLayout(8, 0));
        topRow.setOpaque(false);

        String posStr = a.position != null ? "  " + a.position : "";
        JLabel nameLbl = new JLabel(a.name + posStr);
        nameLbl.setFont(UiTheme.FONT_UI_BOLD);
        nameLbl.setForeground(accent);

        JLabel badge = new JLabel(badgeText);
        badge.setFont(UiTheme.FONT_SMALL);
        badge.setOpaque(true);
        badge.setBackground(badgeBg);
        badge.setForeground(badgeFg);
        badge.setBorder(new EmptyBorder(2, 8, 2, 8));

        topRow.add(nameLbl, BorderLayout.WEST);
        topRow.add(badge, BorderLayout.EAST);

        JLabel detailLbl = new JLabel(detailText);
        detailLbl.setFont(UiTheme.FONT_SMALL);
        detailLbl.setForeground(UiTheme.TEXT_MUTED);

        card.add(topRow, BorderLayout.NORTH);
        card.add(detailLbl, BorderLayout.SOUTH);
        return card;
    }
}
