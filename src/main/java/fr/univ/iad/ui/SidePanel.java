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
    private final JButton simpleConsultAdvisorBtn = new JButton("Consulter le Conseiller IA");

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
    private final JButton consultAdvisorBtn = new JButton("Lancer un audit tactique (RAG + LLM)");
    private SimulationSnapshot lastSnapshot = null;
    private String lastVictimsRenderKey = "";
    private String lastTeamRenderKey = "";
    private String lastDetailedTeamKey = "";

    // Callback when user clicks a victim in cards or tables
    public interface VictimSelectCallback {
        void onVictimSelected(int victimId);
    }
    private VictimSelectCallback victimSelectCallback;

    public SidePanel() {
        setPreferredSize(new Dimension(375, 800));
        setLayout(new BorderLayout(0, 10));
        setBackground(UiTheme.BG_SURFACE);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 1, 0, 0, UiTheme.BORDER_SUBTLE),
                new EmptyBorder(10, 10, 10, 10)
        ));

        // North: Compact Mission KPIs + Strategy
        JPanel topPanel = new JPanel();
        topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));
        topPanel.setOpaque(false);
        topPanel.add(createMissionStatusCard());
        topPanel.add(Box.createVerticalStrut(6));
        topPanel.add(createStrategyHeaderCard());
        add(topPanel, BorderLayout.NORTH);

        // Center: Only 3 big, uncluttered tabs (Mission | IA (RAG) | Logs)
        detailTabs.setFont(UiTheme.FONT_UI_BOLD);
        detailTabs.setBackground(UiTheme.BG_SURFACE);
        detailTabs.setForeground(UiTheme.TEXT_PRIMARY);

        detailTabs.addTab("Mission", createSimpleOverviewTab());
        detailTabs.addTab("IA (RAG)", createAdvisorCard());
        detailTabs.addTab("Logs & CNET", createCombinedLogsAndCnetTab());

        add(detailTabs, BorderLayout.CENTER);
        setSimpleMode(true);
    }

    public void setVictimSelectCallback(VictimSelectCallback callback) {
        this.victimSelectCallback = callback;
    }

    public void setSimpleMode(boolean simple) {
        this.simpleMode = simple;
        detailTabs.setSelectedIndex(simple ? 0 : 2);
    }

    private JPanel createCombinedLogsAndCnetTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(UiTheme.BG_SURFACE);
        panel.setBorder(new EmptyBorder(6, 2, 6, 2));

        // Top: Last Contract Net Auction
        cnetDetailsArea.setEditable(false);
        cnetDetailsArea.setLineWrap(true);
        cnetDetailsArea.setWrapStyleWord(true);
        cnetDetailsArea.setFont(UiTheme.FONT_MONO);
        cnetDetailsArea.setBackground(UiTheme.BG_VOID);
        cnetDetailsArea.setForeground(UiTheme.TEXT_PRIMARY);
        cnetDetailsArea.setBorder(new EmptyBorder(6, 8, 6, 8));
        cnetDetailsArea.setText("En attente d'enchère Contract Net...");
        JScrollPane cnetScroll = new JScrollPane(cnetDetailsArea);
        UiTheme.styleScrollPane(cnetScroll);
        cnetScroll.setPreferredSize(new Dimension(340, 95));

        panel.add(UiTheme.createSectionCard("Dernière enchère Contract Net", cnetScroll), BorderLayout.NORTH);
        panel.add(createFullBottomLogPanel(), BorderLayout.CENTER);
        return panel;
    }

    public boolean isSimpleMode() {
        return simpleMode;
    }

    // =========================================================================
    // HEADER CARDS
    // =========================================================================

    private JPanel createMissionStatusCard() {
        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);

        JPanel counters = new JPanel(new GridLayout(1, 4, 6, 0));
        counters.setOpaque(false);

        counters.add(createKpiBox("Sauvés", rescuedNum, UiTheme.ACCENT_EMERALD));
        counters.add(createKpiBox("Restants", remainingNum, UiTheme.ACCENT_AMBER));
        counters.add(createKpiBox("Perdus", lostNum, UiTheme.ACCENT_CRIMSON));
        counters.add(createKpiBox("Score", scoreNum, UiTheme.ACCENT_CYAN));

        JPanel bars = new JPanel(new GridLayout(2, 1, 0, 5));
        bars.setOpaque(false);

        JPanel expRow = new JPanel(new BorderLayout(8, 0));
        expRow.setOpaque(false);
        JLabel expLbl = new JLabel("Exploré");
        expLbl.setFont(UiTheme.FONT_SMALL);
        expLbl.setForeground(UiTheme.TEXT_MUTED);
        expLbl.setPreferredSize(new Dimension(62, 16));
        expRow.add(expLbl, BorderLayout.WEST);
        styleProgressBar(exploredBar, UiTheme.ACCENT_CYAN);
        expRow.add(exploredBar, BorderLayout.CENTER);
        bars.add(expRow);

        JPanel turnRow = new JPanel(new BorderLayout(8, 0));
        turnRow.setOpaque(false);
        JLabel turnLbl = new JLabel("Avancement");
        turnLbl.setFont(UiTheme.FONT_SMALL);
        turnLbl.setForeground(UiTheme.TEXT_MUTED);
        turnLbl.setPreferredSize(new Dimension(62, 16));
        turnRow.add(turnLbl, BorderLayout.WEST);
        styleProgressBar(turnBar, UiTheme.ACCENT_BLUE);
        turnRow.add(turnBar, BorderLayout.CENTER);
        bars.add(turnRow);

        body.add(counters, BorderLayout.NORTH);
        body.add(bars, BorderLayout.SOUTH);
        return UiTheme.createSectionCard(null, body);
    }

    private void styleProgressBar(JProgressBar bar, Color fg) {
        bar.setStringPainted(true);
        bar.setFont(UiTheme.FONT_MONO);
        bar.setBackground(UiTheme.BG_VOID);
        bar.setForeground(fg);
        bar.setBorder(BorderFactory.createLineBorder(UiTheme.BORDER_SUBTLE));
        bar.setPreferredSize(new Dimension(100, 16));
    }

    private JPanel createKpiBox(String title, JLabel valueLabel, Color valueColor) {
        JPanel box = new JPanel(new BorderLayout(0, 2));
        box.setBackground(UiTheme.BG_VOID);
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiTheme.BORDER_SUBTLE),
                new EmptyBorder(5, 6, 5, 6)
        ));

        JLabel titleLbl = new JLabel(title, SwingConstants.CENTER);
        titleLbl.setFont(UiTheme.FONT_SMALL);
        titleLbl.setForeground(UiTheme.TEXT_MUTED);

        valueLabel.setFont(UiTheme.FONT_KPI);
        valueLabel.setForeground(valueColor);

        box.add(titleLbl, BorderLayout.NORTH);
        box.add(valueLabel, BorderLayout.CENTER);
        return box;
    }

    private JPanel createStrategyHeaderCard() {
        JPanel card = new JPanel(new BorderLayout(10, 0));
        card.setBackground(UiTheme.BG_CARD);
        card.setBorder(UiTheme.cardBorder());

        strategyBadge.setOpaque(true);
        strategyBadge.setBackground(UiTheme.ACCENT_BLUE);
        strategyBadge.setForeground(Color.WHITE);
        strategyBadge.setFont(UiTheme.FONT_UI_BOLD);
        strategyBadge.setPreferredSize(new Dimension(112, 26));
        strategyBadge.setBorder(new EmptyBorder(4, 10, 4, 10));

        strategyReasonLabel.setFont(UiTheme.FONT_SMALL);
        strategyReasonLabel.setForeground(UiTheme.TEXT_PRIMARY);

        card.add(strategyBadge, BorderLayout.WEST);
        card.add(strategyReasonLabel, BorderLayout.CENTER);
        return card;
    }

    private JScrollPane createSimpleOverviewTab() {
        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBackground(UiTheme.BG_SURFACE);
        mainPanel.setBorder(new EmptyBorder(6, 2, 6, 2));

        // 1. Conseiller IA Card (Warm Amber Left Accent)
        JPanel advisorCard = new JPanel(new BorderLayout(0, 6));
        advisorCard.setBackground(UiTheme.AI_CARD_BG);
        advisorCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 3, 1, 1, UiTheme.ACCENT_AMBER),
                new EmptyBorder(8, 10, 8, 10)
        ));

        JLabel advTitle = new JLabel("Conseiller tactique IA (RAG + LLM)");
        advTitle.setFont(UiTheme.FONT_UI_BOLD);
        advTitle.setForeground(UiTheme.ACCENT_AMBER);

        simpleAdvisorBriefing.setEditable(false);
        simpleAdvisorBriefing.setLineWrap(true);
        simpleAdvisorBriefing.setWrapStyleWord(true);
        simpleAdvisorBriefing.setFont(UiTheme.FONT_UI);
        simpleAdvisorBriefing.setBackground(UiTheme.AI_CARD_BG);
        simpleAdvisorBriefing.setForeground(UiTheme.AI_CARD_TEXT);
        simpleAdvisorBriefing.setText("En attente d'observation du terrain.");

        UiTheme.styleButton(simpleConsultAdvisorBtn, UiTheme.ACCENT_AMBER, new Color(20, 14, 4));
        simpleConsultAdvisorBtn.addActionListener(e -> triggerAdvisorAudit());

        advisorCard.add(advTitle, BorderLayout.NORTH);
        advisorCard.add(simpleAdvisorBriefing, BorderLayout.CENTER);
        advisorCard.add(simpleConsultAdvisorBtn, BorderLayout.SOUTH);
        mainPanel.add(advisorCard);
        mainPanel.add(Box.createVerticalStrut(8));

        // 2. Survivants
        simpleVictimsContainer.setLayout(new BoxLayout(simpleVictimsContainer, BoxLayout.Y_AXIS));
        simpleVictimsContainer.setOpaque(false);
        mainPanel.add(UiTheme.createSectionCard("Survivants détectés (cliquer pour cibler)", simpleVictimsContainer));
        mainPanel.add(Box.createVerticalStrut(8));

        // 3. Flotte
        simpleTeamContainer.setLayout(new BoxLayout(simpleTeamContainer, BoxLayout.Y_AXIS));
        simpleTeamContainer.setOpaque(false);
        mainPanel.add(UiTheme.createSectionCard("Drones & Sauveteurs actifs", simpleTeamContainer));

        JScrollPane scroll = new JScrollPane(mainPanel);
        UiTheme.styleScrollPane(scroll);
        scroll.setBorder(null);
        return scroll;
    }

    // =========================================================================
    // BOTTOM PANELS (SIMPLE VS EXPERT)
    // =========================================================================

    private JPanel createCompactStoryLogPanel() {
        storyListView.setFont(UiTheme.FONT_SMALL);
        storyListView.setBackground(UiTheme.BG_VOID);
        storyListView.setForeground(UiTheme.TEXT_PRIMARY);
        JScrollPane scroll = new JScrollPane(storyListView);
        UiTheme.styleScrollPane(scroll);
        scroll.setPreferredSize(new Dimension(420, 86));

        JButton viewFullLogBtn = new JButton("Ouvrir le journal FIPA-ACL complet");
        UiTheme.styleGhostButton(viewFullLogBtn);
        viewFullLogBtn.addActionListener(e -> detailTabs.setSelectedIndex(5));

        JPanel inner = new JPanel(new BorderLayout(0, 6));
        inner.setOpaque(false);
        inner.add(scroll, BorderLayout.CENTER);
        inner.add(viewFullLogBtn, BorderLayout.SOUTH);
        return UiTheme.createSectionCard("Dernières actions", inner);
    }

    private JPanel createFullBottomLogPanel() {
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        filterBar.setOpaque(false);

        String[] chips = {"ALL", "Victims", "Fire", "Strategy", "C-Net"};
        for (String chip : chips) {
            JButton btn = new JButton(chip);
            UiTheme.styleGhostButton(btn);
            btn.setFont(UiTheme.FONT_SMALL);
            btn.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(UiTheme.BORDER_SUBTLE),
                    new EmptyBorder(2, 7, 2, 7)
            ));
            btn.addActionListener(e -> {
                currentFilter = chip;
                applyEventFilter();
            });
            filterBar.add(btn);
        }

        JCheckBox rawToggle = new JCheckBox("ACL brut", rawAclEnabled);
        rawToggle.setFont(UiTheme.FONT_SMALL);
        rawToggle.setForeground(UiTheme.TEXT_MUTED);
        rawToggle.setOpaque(false);
        rawToggle.addActionListener(e -> {
            rawAclEnabled = rawToggle.isSelected();
            applyEventFilter();
        });
        filterBar.add(rawToggle);

        eventListView.setFont(UiTheme.FONT_MONO);
        eventListView.setBackground(UiTheme.BG_VOID);
        eventListView.setForeground(UiTheme.TEXT_PRIMARY);
        JScrollPane scroll = new JScrollPane(eventListView);
        UiTheme.styleScrollPane(scroll);
        scroll.setPreferredSize(new Dimension(420, 120));

        JPanel inner = new JPanel(new BorderLayout(0, 4));
        inner.setOpaque(false);
        inner.add(filterBar, BorderLayout.NORTH);
        inner.add(scroll, BorderLayout.CENTER);
        return UiTheme.createSectionCard("Journal technique temps réel", inner);
    }

    private JPanel createFullEventLogTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(UiTheme.BG_SURFACE);
        panel.setBorder(new EmptyBorder(6, 2, 6, 2));

        JTextArea info = new JTextArea("Messages FIPA-ACL échangés :\n"
                + "• INFORM (Perceptions & alertes drones)\n"
                + "• CFP / PROPOSE / ACCEPT / REJECT (Contract Net)\n"
                + "• REQUEST / INFORM (Supervision Conseiller IA)");
        info.setEditable(false);
        info.setFont(UiTheme.FONT_SMALL);
        info.setBackground(UiTheme.BG_CARD);
        info.setForeground(UiTheme.TEXT_MUTED);
        info.setBorder(UiTheme.cardBorder());

        JList<String> fullList = new JList<>(formattedEventsModel);
        fullList.setFont(UiTheme.FONT_MONO);
        fullList.setBackground(UiTheme.BG_VOID);
        fullList.setForeground(UiTheme.TEXT_PRIMARY);
        JScrollPane scroll = new JScrollPane(fullList);
        UiTheme.styleScrollPane(scroll);

        panel.add(info, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createCombinedVictimsCard() {
        JPanel panel = new JPanel(new GridLayout(2, 1, 0, 8));
        panel.setBackground(UiTheme.BG_SURFACE);
        panel.setBorder(new EmptyBorder(6, 2, 6, 2));

        UiTheme.styleTable(urgencyTable);
        JScrollPane urgScroll = new JScrollPane(urgencyTable);
        UiTheme.styleScrollPane(urgScroll);

        UiTheme.styleTable(victimsTable);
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
        UiTheme.styleScrollPane(vicScroll);

        panel.add(UiTheme.createSectionCard("File d'attente d'urgence (Command Center)", urgScroll));
        panel.add(UiTheme.createSectionCard("Registre des victimes (cliquer pour cibler)", vicScroll));
        return panel;
    }

    private JPanel createTeamRosterCard() {
        detailedTeamContainer.setLayout(new BoxLayout(detailedTeamContainer, BoxLayout.Y_AXIS));
        detailedTeamContainer.setBackground(UiTheme.BG_SURFACE);

        JScrollPane scroll = new JScrollPane(detailedTeamContainer);
        UiTheme.styleScrollPane(scroll);
        return UiTheme.createSectionCard("État détaillé des agents", scroll);
    }

    private JPanel createContractNetCard() {
        cnetStepLabel.setFont(UiTheme.FONT_UI_BOLD);
        cnetStepLabel.setForeground(UiTheme.ACCENT_CYAN);

        cnetDetailsArea.setEditable(false);
        cnetDetailsArea.setFont(UiTheme.FONT_MONO);
        cnetDetailsArea.setBackground(UiTheme.BG_VOID);
        cnetDetailsArea.setForeground(UiTheme.TEXT_PRIMARY);
        cnetDetailsArea.setBorder(new EmptyBorder(8, 8, 8, 8));
        cnetDetailsArea.setText("Aucune enchère active dans ce tour.");

        JScrollPane scroll = new JScrollPane(cnetDetailsArea);
        UiTheme.styleScrollPane(scroll);

        JPanel inner = new JPanel(new BorderLayout(0, 6));
        inner.setOpaque(false);
        inner.add(cnetStepLabel, BorderLayout.NORTH);
        inner.add(scroll, BorderLayout.CENTER);
        return UiTheme.createSectionCard("Négociation FIPA Contract Net", inner);
    }

    private JPanel createAdvisorCard() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(UiTheme.BG_SURFACE);
        panel.setBorder(new EmptyBorder(6, 2, 6, 2));

        JPanel topHeader = new JPanel(new BorderLayout(6, 0));
        topHeader.setOpaque(false);
        advisorStatusBadge.setOpaque(true);
        advisorStatusBadge.setBackground(UiTheme.ACCENT_EMERALD);
        advisorStatusBadge.setForeground(new Color(6, 28, 20));
        advisorStatusBadge.setFont(UiTheme.FONT_UI_BOLD);
        advisorStatusBadge.setBorder(new EmptyBorder(3, 8, 3, 8));

        advisorLatencyLabel.setFont(UiTheme.FONT_MONO);
        advisorLatencyLabel.setForeground(UiTheme.TEXT_MUTED);

        topHeader.add(advisorStatusBadge, BorderLayout.WEST);
        topHeader.add(advisorLatencyLabel, BorderLayout.EAST);

        JPanel centerPanel = new JPanel(new BorderLayout(0, 8));
        centerPanel.setOpaque(false);

        advisorBriefingArea.setEditable(false);
        advisorBriefingArea.setLineWrap(true);
        advisorBriefingArea.setWrapStyleWord(true);
        advisorBriefingArea.setFont(UiTheme.FONT_UI_BOLD);
        advisorBriefingArea.setBackground(UiTheme.AI_CARD_BG);
        advisorBriefingArea.setForeground(UiTheme.AI_CARD_TEXT);
        advisorBriefingArea.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 3, 1, 1, UiTheme.ACCENT_AMBER),
                new EmptyBorder(8, 10, 8, 10)
        ));
        advisorBriefingArea.setText("Superviseur agentique en veille.\nCliquez ci-dessous pour lancer un audit tactique.");

        advisorCotArea.setEditable(false);
        advisorCotArea.setLineWrap(true);
        advisorCotArea.setWrapStyleWord(true);
        advisorCotArea.setFont(UiTheme.FONT_MONO);
        advisorCotArea.setBackground(UiTheme.BG_VOID);
        advisorCotArea.setForeground(new Color(110, 231, 183));
        advisorCotArea.setBorder(new EmptyBorder(6, 8, 6, 8));
        JScrollPane cotScroll = new JScrollPane(advisorCotArea);
        UiTheme.styleScrollPane(cotScroll);

        centerPanel.add(advisorBriefingArea, BorderLayout.NORTH);
        centerPanel.add(UiTheme.createSectionCard("Raisonnement & outils invoqués (RAG + LLM)", cotScroll), BorderLayout.CENTER);

        UiTheme.styleButton(consultAdvisorBtn, UiTheme.ACCENT_AMBER, new Color(20, 14, 4));
        consultAdvisorBtn.addActionListener(e -> triggerAdvisorAudit());

        panel.add(topHeader, BorderLayout.NORTH);
        panel.add(centerPanel, BorderLayout.CENTER);
        panel.add(consultAdvisorBtn, BorderLayout.SOUTH);
        return panel;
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
            strategyBadge.setText("URGENCE FEU");
            strategyBadge.setBackground(UiTheme.ACCENT_CRIMSON);
            strategyReasonLabel.setText("Victime menacée : réaffectation prioritaire.");
        } else if (strat == Strategy.RESCUE) {
            strategyBadge.setText("SAUVETAGE");
            strategyBadge.setBackground(UiTheme.ACCENT_AMBER);
            strategyReasonLabel.setText("Évacuation en cours vers les hôpitaux.");
        } else {
            strategyBadge.setText("EXPLORATION");
            strategyBadge.setBackground(UiTheme.ACCENT_BLUE);
            strategyReasonLabel.setText("Reconnaissance aérienne et terrestre.");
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
        Map<Integer, String> assignedMap = new HashMap<>();
        if (snapshot.knownVictims != null) {
            for (KnownVictimSnapshot kv : snapshot.knownVictims) {
                if (kv.assignedRescuer != null && !kv.assignedRescuer.isBlank()) {
                    assignedMap.put(kv.id, kv.assignedRescuer);
                }
            }
        }

        StringBuilder keyBuilder = new StringBuilder();
        for (VictimSnapshot v : snapshot.victims) {
            String assigned = assignedMap.getOrDefault(v.id, "");
            keyBuilder.append(v.id).append(':').append(v.position).append(':')
                    .append(v.discovered).append(v.rescued).append(v.lost).append(v.carried)
                    .append(v.threatened).append(v.carriedBy).append(':').append(assigned).append(';');
        }
        String key = keyBuilder.toString();
        if (key.equals(lastVictimsRenderKey)) return;
        lastVictimsRenderKey = key;

        simpleVictimsContainer.removeAll();

        for (VictimSnapshot v : snapshot.victims) {
            JPanel card = new JPanel(new BorderLayout(8, 2));
            card.setOpaque(true);
            card.setBackground(v.threatened ? new Color(45, 20, 24) : UiTheme.BG_VOID);
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(v.threatened ? UiTheme.ACCENT_CRIMSON : UiTheme.BORDER_SUBTLE, 1),
                    new EmptyBorder(5, 8, 5, 8)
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

            JLabel title = new JLabel("Victime #" + v.id + "  " + v.position);
            title.setFont(UiTheme.FONT_UI_BOLD);
            title.setForeground(v.discovered || v.rescued || v.lost ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_MUTED);

            JLabel statusBadge = new JLabel();
            statusBadge.setFont(UiTheme.FONT_SMALL);
            statusBadge.setOpaque(true);
            statusBadge.setBorder(new EmptyBorder(2, 7, 2, 7));

            String assigned = assignedMap.get(v.id);
            if (v.rescued) {
                statusBadge.setText("Secourue");
                statusBadge.setBackground(new Color(16, 65, 48));
                statusBadge.setForeground(UiTheme.ACCENT_EMERALD);
            } else if (v.lost) {
                statusBadge.setText("Perdue (feu)");
                statusBadge.setBackground(new Color(68, 24, 28));
                statusBadge.setForeground(UiTheme.ACCENT_CRIMSON);
            } else if (v.carried) {
                statusBadge.setText("Portée par " + (v.carriedBy != null ? v.carriedBy : "Sauveteur"));
                statusBadge.setBackground(new Color(20, 48, 82));
                statusBadge.setForeground(UiTheme.ACCENT_CYAN);
            } else if (!v.discovered) {
                statusBadge.setText(v.threatened ? "Cachée (En danger)" : "Cachée");
                statusBadge.setBackground(v.threatened ? new Color(68, 24, 28) : UiTheme.BG_CARD);
                statusBadge.setForeground(v.threatened ? UiTheme.ACCENT_CRIMSON : UiTheme.TEXT_MUTED);
            } else if (v.threatened) {
                statusBadge.setText(assigned != null ? "EN DANGER -> " + assigned : "EN DANGER");
                statusBadge.setBackground(UiTheme.ACCENT_CRIMSON);
                statusBadge.setForeground(Color.WHITE);
            } else if (assigned != null) {
                statusBadge.setText("Assignée -> " + assigned);
                statusBadge.setBackground(new Color(26, 46, 74));
                statusBadge.setForeground(UiTheme.ACCENT_BLUE);
            } else {
                statusBadge.setText("Repérée");
                statusBadge.setBackground(new Color(58, 42, 16));
                statusBadge.setForeground(UiTheme.ACCENT_AMBER);
            }

            card.add(title, BorderLayout.WEST);
            card.add(statusBadge, BorderLayout.EAST);
            simpleVictimsContainer.add(card);
            simpleVictimsContainer.add(Box.createVerticalStrut(4));
        }

        simpleVictimsContainer.revalidate();
        simpleVictimsContainer.repaint();
    }

    private void updateSimpleTeamList(List<AgentSnapshot> agents) {
        if (agents == null) return;
        StringBuilder keyBuilder = new StringBuilder();
        for (AgentSnapshot a : agents) {
            keyBuilder.append(a.name).append(':').append(a.position).append(':')
                    .append(a.carryingVictimId).append(':').append(a.disabledTurns).append(':')
                    .append(a.currentIntention).append(':').append(a.activeRule).append(';') ;
        }
        String key = keyBuilder.toString();
        if (key.equals(lastTeamRenderKey)) return;
        lastTeamRenderKey = key;

        simpleTeamContainer.removeAll();

        for (AgentSnapshot a : agents) {
            JPanel row = new JPanel(new BorderLayout(6, 2));
            row.setOpaque(false);
            row.setBorder(new EmptyBorder(3, 4, 3, 4));

            String posText = a.position != null ? " " + a.position : "";
            JLabel nameLbl = new JLabel(a.name + posText);
            nameLbl.setFont(UiTheme.FONT_UI_BOLD);
            if ("RESCUER".equalsIgnoreCase(a.role)) {
                nameLbl.setForeground(GridPanel.RESCUER_COLORS[a.colorIndex % GridPanel.RESCUER_COLORS.length]);
            } else if ("COMMAND".equalsIgnoreCase(a.role)) {
                nameLbl.setForeground(UiTheme.ACCENT_CYAN);
            } else {
                nameLbl.setForeground(GridPanel.DRONE_COLOR);
            }

            String state = formatAgentState(a);
            JLabel stateLbl = new JLabel(state);
            stateLbl.setFont(UiTheme.FONT_SMALL);
            stateLbl.setForeground(a.disabledTurns > 0 ? UiTheme.ACCENT_CRIMSON : UiTheme.TEXT_MUTED);

            row.add(nameLbl, BorderLayout.WEST);
            row.add(stateLbl, BorderLayout.EAST);
            simpleTeamContainer.add(row);
        }

        simpleTeamContainer.revalidate();
        simpleTeamContainer.repaint();
    }

    private String formatAgentState(AgentSnapshot a) {
        if (a.disabledTurns > 0) {
            return "Neutralisé (" + a.disabledTurns + "t)";
        }
        String raw = a.currentIntention != null && !a.currentIntention.isBlank() ? a.currentIntention : a.activeRule;
        if (a.carryingVictimId > 0) {
            return "Porte Victime #" + a.carryingVictimId + " -> Hôpital";
        }
        if (raw == null || raw.isBlank()) return "En veille";
        if (raw.contains("GO_TO_VICTIM")) {
            int hashIdx = raw.indexOf('#');
            if (hashIdx >= 0) {
                int end = hashIdx + 1;
                while (end < raw.length() && Character.isDigit(raw.charAt(end))) end++;
                if (end > hashIdx + 1) {
                    return "Vers Victime " + raw.substring(hashIdx, end);
                }
            }
            return "Vers victime";
        }
        if (raw.contains("DELIVER_TO_HOSPITAL")) return "Évacuation hôpital";
        if (raw.contains("EXPLORE") || raw.contains("Frontier")) return "Explore (frontière)";
        if (raw.contains("Wander")) return "Explore (patrouille)";
        if (raw.contains("Avoid Fire")) return "Évite le feu";
        if (raw.contains("Avoid Obstacle")) return "Évite obstacle";
        if (raw.contains("Report") || raw.contains("Alert")) return "Alerte envoyée";
        return raw.length() > 30 ? raw.substring(0, 27) + "..." : raw;
    }

    private void updateDetailedTeamRoster(List<AgentSnapshot> agents) {
        if (agents == null) return;
        StringBuilder keyBuilder = new StringBuilder();
        for (AgentSnapshot a : agents) {
            keyBuilder.append(a.name).append(':').append(a.currentIntention).append(':').append(a.activeRule).append(';');
        }
        String key = keyBuilder.toString();
        if (key.equals(lastDetailedTeamKey)) return;
        lastDetailedTeamKey = key;

        detailedTeamContainer.removeAll();

        for (AgentSnapshot a : agents) {
            JPanel row = new JPanel(new BorderLayout(8, 2));
            row.setOpaque(false);
            row.setBorder(new EmptyBorder(4, 6, 4, 6));

            JLabel nameLbl = new JLabel(a.name + " [" + a.role + "]");
            nameLbl.setFont(UiTheme.FONT_UI_BOLD);
            if ("RESCUER".equalsIgnoreCase(a.role)) {
                nameLbl.setForeground(GridPanel.RESCUER_COLORS[a.colorIndex % GridPanel.RESCUER_COLORS.length]);
            } else if ("COMMAND".equalsIgnoreCase(a.role)) {
                nameLbl.setForeground(UiTheme.ACCENT_CYAN);
            } else {
                nameLbl.setForeground(GridPanel.DRONE_COLOR);
            }

            JLabel descLbl = new JLabel(a.currentIntention != null ? a.currentIntention : a.activeRule);
            descLbl.setFont(UiTheme.FONT_SMALL);
            descLbl.setForeground(UiTheme.TEXT_MUTED);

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
        consultAdvisorBtn.setText("Analyse en cours...");
        simpleConsultAdvisorBtn.setEnabled(false);
        simpleConsultAdvisorBtn.setText("Analyse en cours...");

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
                consultAdvisorBtn.setText("Lancer un audit tactique (RAG + LLM)");
                simpleConsultAdvisorBtn.setEnabled(true);
                simpleConsultAdvisorBtn.setText("Consulter le Conseiller IA");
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
