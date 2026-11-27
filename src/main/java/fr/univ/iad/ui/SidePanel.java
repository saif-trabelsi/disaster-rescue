package fr.univ.iad.ui;

import fr.univ.iad.agentic.LlmAgenticEngine;
import fr.univ.iad.agentic.TacticalAdvicePayload;
import fr.univ.iad.agentic.TacticalAdviceRequest;
import fr.univ.iad.agents.CommandCenterAgent;
import fr.univ.iad.agents.CommandCenterAgent.Strategy;
import fr.univ.iad.agents.TacticalAdvisorAgent;
import fr.univ.iad.comm.SimulationEvent;
import fr.univ.iad.core.SimulationSnapshot;
import fr.univ.iad.core.SimulationSnapshot.AgentSnapshot;
import fr.univ.iad.core.SimulationSnapshot.AuctionRecord;
import fr.univ.iad.core.SimulationSnapshot.KnownVictimSnapshot;
import fr.univ.iad.core.SimulationSnapshot.VictimSnapshot;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.*;
import java.util.List;

/**
 * Streamlined, intuitive Side Panel for Disaster Rescue MAS.
 * Provides both a crystal-clear Simplified Overview for non-experts
 * and detailed technical tabs for deep multi-agent inspection.
 */
public class SidePanel extends JPanel {
    private static final long serialVersionUID = 1L;

    // Mode: Simple (clean cards, human language) vs Expert (full raw tables & logs)
    private boolean simpleMode = true;

    // Card 1: Mission Status KPIs
    private final JLabel rescuedNum = new JLabel("0", SwingConstants.CENTER);
    private final JLabel remainingNum = new JLabel("9", SwingConstants.CENTER);
    private final JLabel lostNum = new JLabel("0", SwingConstants.CENTER);
    private final JLabel scoreNum = new JLabel("0 pts", SwingConstants.CENTER);
    private final JProgressBar exploredBar = new JProgressBar(0, 100);
    private final JProgressBar turnBar = new JProgressBar(0, 200);

    // Card 2: Mission Situation / Strategy Banner
    private final JLabel strategyBadge = new JLabel("EXPLORATION", SwingConstants.CENTER);
    private final JLabel strategyReasonLabel = new JLabel("Recherche aérienne et terrestre des survivants...");

    // Main Tabbed Pane
    private final JTabbedPane detailTabs = new JTabbedPane();

    // --- SIMPLE MODE COMPONENTS ---
    private final JPanel simpleVictimsContainer = new JPanel();
    private final JPanel simpleTeamContainer = new JPanel();
    private final JTextArea simpleAdvisorBriefing = new JTextArea(3, 20);
    private final JButton simpleConsultAdvisorBtn = new JButton("⚡ Demander un conseil IA immédiat");

    // --- RECENT STORY LOG (SIMPLE) ---
    private final JPanel bottomPanel = new JPanel(new CardLayout());
    private final DefaultListModel<String> storyLogModel = new DefaultListModel<>();
    private final JList<String> storyListView = new JList<>(storyLogModel);
    private final List<String> keyStoryEvents = new ArrayList<>();

    // --- EXPERT MODE COMPONENTS ---
    // Tables
    private final DefaultTableModel urgencyTableModel = new DefaultTableModel(
            new Object[]{"ID", "Pos", "Dist Feu", "Urgence", "Assigné", "Statut"}, 0
    ) {
        @Override
        public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable urgencyTable = new JTable(urgencyTableModel);

    private final DefaultTableModel victimsTableModel = new DefaultTableModel(
            new Object[]{"ID", "Position", "Statut", "Sauveteur", "En danger"}, 0
    ) {
        @Override
        public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable victimsTable = new JTable(victimsTableModel);

    // Team Roster (Detailed)
    private final JPanel detailedTeamContainer = new JPanel();

    // Contract Net Live View
    private final JLabel cnetStepLabel = new JLabel("CFP ➔ Offres ➔ Évaluation ➔ Attribution");
    private final JTextArea cnetDetailsArea = new JTextArea(4, 25);
    private AuctionRecord lastAuction = null;

    // Full Technical Event Log with Filters & Raw ACL
    private final List<SimulationEvent> allEvents = new ArrayList<>();
    private final DefaultListModel<String> formattedEventsModel = new DefaultListModel<>();
    private final JList<String> eventListView = new JList<>(formattedEventsModel);
    private String currentFilter = "ALL";
    private boolean rawAclEnabled = false;

    // Tactical AI Advisor (Agentic Supervisor)
    private final JLabel advisorStatusBadge = new JLabel("OFFLINE (Agentic Engine)", SwingConstants.CENTER);
    private final JLabel advisorLatencyLabel = new JLabel("Prêt");
    private final JTextArea advisorBriefingArea = new JTextArea(3, 25);
    private final JTextArea advisorCotArea = new JTextArea(8, 25);
    private final JButton consultAdvisorBtn = new JButton("⚡ Consulter le Conseiller IA (Audit Tactique)");
    private SimulationSnapshot lastSnapshot = null;

    // Callback when user clicks a victim in cards or tables
    public interface VictimSelectCallback {
        void onVictimSelected(int victimId);
    }
    private VictimSelectCallback victimSelectCallback;

    public SidePanel() {
        setPreferredSize(new Dimension(460, 800));
        setLayout(new BorderLayout(4, 4));
        setBackground(new Color(245, 247, 250));
        setBorder(new EmptyBorder(6, 6, 6, 6));

        // North: Mission Status KPIs & Situation Banner
        JPanel topPanel = new JPanel();
        topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));
        topPanel.setOpaque(false);
        topPanel.add(createMissionStatusCard());
        topPanel.add(Box.createVerticalStrut(4));
        topPanel.add(createStrategyHeaderCard());
        add(topPanel, BorderLayout.NORTH);

        // Center: Tabbed Detail Views
        detailTabs.setFont(new Font("SansSerif", Font.BOLD, 11));

        // Tab 0: Simple Overview (Default active)
        detailTabs.addTab("🌟 Vue d'Ensemble", createSimpleOverviewTab());

        // Tab 1: Detailed Data Tables (Expert)
        detailTabs.addTab("📋 Registre & Urgences", createCombinedVictimsCard());

        // Tab 2: Detailed Team Roster
        detailTabs.addTab("🚒 Flotte de Secours", createTeamRosterCard());

        // Tab 3: Contract Net Live View
        detailTabs.addTab("🤝 Enchères C-Net", createContractNetCard());

        // Tab 4: AI Advisor Detailed View
        detailTabs.addTab("🤖 Conseiller IA", createAdvisorCard());

        // Tab 5: Technical FIPA-ACL Log
        detailTabs.addTab("📜 Journal FIPA-ACL", createFullEventLogTab());

        add(detailTabs, BorderLayout.CENTER);

        // South: Adaptive Bottom Panel (Compact Story Log in Simple Mode, Full Log in Expert Mode)
        bottomPanel.setOpaque(false);
        bottomPanel.add(createCompactStoryLogPanel(), "SIMPLE");
        bottomPanel.add(createFullBottomLogPanel(), "EXPERT");
        add(bottomPanel, BorderLayout.SOUTH);

        // Initial mode
        setSimpleMode(true);
    }

    public void setVictimSelectCallback(VictimSelectCallback callback) {
        this.victimSelectCallback = callback;
    }

    public void setSimpleMode(boolean simple) {
        this.simpleMode = simple;
        CardLayout cl = (CardLayout) bottomPanel.getLayout();
        if (simple) {
            cl.show(bottomPanel, "SIMPLE");
            detailTabs.setSelectedIndex(0); // Switch to simple overview
        } else {
            cl.show(bottomPanel, "EXPERT");
            detailTabs.setSelectedIndex(1); // Switch to detailed tables
        }
        revalidate();
        repaint();
    }

    public boolean isSimpleMode() {
        return simpleMode;
    }

    // =========================================================================
    // HEADER CARDS
    // =========================================================================

    private JPanel createMissionStatusCard() {
        JPanel card = new JPanel(new BorderLayout(4, 4));
        card.setBorder(createCardBorder("Statut Global de la Mission"));
        card.setBackground(Color.WHITE);

        // 4 KPI Counters Grid (Sauvés, En attente, Perdus, Score)
        JPanel counters = new JPanel(new GridLayout(1, 4, 6, 2));
        counters.setOpaque(false);

        counters.add(createKpiBox("Sauvés", rescuedNum, new Color(39, 174, 96)));
        counters.add(createKpiBox("En Attente", remainingNum, new Color(230, 126, 34)));
        counters.add(createKpiBox("Perdus", lostNum, new Color(192, 57, 43)));
        counters.add(createKpiBox("Score", scoreNum, new Color(41, 128, 185)));

        // Progress bars (Explored %, Turn %)
        JPanel bars = new JPanel(new GridLayout(2, 1, 2, 2));
        bars.setOpaque(false);

        JPanel expRow = new JPanel(new BorderLayout(6, 0));
        expRow.setOpaque(false);
        JLabel expLbl = new JLabel("Zone explorée :");
        expLbl.setFont(new Font("SansSerif", Font.PLAIN, 10));
        expRow.add(expLbl, BorderLayout.WEST);
        exploredBar.setStringPainted(true);
        exploredBar.setFont(new Font("SansSerif", Font.BOLD, 10));
        exploredBar.setForeground(new Color(41, 128, 185));
        expRow.add(exploredBar, BorderLayout.CENTER);
        bars.add(expRow);

        JPanel turnRow = new JPanel(new BorderLayout(6, 0));
        turnRow.setOpaque(false);
        JLabel turnLbl = new JLabel("Progression :");
        turnLbl.setFont(new Font("SansSerif", Font.PLAIN, 10));
        turnRow.add(turnLbl, BorderLayout.WEST);
        turnBar.setStringPainted(true);
        turnBar.setFont(new Font("SansSerif", Font.BOLD, 10));
        turnBar.setForeground(new Color(52, 73, 94));
        turnRow.add(turnBar, BorderLayout.CENTER);
        bars.add(turnRow);

        card.add(counters, BorderLayout.NORTH);
        card.add(bars, BorderLayout.SOUTH);
        return card;
    }

    private JPanel createKpiBox(String title, JLabel valueLabel, Color valueColor) {
        JPanel box = new JPanel(new BorderLayout(1, 1));
        box.setBackground(new Color(248, 249, 251));
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(230, 233, 240)),
                new EmptyBorder(3, 4, 3, 4)
        ));

        JLabel titleLbl = new JLabel(title, SwingConstants.CENTER);
        titleLbl.setFont(new Font("SansSerif", Font.PLAIN, 9));
        titleLbl.setForeground(new Color(110, 115, 125));

        valueLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        valueLabel.setForeground(valueColor);

        box.add(titleLbl, BorderLayout.NORTH);
        box.add(valueLabel, BorderLayout.CENTER);
        return box;
    }

    private JPanel createStrategyHeaderCard() {
        JPanel card = new JPanel(new BorderLayout(8, 2));
        card.setBorder(createCardBorder("Situation Opérationnelle"));
        card.setBackground(Color.WHITE);

        strategyBadge.setOpaque(true);
        strategyBadge.setBackground(new Color(41, 128, 185));
        strategyBadge.setForeground(Color.WHITE);
        strategyBadge.setFont(new Font("SansSerif", Font.BOLD, 11));
        strategyBadge.setBorder(new EmptyBorder(3, 8, 3, 8));

        strategyReasonLabel.setFont(new Font("SansSerif", Font.PLAIN, 10));
        strategyReasonLabel.setForeground(new Color(60, 65, 75));

        card.add(strategyBadge, BorderLayout.WEST);
        card.add(strategyReasonLabel, BorderLayout.CENTER);
        return card;
    }

    // =========================================================================
    // TAB 0: VUE SYNTHÉTIQUE (SIMPLE MODE)
    // =========================================================================

    private JScrollPane createSimpleOverviewTab() {
        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setOpaque(false);
        mainPanel.setBorder(new EmptyBorder(4, 4, 4, 4));

        // 1. Synthèse du Conseiller IA (En évidence)
        JPanel advisorCard = new JPanel(new BorderLayout(4, 4));
        advisorCard.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(241, 196, 15), 1),
                "🤖 Recommandation Tactique du Conseiller IA", TitledBorder.LEFT, TitledBorder.TOP,
                new Font("SansSerif", Font.BOLD, 10), new Color(125, 102, 8)
        ));
        advisorCard.setBackground(new Color(254, 250, 236));

        simpleAdvisorBriefing.setEditable(false);
        simpleAdvisorBriefing.setLineWrap(true);
        simpleAdvisorBriefing.setWrapStyleWord(true);
        simpleAdvisorBriefing.setFont(new Font("SansSerif", Font.BOLD, 10));
        simpleAdvisorBriefing.setBackground(new Color(254, 250, 236));
        simpleAdvisorBriefing.setForeground(new Color(110, 85, 5));
        simpleAdvisorBriefing.setText("Conseiller tactique en attente d'observation.");
        simpleAdvisorBriefing.setBorder(new EmptyBorder(4, 4, 4, 4));

        simpleConsultAdvisorBtn.setFont(new Font("SansSerif", Font.BOLD, 10));
        simpleConsultAdvisorBtn.setBackground(new Color(52, 73, 94));
        simpleConsultAdvisorBtn.setForeground(Color.WHITE);
        simpleConsultAdvisorBtn.setFocusPainted(false);
        simpleConsultAdvisorBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        simpleConsultAdvisorBtn.addActionListener(e -> triggerAdvisorAudit());

        advisorCard.add(simpleAdvisorBriefing, BorderLayout.CENTER);
        advisorCard.add(simpleConsultAdvisorBtn, BorderLayout.SOUTH);
        mainPanel.add(advisorCard);
        mainPanel.add(Box.createVerticalStrut(6));

        // 2. Survivants Connus (Cartes faciles à lire)
        JPanel victimsCard = new JPanel(new BorderLayout(4, 4));
        victimsCard.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(215, 220, 230), 1),
                "👤 Survivants Détectés (Cliquer pour localiser)", TitledBorder.LEFT, TitledBorder.TOP,
                new Font("SansSerif", Font.BOLD, 10), new Color(44, 62, 80)
        ));
        victimsCard.setBackground(Color.WHITE);

        simpleVictimsContainer.setLayout(new BoxLayout(simpleVictimsContainer, BoxLayout.Y_AXIS));
        simpleVictimsContainer.setOpaque(false);
        victimsCard.add(simpleVictimsContainer, BorderLayout.CENTER);
        mainPanel.add(victimsCard);
        mainPanel.add(Box.createVerticalStrut(6));

        // 3. Flotte d'Intervention
        JPanel teamCard = new JPanel(new BorderLayout(4, 4));
        teamCard.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(215, 220, 230), 1),
                "🚒 Véhicules & Drones Actifs", TitledBorder.LEFT, TitledBorder.TOP,
                new Font("SansSerif", Font.BOLD, 10), new Color(44, 62, 80)
        ));
        teamCard.setBackground(Color.WHITE);

        simpleTeamContainer.setLayout(new BoxLayout(simpleTeamContainer, BoxLayout.Y_AXIS));
        simpleTeamContainer.setOpaque(false);
        teamCard.add(simpleTeamContainer, BorderLayout.CENTER);
        mainPanel.add(teamCard);

        JScrollPane scroll = new JScrollPane(mainPanel);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(12);
        return scroll;
    }

    // =========================================================================
    // BOTTOM PANELS (SIMPLE VS EXPERT)
    // =========================================================================

    private JPanel createCompactStoryLogPanel() {
        JPanel card = new JPanel(new BorderLayout(4, 2));
        card.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(215, 220, 230), 1),
                "📢 Dernières Actions de Secours", TitledBorder.LEFT, TitledBorder.TOP,
                new Font("SansSerif", Font.BOLD, 10), new Color(44, 62, 80)
        ));
        card.setBackground(Color.WHITE);
        card.setPreferredSize(new Dimension(440, 115));

        storyListView.setFont(new Font("SansSerif", Font.PLAIN, 10));
        storyListView.setBackground(new Color(250, 252, 255));
        JScrollPane scroll = new JScrollPane(storyListView);
        scroll.setBorder(null);

        JButton viewFullLogBtn = new JButton("Ouvrir le journal technique complet (FIPA-ACL) ➔");
        viewFullLogBtn.setFont(new Font("SansSerif", Font.PLAIN, 9));
        viewFullLogBtn.setFocusPainted(false);
        viewFullLogBtn.setBorder(new EmptyBorder(2, 4, 2, 4));
        viewFullLogBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        viewFullLogBtn.addActionListener(e -> detailTabs.setSelectedIndex(5)); // Switch to FIPA-ACL tab

        card.add(scroll, BorderLayout.CENTER);
        card.add(viewFullLogBtn, BorderLayout.SOUTH);
        return card;
    }

    private JPanel createFullBottomLogPanel() {
        JPanel card = new JPanel(new BorderLayout(4, 2));
        card.setBorder(createCardBorder("Journal Technique FIPA-ACL (Temps Réel)"));
        card.setBackground(Color.WHITE);
        card.setPreferredSize(new Dimension(440, 175));

        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 1));
        filterBar.setOpaque(false);

        String[] chips = {"ALL", "Victims", "Fire", "Strategy", "C-Net"};
        for (String chip : chips) {
            JButton btn = new JButton(chip);
            btn.setFont(new Font("SansSerif", Font.PLAIN, 9));
            btn.setMargin(new Insets(1, 4, 1, 4));
            btn.addActionListener(e -> {
                currentFilter = chip;
                applyEventFilter();
            });
            filterBar.add(btn);
        }

        JCheckBox rawToggle = new JCheckBox("Raw ACL", rawAclEnabled);
        rawToggle.setFont(new Font("SansSerif", Font.PLAIN, 9));
        rawToggle.setOpaque(false);
        rawToggle.addActionListener(e -> {
            rawAclEnabled = rawToggle.isSelected();
            applyEventFilter();
        });
        filterBar.add(rawToggle);

        JScrollPane scroll = new JScrollPane(eventListView);
        scroll.setBorder(null);

        card.add(filterBar, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel createFullEventLogTab() {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(6, 6, 6, 6));

        JTextArea info = new JTextArea("Ce journal trace l'intégralité des messages FIPA-ACL échangés entre les agents JADE :\n"
                + "• INFORM (Perceptions & Alertes Drones)\n"
                + "• CFP / PROPOSE / ACCEPT / REJECT (Négociation Contract Net)\n"
                + "• REQUEST / INFORM (Supervision par Conseiller IA)");
        info.setEditable(false);
        info.setFont(new Font("SansSerif", Font.ITALIC, 10));
        info.setBackground(new Color(240, 245, 252));
        info.setBorder(new EmptyBorder(4, 6, 4, 6));

        JScrollPane scroll = new JScrollPane(new JList<>(formattedEventsModel));
        panel.add(info, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    // =========================================================================
    // EXPERT TABS
    // =========================================================================

    private JPanel createCombinedVictimsCard() {
        JPanel panel = new JPanel(new GridLayout(2, 1, 4, 4));
        panel.setOpaque(false);

        // Subcard 1: Command Center Urgency Table
        JPanel urgencyCard = new JPanel(new BorderLayout(2, 2));
        urgencyCard.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(220, 225, 235)),
                "File d'Attente d'Urgence (Command Center)", TitledBorder.LEFT, TitledBorder.TOP,
                new Font("SansSerif", Font.BOLD, 10), new Color(50, 60, 75)
        ));
        urgencyCard.setBackground(Color.WHITE);
        urgencyTable.setFont(new Font("SansSerif", Font.PLAIN, 10));
        urgencyTable.setRowHeight(18);
        JScrollPane urgScroll = new JScrollPane(urgencyTable);
        urgScroll.setBorder(null);
        urgencyCard.add(urgScroll, BorderLayout.CENTER);

        // Subcard 2: Victims Registry Table
        JPanel victimsCard = new JPanel(new BorderLayout(2, 2));
        victimsCard.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(220, 225, 235)),
                "Registre des Victimes (Cliquer pour localiser)", TitledBorder.LEFT, TitledBorder.TOP,
                new Font("SansSerif", Font.BOLD, 10), new Color(50, 60, 75)
        ));
        victimsCard.setBackground(Color.WHITE);
        victimsTable.setFont(new Font("SansSerif", Font.PLAIN, 10));
        victimsTable.setRowHeight(18);
        victimsTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && victimsTable.getSelectedRow() >= 0) {
                int row = victimsTable.getSelectedRow();
                Object idObj = victimsTableModel.getValueAt(row, 0);
                if (idObj instanceof Integer && victimSelectCallback != null) {
                    victimSelectCallback.onVictimSelected((Integer) idObj);
                }
            }
        });
        JScrollPane vicScroll = new JScrollPane(victimsTable);
        vicScroll.setBorder(null);
        victimsCard.add(vicScroll, BorderLayout.CENTER);

        panel.add(urgencyCard);
        panel.add(victimsCard);
        return panel;
    }

    private JPanel createTeamRosterCard() {
        JPanel card = new JPanel(new BorderLayout(4, 4));
        card.setBorder(createCardBorder("Roster Détaillé des Agents"));
        card.setBackground(Color.WHITE);

        detailedTeamContainer.setLayout(new BoxLayout(detailedTeamContainer, BoxLayout.Y_AXIS));
        detailedTeamContainer.setOpaque(false);

        JScrollPane scroll = new JScrollPane(detailedTeamContainer);
        scroll.setBorder(null);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel createContractNetCard() {
        JPanel card = new JPanel(new BorderLayout(4, 4));
        card.setBorder(createCardBorder("Négociation d'Enchères FIPA Contract Net"));
        card.setBackground(Color.WHITE);

        cnetStepLabel.setFont(new Font("SansSerif", Font.BOLD, 10));
        cnetStepLabel.setForeground(new Color(41, 128, 185));
        card.add(cnetStepLabel, BorderLayout.NORTH);

        cnetDetailsArea.setEditable(false);
        cnetDetailsArea.setFont(new Font("Monospaced", Font.PLAIN, 10));
        cnetDetailsArea.setBackground(new Color(248, 249, 251));
        cnetDetailsArea.setText("Aucune enchère active dans ce tour.");
        card.add(new JScrollPane(cnetDetailsArea), BorderLayout.CENTER);

        return card;
    }

    private JPanel createAdvisorCard() {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(4, 4, 4, 4));

        JPanel topHeader = new JPanel(new BorderLayout(4, 2));
        topHeader.setOpaque(false);
        advisorStatusBadge.setOpaque(true);
        advisorStatusBadge.setBackground(new Color(39, 174, 96));
        advisorStatusBadge.setForeground(Color.WHITE);
        advisorStatusBadge.setFont(new Font("SansSerif", Font.BOLD, 10));
        advisorStatusBadge.setBorder(new EmptyBorder(2, 6, 2, 6));

        advisorLatencyLabel.setFont(new Font("SansSerif", Font.ITALIC, 10));
        advisorLatencyLabel.setForeground(new Color(100, 105, 115));

        topHeader.add(advisorStatusBadge, BorderLayout.WEST);
        topHeader.add(advisorLatencyLabel, BorderLayout.EAST);

        JPanel centerPanel = new JPanel(new BorderLayout(4, 4));
        centerPanel.setOpaque(false);

        advisorBriefingArea.setEditable(false);
        advisorBriefingArea.setLineWrap(true);
        advisorBriefingArea.setWrapStyleWord(true);
        advisorBriefingArea.setFont(new Font("SansSerif", Font.BOLD, 10));
        advisorBriefingArea.setBackground(new Color(254, 249, 231));
        advisorBriefingArea.setForeground(new Color(125, 102, 8));
        advisorBriefingArea.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(241, 196, 15), 1),
                new EmptyBorder(4, 6, 4, 6)
        ));
        advisorBriefingArea.setText("Superviseur Agentique en veille.\nCliquez ci-dessous pour déclencher un audit tactique.");

        advisorCotArea.setEditable(false);
        advisorCotArea.setFont(new Font("Monospaced", Font.PLAIN, 10));
        advisorCotArea.setBackground(new Color(30, 30, 30));
        advisorCotArea.setForeground(new Color(78, 201, 176));
        JScrollPane cotScroll = new JScrollPane(advisorCotArea);
        cotScroll.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(180, 185, 195)),
                "Chain-of-Thought & Outils Invoqués",
                TitledBorder.LEFT, TitledBorder.TOP,
                new Font("SansSerif", Font.BOLD, 10),
                new Color(60, 65, 75)
        ));

        centerPanel.add(advisorBriefingArea, BorderLayout.NORTH);
        centerPanel.add(cotScroll, BorderLayout.CENTER);

        consultAdvisorBtn.setFont(new Font("SansSerif", Font.BOLD, 11));
        consultAdvisorBtn.setBackground(new Color(52, 73, 94));
        consultAdvisorBtn.setForeground(Color.WHITE);
        consultAdvisorBtn.setFocusPainted(false);
        consultAdvisorBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        consultAdvisorBtn.addActionListener(e -> triggerAdvisorAudit());

        panel.add(topHeader, BorderLayout.NORTH);
        panel.add(centerPanel, BorderLayout.CENTER);
        panel.add(consultAdvisorBtn, BorderLayout.SOUTH);
        return panel;
    }

    private TitledBorder createCardBorder(String title) {
        return BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(215, 220, 230), 1, true),
                title, TitledBorder.LEFT, TitledBorder.TOP,
                new Font("SansSerif", Font.BOLD, 11), new Color(44, 62, 80)
        );
    }

    // =========================================================================
    // SNAPSHOT UPDATES
    // =========================================================================

    public void updateSnapshot(SimulationSnapshot snapshot) {
        if (snapshot == null) return;
        this.lastSnapshot = snapshot;

        // 1. Mission Status KPIs
        rescuedNum.setText(String.valueOf(snapshot.victimsRescued));
        lostNum.setText(String.valueOf(snapshot.victimsLost));
        int remaining = snapshot.totalVictims - snapshot.victimsRescued - snapshot.victimsLost;
        remainingNum.setText(String.valueOf(Math.max(0, remaining)));
        scoreNum.setText(snapshot.score + " pts");

        int expPct = (int) Math.round(snapshot.mapExploredPercentage);
        exploredBar.setValue(expPct);
        exploredBar.setString(String.format("%.1f%%", snapshot.mapExploredPercentage));

        turnBar.setMaximum(snapshot.maxTurns);
        turnBar.setValue(snapshot.turn);
        turnBar.setString("Tour " + snapshot.turn + " / " + snapshot.maxTurns);

        // 2. Command Center Strategy Banner
        Strategy strat = snapshot.strategy != null ? snapshot.strategy : Strategy.EXPLORE;
        if (strat == Strategy.EMERGENCY) {
            strategyBadge.setText("🚨 URGENCE FEU");
            strategyBadge.setBackground(new Color(192, 57, 43));
            strategyReasonLabel.setText("Victime menacée par les flammes ! Réaffectation prioritaire.");
        } else if (strat == Strategy.RESCUE) {
            strategyBadge.setText("🚒 SAUVETAGE EN COURS");
            strategyBadge.setBackground(new Color(230, 126, 34));
            strategyReasonLabel.setText("Victimes repérées : évacuation en cours vers les hôpitaux.");
        } else {
            strategyBadge.setText("🧭 EXPLORATION");
            strategyBadge.setBackground(new Color(41, 128, 185));
            strategyReasonLabel.setText("Reconnaissance aérienne et terrestre pour localiser les survivants.");
        }

        // 3. Update Simple Overview (Survivors list & Team cards)
        updateSimpleVictimsList(snapshot);
        updateSimpleTeamList(snapshot.agents);

        // 4. Update Detailed Tables
        urgencyTableModel.setRowCount(0);
        for (KnownVictimSnapshot kv : snapshot.knownVictims) {
            urgencyTableModel.addRow(new Object[]{
                    "#" + kv.id, kv.position, kv.distanceToFire,
                    String.format("%.1f", kv.urgency),
                    kv.assignedRescuer != null ? kv.assignedRescuer : "Aucun",
                    kv.status
            });
        }

        victimsTableModel.setRowCount(0);
        for (VictimSnapshot v : snapshot.victims) {
            String status = v.rescued ? "SECOURUE" : (v.lost ? "PERDUE" : (v.carried ? "TRANSPORTÉE" : (v.discovered ? "REPÉRÉE" : "CACHÉE")));
            victimsTableModel.addRow(new Object[]{
                    v.id, v.position, status,
                    v.carriedBy != null ? v.carriedBy : "-",
                    v.threatened ? "OUI ⚠️" : "Non"
            });
        }

        // 5. Update Detailed Team Roster
        updateDetailedTeamRoster(snapshot.agents);

        // 6. Contract Net View
        if (snapshot.recentAuctions != null && !snapshot.recentAuctions.isEmpty()) {
            lastAuction = snapshot.recentAuctions.get(snapshot.recentAuctions.size() - 1);
        }
        if (lastAuction != null) {
            cnetDetailsArea.setText("Dernière enchère pour " + lastAuction.taskId + " (Victime #" + lastAuction.victimId + "):\n"
                    + "Gagnant : " + lastAuction.winner + " (Offre: " + String.format("%.1f", lastAuction.winningBid) + ")\n"
                    + "Offres reçues : " + lastAuction.bids);
        } else {
            cnetDetailsArea.setText("Aucune enchère en cours.\nEn attente de repérage de victimes...");
        }
    }

    private void updateSimpleVictimsList(SimulationSnapshot snapshot) {
        simpleVictimsContainer.removeAll();

        int knownCount = 0;
        for (VictimSnapshot v : snapshot.victims) {
            if (!v.discovered && !v.rescued && !v.lost) continue;
            knownCount++;

            JPanel card = new JPanel(new BorderLayout(6, 2));
            card.setOpaque(true);
            card.setBackground(v.threatened ? new Color(254, 237, 236) : new Color(248, 250, 252));
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(v.threatened ? new Color(231, 76, 60) : new Color(225, 230, 238), 1, true),
                    new EmptyBorder(4, 6, 4, 6)
            ));
            card.setCursor(new Cursor(Cursor.HAND_CURSOR));

            int vid = v.id;
            card.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    if (victimSelectCallback != null) {
                        victimSelectCallback.onVictimSelected(vid);
                    }
                }
            });

            JLabel title = new JLabel("Survivant #" + v.id + " en " + v.position);
            title.setFont(new Font("SansSerif", Font.BOLD, 10));

            JLabel statusBadge = new JLabel();
            statusBadge.setFont(new Font("SansSerif", Font.BOLD, 9));
            statusBadge.setOpaque(true);
            statusBadge.setBorder(new EmptyBorder(1, 5, 1, 5));

            if (v.rescued) {
                statusBadge.setText("✅ Secourue");
                statusBadge.setBackground(new Color(230, 245, 235));
                statusBadge.setForeground(new Color(39, 174, 96));
            } else if (v.lost) {
                statusBadge.setText("❌ Perdue");
                statusBadge.setBackground(new Color(250, 230, 230));
                statusBadge.setForeground(new Color(192, 57, 43));
            } else if (v.carried) {
                statusBadge.setText("🚑 Par " + (v.carriedBy != null ? v.carriedBy : "Sauveteur"));
                statusBadge.setBackground(new Color(235, 243, 250));
                statusBadge.setForeground(new Color(41, 128, 185));
            } else if (v.threatened) {
                statusBadge.setText("⚠️ EN DANGER !");
                statusBadge.setBackground(new Color(231, 76, 60));
                statusBadge.setForeground(Color.WHITE);
            } else {
                statusBadge.setText("🟡 En attente");
                statusBadge.setBackground(new Color(254, 245, 231));
                statusBadge.setForeground(new Color(211, 84, 0));
            }

            card.add(title, BorderLayout.WEST);
            card.add(statusBadge, BorderLayout.EAST);
            simpleVictimsContainer.add(card);
            simpleVictimsContainer.add(Box.createVerticalStrut(3));
        }

        int hiddenRemaining = snapshot.totalVictims - knownCount;
        if (hiddenRemaining > 0) {
            JLabel hiddenLbl = new JLabel("🔍 " + hiddenRemaining + " autre(s) victime(s) encore non localisée(s)...");
            hiddenLbl.setFont(new Font("SansSerif", Font.ITALIC, 10));
            hiddenLbl.setForeground(new Color(120, 125, 135));
            hiddenLbl.setBorder(new EmptyBorder(4, 4, 4, 4));
            simpleVictimsContainer.add(hiddenLbl);
        }

        simpleVictimsContainer.revalidate();
        simpleVictimsContainer.repaint();
    }

    private void updateSimpleTeamList(List<AgentSnapshot> agents) {
        simpleTeamContainer.removeAll();
        if (agents == null) return;

        for (AgentSnapshot a : agents) {
            if ("COMMAND".equalsIgnoreCase(a.role)) continue; // Command center is shown in header

            JPanel row = new JPanel(new BorderLayout(6, 2));
            row.setOpaque(false);
            row.setBorder(new EmptyBorder(2, 4, 2, 4));

            JLabel nameLbl = new JLabel();
            nameLbl.setFont(new Font("SansSerif", Font.BOLD, 10));
            if ("RESCUER".equalsIgnoreCase(a.role)) {
                nameLbl.setText("🚒 " + a.name);
                nameLbl.setForeground(GridPanel.RESCUER_COLORS[a.colorIndex % GridPanel.RESCUER_COLORS.length]);
            } else {
                nameLbl.setText("🛸 " + a.name);
                nameLbl.setForeground(GridPanel.DRONE_COLOR);
            }

            String state = a.currentIntention != null ? a.currentIntention : a.activeRule;
            if (state == null || state.isBlank()) state = "En veille";
            // Translate common intentions to friendly French
            if (state.contains("GO_TO_VICTIM")) state = "En route vers victime";
            else if (state.contains("DELIVER_TO_HOSPITAL")) state = "Évacuation vers hôpital";
            else if (state.contains("EXPLORE") || state.contains("Wander")) state = "Exploration / Patrouille";
            else if (state.contains("Avoid Fire")) state = "Contournement du feu";

            JLabel stateLbl = new JLabel(state);
            stateLbl.setFont(new Font("SansSerif", Font.PLAIN, 10));
            stateLbl.setForeground(new Color(60, 65, 75));

            row.add(nameLbl, BorderLayout.WEST);
            row.add(stateLbl, BorderLayout.CENTER);
            simpleTeamContainer.add(row);
        }

        simpleTeamContainer.revalidate();
        simpleTeamContainer.repaint();
    }

    private void updateDetailedTeamRoster(List<AgentSnapshot> agents) {
        detailedTeamContainer.removeAll();
        if (agents == null) return;

        for (AgentSnapshot a : agents) {
            JPanel row = new JPanel(new BorderLayout(4, 2));
            row.setOpaque(false);
            row.setBorder(new EmptyBorder(2, 2, 2, 2));

            JLabel nameLbl = new JLabel(a.name + " [" + a.role + "]");
            nameLbl.setFont(new Font("SansSerif", Font.BOLD, 10));
            if ("RESCUER".equalsIgnoreCase(a.role)) {
                nameLbl.setForeground(GridPanel.RESCUER_COLORS[a.colorIndex % GridPanel.RESCUER_COLORS.length]);
            } else if ("COMMAND".equalsIgnoreCase(a.role)) {
                nameLbl.setForeground(new Color(41, 128, 185));
            } else {
                nameLbl.setForeground(GridPanel.DRONE_COLOR);
            }

            JLabel descLbl = new JLabel(a.currentIntention != null ? a.currentIntention : a.activeRule);
            descLbl.setFont(new Font("SansSerif", Font.PLAIN, 9));
            descLbl.setForeground(new Color(80, 85, 95));

            row.add(nameLbl, BorderLayout.WEST);
            row.add(descLbl, BorderLayout.CENTER);
            detailedTeamContainer.add(row);
        }
        detailedTeamContainer.revalidate();
        detailedTeamContainer.repaint();
    }

    // =========================================================================
    // EVENT PROCESSING
    // =========================================================================

    public void addSimulationEvent(SimulationEvent event) {
        if (event == null) return;
        allEvents.add(event);

        // Record key story event for simple mode
        String desc = event.getDescription();
        if (event.getType() == SimulationEvent.EventType.VICTIM_RESCUED) {
            addKeyStory("Tour " + event.getTurn() + " : 🟢 Victime secourue et déposée à l'hôpital !");
        } else if (event.getType() == SimulationEvent.EventType.VICTIM_DISCOVERED) {
            addKeyStory("Tour " + event.getTurn() + " : 🟡 Survivant découvert dans les décombres.");
        } else if (event.getType() == SimulationEvent.EventType.VICTIM_LOST) {
            addKeyStory("Tour " + event.getTurn() + " : 🔴 Victime atteinte par les flammes.");
        } else if (event.getType() == SimulationEvent.EventType.STRATEGY_CHANGED) {
            addKeyStory("Tour " + event.getTurn() + " : ⚡ Stratégie générale adaptée : " + desc);
        } else if (desc != null && desc.contains("AWARD")) {
            addKeyStory("Tour " + event.getTurn() + " : 🤝 Mission attribuée par enchère Contract Net.");
        }

        if (event.getType() == SimulationEvent.EventType.TACTICAL_ADVICE_ISSUED && event.getPayload() instanceof TacticalAdvicePayload) {
            displayTacticalAdvice((TacticalAdvicePayload) event.getPayload());
        }
        applyEventFilter();
    }

    private void addKeyStory(String story) {
        keyStoryEvents.add(story);
        if (keyStoryEvents.size() > 5) {
            keyStoryEvents.remove(0);
        }
        storyLogModel.clear();
        for (String s : keyStoryEvents) {
            storyLogModel.addElement(s);
        }
    }

    public void triggerAdvisorAudit() {
        consultAdvisorBtn.setEnabled(false);
        consultAdvisorBtn.setText("⏳ Analyse tactique en cours...");
        simpleConsultAdvisorBtn.setEnabled(false);
        simpleConsultAdvisorBtn.setText("⏳ Analyse en cours...");

        SwingWorker<TacticalAdvicePayload, Void> worker = new SwingWorker<>() {
            @Override
            protected TacticalAdvicePayload doInBackground() {
                TacticalAdviceRequest req = null;
                if (lastSnapshot != null) {
                    req = TacticalAdviceRequest.fromSnapshot(lastSnapshot);
                } else if (CommandCenterAgent.getInstance() != null) {
                    req = CommandCenterAgent.getInstance().buildAdviceRequest();
                }
                if (req == null) return null;

                TacticalAdvisorAgent advisor = TacticalAdvisorAgent.getInstance();
                if (advisor != null) {
                    return advisor.consult(req);
                } else {
                    return LlmAgenticEngine.createOffline().analyze(req);
                }
            }

            @Override
            protected void done() {
                consultAdvisorBtn.setEnabled(true);
                consultAdvisorBtn.setText("⚡ Consulter le Conseiller IA (Audit Tactique)");
                simpleConsultAdvisorBtn.setEnabled(true);
                simpleConsultAdvisorBtn.setText("⚡ Demander un conseil IA immédiat");
                try {
                    TacticalAdvicePayload res = get();
                    if (res != null) {
                        displayTacticalAdvice(res);
                    }
                } catch (Exception ex) {
                    // Ignore
                }
            }
        };
        worker.execute();
    }

    public void displayTacticalAdvice(TacticalAdvicePayload advice) {
        if (advice == null) return;
        advisorStatusBadge.setText(advice.getProvider());
        advisorLatencyLabel.setText(advice.getLatencyMs() + " ms | " + advice.getToolsInvoked().size() + " outils");
        advisorBriefingArea.setText(advice.getNaturalLanguageBriefing());
        advisorCotArea.setText(advice.getChainOfThought());
        advisorCotArea.setCaretPosition(0);

        // Simple briefing view
        simpleAdvisorBriefing.setText(advice.getNaturalLanguageBriefing());
    }

    private void applyEventFilter() {
        formattedEventsModel.clear();
        int start = Math.max(0, allEvents.size() - 60);

        for (int i = start; i < allEvents.size(); i++) {
            SimulationEvent ev = allEvents.get(i);
            boolean match = false;

            if ("ALL".equalsIgnoreCase(currentFilter)) match = true;
            else if ("Victims".equalsIgnoreCase(currentFilter) &&
                    (ev.getType() == SimulationEvent.EventType.VICTIM_DISCOVERED ||
                            ev.getType() == SimulationEvent.EventType.VICTIM_RESCUED ||
                            ev.getType() == SimulationEvent.EventType.VICTIM_LOST)) match = true;
            else if ("Fire".equalsIgnoreCase(currentFilter) && ev.getType() == SimulationEvent.EventType.FIRE_SPREAD) match = true;
            else if ("Strategy".equalsIgnoreCase(currentFilter) && ev.getType() == SimulationEvent.EventType.STRATEGY_CHANGED) match = true;
            else if ("C-Net".equalsIgnoreCase(currentFilter) && (ev.getDescription().contains("CFP") || ev.getDescription().contains("AWARD"))) match = true;

            if (match) {
                if (rawAclEnabled) {
                    formattedEventsModel.addElement("[T=" + ev.getTurn() + "] " + ev.getType() + " " + ev.getSource() + "->" + ev.getDestination() + " " + ev.getDescription());
                } else {
                    formattedEventsModel.addElement(String.format("T%03d: %s", ev.getTurn(), ev.getDescription()));
                }
            }
        }

        if (formattedEventsModel.size() > 0) {
            eventListView.ensureIndexIsVisible(formattedEventsModel.size() - 1);
        }
    }

    public void clearEvents() {
        allEvents.clear();
        formattedEventsModel.clear();
        keyStoryEvents.clear();
        storyLogModel.clear();
    }
}
