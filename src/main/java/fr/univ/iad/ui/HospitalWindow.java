package fr.univ.iad.ui;

import fr.univ.iad.core.CellType;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.SimulationSnapshot;
import fr.univ.iad.core.SimulationSnapshot.AgentSnapshot;
import fr.univ.iad.core.SimulationSnapshot.VictimSnapshot;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Separate live-updating window for a single Hospital (index 0 or 1).
 */
public class HospitalWindow extends JFrame {
    private static final long serialVersionUID = 1L;

    private final int hospitalIndex;
    private final JLabel titleLabel = new JLabel();
    private final JLabel turnLabel = new JLabel("Tour 0");
    private final JLabel alertBadge = new JLabel("OPÉRATIONNEL", SwingConstants.CENTER);

    private final JLabel admittedCountLbl = new JLabel("0", SwingConstants.CENTER);
    private final JLabel incomingCountLbl = new JLabel("0", SwingConstants.CENTER);
    private final JLabel fireDistLbl = new JLabel("-", SwingConstants.CENTER);

    private final JPanel admittedListPanel = new JPanel();
    private final JPanel incomingListPanel = new JPanel();

    private String lastRenderKey = "";

    public HospitalWindow(int hospitalIndex) {
        super("Hôpital #" + (hospitalIndex + 1) + " — Suivi Temps Réel");
        this.hospitalIndex = hospitalIndex;

        setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        setSize(420, 480);
        setMinimumSize(new Dimension(360, 380));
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

        titleLabel.setText("Hôpital #" + (hospitalIndex + 1));
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 15));
        titleLabel.setForeground(UiTheme.ACCENT_EMERALD);

        turnLabel.setFont(UiTheme.FONT_MONO);
        turnLabel.setForeground(UiTheme.TEXT_MUTED);

        JPanel left = new JPanel(new GridLayout(2, 1, 0, 2));
        left.setOpaque(false);
        left.add(titleLabel);
        left.add(turnLabel);

        alertBadge.setFont(UiTheme.FONT_SMALL);
        alertBadge.setOpaque(true);
        alertBadge.setBackground(new Color(16, 65, 48));
        alertBadge.setForeground(UiTheme.ACCENT_EMERALD);
        alertBadge.setBorder(new EmptyBorder(4, 10, 4, 10));

        header.add(left, BorderLayout.WEST);
        header.add(alertBadge, BorderLayout.EAST);
        return header;
    }

    private JPanel createBody() {
        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setBackground(UiTheme.BG_VOID);
        body.setBorder(new EmptyBorder(12, 12, 12, 12));

        // KPI Row
        JPanel kpiRow = new JPanel(new GridLayout(1, 3, 8, 0));
        kpiRow.setOpaque(false);
        kpiRow.add(createKpiCard("Admis ici", admittedCountLbl, UiTheme.ACCENT_EMERALD));
        kpiRow.add(createKpiCard("En approche", incomingCountLbl, UiTheme.ACCENT_CYAN));
        kpiRow.add(createKpiCard("Feu le + proche", fireDistLbl, UiTheme.ACCENT_AMBER));
        body.add(kpiRow, BorderLayout.NORTH);

        // Two stacked lists: Incoming & Admitted
        JPanel listsPanel = new JPanel(new GridLayout(2, 1, 0, 10));
        listsPanel.setOpaque(false);

        incomingListPanel.setLayout(new BoxLayout(incomingListPanel, BoxLayout.Y_AXIS));
        incomingListPanel.setBackground(UiTheme.BG_SURFACE);
        JScrollPane incomingScroll = new JScrollPane(incomingListPanel);
        UiTheme.styleScrollPane(incomingScroll);
        incomingScroll.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UiTheme.BORDER_SUBTLE, 1),
                "Évacuations en route vers cet hôpital",
                0, 0, UiTheme.FONT_UI_BOLD, UiTheme.TEXT_MUTED
        ));

        admittedListPanel.setLayout(new BoxLayout(admittedListPanel, BoxLayout.Y_AXIS));
        admittedListPanel.setBackground(UiTheme.BG_SURFACE);
        JScrollPane admittedScroll = new JScrollPane(admittedListPanel);
        UiTheme.styleScrollPane(admittedScroll);
        admittedScroll.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UiTheme.BORDER_SUBTLE, 1),
                "Victimes secourues & admises",
                0, 0, UiTheme.FONT_UI_BOLD, UiTheme.TEXT_MUTED
        ));

        listsPanel.add(incomingScroll);
        listsPanel.add(admittedScroll);
        body.add(listsPanel, BorderLayout.CENTER);

        return body;
    }

    private JPanel createKpiCard(String label, JLabel valueLbl, Color accent) {
        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(UiTheme.BG_CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiTheme.BORDER_SUBTLE, 1),
                new EmptyBorder(8, 8, 8, 8)
        ));

        valueLbl.setFont(UiTheme.FONT_KPI);
        valueLbl.setForeground(accent);

        JLabel title = new JLabel(label, SwingConstants.CENTER);
        title.setFont(UiTheme.FONT_SMALL);
        title.setForeground(UiTheme.TEXT_MUTED);

        card.add(valueLbl, BorderLayout.CENTER);
        card.add(title, BorderLayout.SOUTH);
        return card;
    }

    public void updateSnapshot(SimulationSnapshot snapshot) {
        if (snapshot == null || snapshot.gridCopy == null) return;

        List<Position> hospitals = new ArrayList<>();
        for (int y = 0; y < snapshot.height; y++) {
            for (int x = 0; x < snapshot.width; x++) {
                if (snapshot.gridCopy[y][x] == CellType.HOSPITAL) {
                    hospitals.add(new Position(x, y));
                }
            }
        }

        if (hospitalIndex >= hospitals.size()) return;
        Position myPos = hospitals.get(hospitalIndex);

        titleLabel.setText("Hôpital #" + (hospitalIndex + 1) + "  " + myPos);
        turnLabel.setText("Tour " + snapshot.turn + " / " + snapshot.maxTurns);

        int nearestFire = Integer.MAX_VALUE;
        if (snapshot.activeFires != null) {
            for (Position f : snapshot.activeFires) {
                int d = Math.abs(f.getX() - myPos.getX()) + Math.abs(f.getY() - myPos.getY());
                if (d < nearestFire) nearestFire = d;
            }
        }
        fireDistLbl.setText(nearestFire == Integer.MAX_VALUE ? "Aucun" : nearestFire + " cases");
        if (nearestFire <= 3) {
            alertBadge.setText("ALERTE FEU PROCHE");
            alertBadge.setBackground(UiTheme.ACCENT_CRIMSON);
            alertBadge.setForeground(Color.WHITE);
        } else {
            alertBadge.setText("OPÉRATIONNEL");
            alertBadge.setBackground(new Color(16, 65, 48));
            alertBadge.setForeground(UiTheme.ACCENT_EMERALD);
        }

        List<VictimSnapshot> admitted = new ArrayList<>();
        if (snapshot.victims != null) {
            for (VictimSnapshot v : snapshot.victims) {
                if (v.rescued && myPos.equals(v.position)) {
                    admitted.add(v);
                }
            }
        }

        List<AgentSnapshot> incoming = new ArrayList<>();
        if (snapshot.agents != null) {
            for (AgentSnapshot a : snapshot.agents) {
                if ("RESCUER".equalsIgnoreCase(a.role) && a.carryingVictimId > 0 && a.position != null) {
                    Position closest = findClosestHospital(a.position, hospitals);
                    if (myPos.equals(closest)) {
                        incoming.add(a);
                    }
                }
            }
        }

        admittedCountLbl.setText(String.valueOf(admitted.size()));
        incomingCountLbl.setText(String.valueOf(incoming.size()));

        StringBuilder key = new StringBuilder();
        for (VictimSnapshot v : admitted) key.append('A').append(v.id).append(':').append(v.turnRescued).append(';');
        for (AgentSnapshot a : incoming) key.append('I').append(a.name).append(':').append(a.position).append(':').append(a.carryingVictimId).append(';');
        String renderKey = key.toString();
        if (renderKey.equals(lastRenderKey)) return;
        lastRenderKey = renderKey;

        incomingListPanel.removeAll();
        if (incoming.isEmpty()) {
            incomingListPanel.add(createEmptyLabel("Aucune évacuation en approche."));
        } else {
            for (AgentSnapshot a : incoming) {
                int dist = Math.abs(a.position.getX() - myPos.getX()) + Math.abs(a.position.getY() - myPos.getY());
                JPanel row = createRowCard(
                        a.name + "  " + a.position,
                        "Victime #" + a.carryingVictimId + " • " + dist + " cases",
                        GridPanel.RESCUER_COLORS[a.colorIndex % GridPanel.RESCUER_COLORS.length],
                        UiTheme.ACCENT_CYAN
                );
                incomingListPanel.add(row);
                incomingListPanel.add(Box.createVerticalStrut(4));
            }
        }
        incomingListPanel.revalidate();
        incomingListPanel.repaint();

        admittedListPanel.removeAll();
        if (admitted.isEmpty()) {
            admittedListPanel.add(createEmptyLabel("Aucune victime admise pour l'instant."));
        } else {
            for (VictimSnapshot v : admitted) {
                JPanel row = createRowCard(
                        "Victime #" + v.id,
                        "Secourue au tour " + v.turnRescued,
                        UiTheme.TEXT_PRIMARY,
                        UiTheme.ACCENT_EMERALD
                );
                admittedListPanel.add(row);
                admittedListPanel.add(Box.createVerticalStrut(4));
            }
        }
        admittedListPanel.revalidate();
        admittedListPanel.repaint();
    }

    private Position findClosestHospital(Position from, List<Position> hospitals) {
        Position best = null;
        int bestDist = Integer.MAX_VALUE;
        for (Position h : hospitals) {
            int d = Math.abs(h.getX() - from.getX()) + Math.abs(h.getY() - from.getY());
            if (d < bestDist) {
                bestDist = d;
                best = h;
            }
        }
        return best;
    }

    private JLabel createEmptyLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(UiTheme.FONT_SMALL);
        lbl.setForeground(UiTheme.TEXT_MUTED);
        lbl.setBorder(new EmptyBorder(8, 8, 8, 8));
        return lbl;
    }

    private JPanel createRowCard(String leftText, String rightText, Color leftColor, Color rightColor) {
        JPanel card = new JPanel(new BorderLayout(8, 2));
        card.setOpaque(true);
        card.setBackground(UiTheme.BG_VOID);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiTheme.BORDER_SUBTLE, 1),
                new EmptyBorder(6, 8, 6, 8)
        ));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

        JLabel left = new JLabel(leftText);
        left.setFont(UiTheme.FONT_UI_BOLD);
        left.setForeground(leftColor);

        JLabel right = new JLabel(rightText);
        right.setFont(UiTheme.FONT_SMALL);
        right.setForeground(rightColor);

        card.add(left, BorderLayout.WEST);
        card.add(right, BorderLayout.EAST);
        return card;
    }
}
