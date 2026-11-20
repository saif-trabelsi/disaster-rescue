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
 * Collapsible card-based inspection side panel providing deep visual observability
 * into the Multi-Agent System (Cognitive Command Center, BDI Rescuers, Reactive Drones,
 * Contract Net auctions, and filterable FIPA event logs).
 */
public class SidePanel extends JPanel {
    private static final long serialVersionUID = 1L;

    // Card 1: Mission Status KPIs
    private final JLabel rescuedNum = new JLabel("0", SwingConstants.CENTER);
    private final JLabel lostNum = new JLabel("0", SwingConstants.CENTER);
    private final JLabel remainingNum = new JLabel("9", SwingConstants.CENTER);
    private final JLabel scoreNum = new JLabel("0 pts", SwingConstants.CENTER);
    private final JProgressBar exploredBar = new JProgressBar(0, 100);
    private final JLabel exploredLabel = new JLabel("0.0%");
    private final JProgressBar turnBar = new JProgressBar(0, 200);
    private final JLabel turnLabel = new JLabel("Turn 0 / 200");

    // Card 2: Command Center Strategy
    private final JLabel strategyBadge = new JLabel("EXPLORE", SwingConstants.CENTER);
    private final JLabel strategyReasonLabel = new JLabel("Scouting map to discover survivors");
    private final DefaultTableModel urgencyTableModel = new DefaultTableModel(
            new Object[]{"ID", "Pos", "Dist Fire", "Urgency", "Assigned", "Status"}, 0
    ) {
        @Override
        public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable urgencyTable = new JTable(urgencyTableModel);

    // Card 3: Team Roster
    private final JPanel teamContainer = new JPanel();

    // Card 4: Victims Table
    private final DefaultTableModel victimsTableModel = new DefaultTableModel(
            new Object[]{"ID", "Position", "Status", "Assigned To", "Threatened"}, 0
    ) {
        @Override
        public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable victimsTable = new JTable(victimsTableModel);

    // Card 5: Contract Net Live View
    private final JLabel cnetStepLabel = new JLabel("CFP ➔ Bids ➔ Evaluation ➔ Task Award");
    private final JTextArea cnetDetailsArea = new JTextArea(4, 25);
    private final DefaultListModel<String> auctionHistoryModel = new DefaultListModel<>();
    private final JList<String> auctionHistoryList = new JList<>(auctionHistoryModel);
    private AuctionRecord lastAuction = null;

    // Card 6: Event Log with Filter Chips & Raw ACL Toggle
    private final DefaultListModel<SimulationEvent> eventListModel = new DefaultListModel<>();
    private final List<SimulationEvent> allEvents = new ArrayList<>();
    private final JList<String> eventListView = new JList<>();
    private final DefaultListModel<String> formattedEventsModel = new DefaultListModel<>();
    private String currentFilter = "ALL";
    private boolean rawAclEnabled = false;

    // Card 7: Tactical AI Advisor (Agentic Supervisor)
    private final JLabel advisorStatusBadge = new JLabel("OFFLINE (Agentic Engine)", SwingConstants.CENTER);
    private final JLabel advisorLatencyLabel = new JLabel("Prêt");
    private final JTextArea advisorBriefingArea = new JTextArea(3, 25);
    private final JTextArea advisorCotArea = new JTextArea(8, 25);
    private final JButton consultAdvisorBtn = new JButton("⚡ Consulter le Conseiller IA (Audit Tactique)");
    private SimulationSnapshot lastSnapshot = null;

    // Callback when user clicks a victim in the tables
    public interface VictimSelectCallback {
        void onVictimSelected(int victimId);
    }
    private VictimSelectCallback victimSelectCallback;

    public SidePanel() {
        setPreferredSize(new Dimension(460, 800));
        setLayout(new BorderLayout(4, 4));
        setBackground(new Color(245, 247, 250));
        setBorder(new EmptyBorder(6, 6, 6, 6));

        // North: Mission Status KPIs & Cognitive Strategy Badge
        JPanel topPanel = new JPanel();
        topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));
        topPanel.setOpaque(false);
        topPanel.add(createMissionStatusCard());
        topPanel.add(Box.createVerticalStrut(4));
        topPanel.add(createStrategyHeaderCard());
        add(topPanel, BorderLayout.NORTH);

        // Center: Detail Tabs (Victims & Urgency, Team Roster, Contract Net)
        JTabbedPane detailTabs = new JTabbedPane();
        detailTabs.setFont(new Font("SansSerif", Font.PLAIN, 11));
        detailTabs.addTab("Victims & Urgency", createCombinedVictimsCard());
        detailTabs.addTab("Team Roster", createTeamRosterCard());
        detailTabs.addTab("Contract Net Live", createContractNetCard());
        detailTabs.addTab("🤖 Conseiller IA", createAdvisorCard());
        add(detailTabs, BorderLayout.CENTER);

        // South: Permanent Event Log with Filter Chips & Raw ACL Toggle
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setOpaque(false);
        bottomPanel.setPreferredSize(new Dimension(440, 210));
        bottomPanel.add(createEventLogCard(), BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
    }

    public void setVictimSelectCallback(VictimSelectCallback callback) {
        this.victimSelectCallback = callback;
    }

    private JPanel createStrategyHeaderCard() {
        JPanel card = new JPanel(new BorderLayout(6, 4));
        card.setBorder(createCardBorder("Cognitive Strategy"));
        card.setBackground(Color.WHITE);

        strategyBadge.setOpaque(true);
        strategyBadge.setBackground(new Color(41, 128, 185));
        strategyBadge.setForeground(Color.WHITE);
        strategyBadge.setFont(new Font("SansSerif", Font.BOLD, 12));
        strategyBadge.setBorder(new EmptyBorder(3, 8, 3, 8));

        strategyReasonLabel.setFont(new Font("SansSerif", Font.ITALIC, 11));
        strategyReasonLabel.setForeground(new Color(70, 75, 85));

        card.add(strategyBadge, BorderLayout.WEST);
        card.add(strategyReasonLabel, BorderLayout.CENTER);
        return card;
    }

    private JPanel createCombinedVictimsCard() {
        JPanel panel = new JPanel(new GridLayout(2, 1, 4, 4));
        panel.setOpaque(false);

        // Subcard 1: Command Center Urgency Table
        JPanel urgencyCard = new JPanel(new BorderLayout(2, 2));
        urgencyCard.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(220, 225, 235)),
                "Command Center Urgency Queue", TitledBorder.LEFT, TitledBorder.TOP,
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
                "Victims Registry (Click to locate)", TitledBorder.LEFT, TitledBorder.TOP,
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

    private JPanel createMissionStatusCard() {
        JPanel card = new JPanel(new BorderLayout(6, 6));
        card.setBorder(createCardBorder("Mission Status KPIs"));
        card.setBackground(Color.WHITE);

        // KPI Counters Grid (Rescued, Lost, Remaining, Score)
        JPanel counters = new JPanel(new GridLayout(1, 4, 6, 4));
        counters.setOpaque(false);

        counters.add(createKpiBox("Rescued", rescuedNum, new Color(39, 174, 96)));
        counters.add(createKpiBox("Lost", lostNum, new Color(192, 57, 43)));
        counters.add(createKpiBox("Remaining", remainingNum, new Color(127, 140, 141)));
        counters.add(createKpiBox("Score", scoreNum, new Color(41, 128, 185)));

        // Progress bars (Explored %, Turn %)
        JPanel bars = new JPanel(new GridLayout(2, 1, 4, 4));
        bars.setOpaque(false);

        JPanel expRow = new JPanel(new BorderLayout(6, 0));
        expRow.setOpaque(false);
        expRow.add(new JLabel("Explored:"), BorderLayout.WEST);
        exploredBar.setStringPainted(true);
        exploredBar.setForeground(new Color(41, 128, 185));
        expRow.add(exploredBar, BorderLayout.CENTER);
        bars.add(expRow);

        JPanel turnRow = new JPanel(new BorderLayout(6, 0));
        turnRow.setOpaque(false);
        turnRow.add(new JLabel("Timeline:"), BorderLayout.WEST);
        turnBar.setStringPainted(true);
        turnBar.setForeground(new Color(52, 73, 94));
        turnRow.add(turnBar, BorderLayout.CENTER);
        bars.add(turnRow);

        card.add(counters, BorderLayout.NORTH);
        card.add(bars, BorderLayout.SOUTH);
        return card;
    }

    private JPanel createKpiBox(String title, JLabel valueLabel, Color valueColor) {
        JPanel box = new JPanel(new BorderLayout(2, 2));
        box.setBackground(new Color(248, 249, 251));
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(230, 233, 240)),
                new EmptyBorder(4, 4, 4, 4)
        ));

        JLabel titleLbl = new JLabel(title, SwingConstants.CENTER);
        titleLbl.setFont(new Font("SansSerif", Font.PLAIN, 10));
        titleLbl.setForeground(new Color(110, 115, 125));

        valueLabel.setFont(new Font("SansSerif", Font.BOLD, 15));
        valueLabel.setForeground(valueColor);

        box.add(titleLbl, BorderLayout.NORTH);
        box.add(valueLabel, BorderLayout.CENTER);
        return box;
    }

    private JPanel createTeamRosterCard() {
        JPanel card = new JPanel(new BorderLayout(4, 4));
        card.setBorder(createCardBorder("Team Roster (BDI Rescuers & Reactive Drones)"));
        card.setBackground(Color.WHITE);

        teamContainer.setLayout(new BoxLayout(teamContainer, BoxLayout.Y_AXIS));
        teamContainer.setOpaque(false);

        JScrollPane scroll = new JScrollPane(teamContainer);
        scroll.setPreferredSize(new Dimension(420, 130));
        scroll.setBorder(null);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel createContractNetCard() {
        JPanel card = new JPanel(new BorderLayout(4, 4));
        card.setBorder(createCardBorder("FIPA Contract Net Live Auction"));
        card.setBackground(Color.WHITE);

        cnetStepLabel.setFont(new Font("SansSerif", Font.BOLD, 10));
        cnetStepLabel.setForeground(new Color(41, 128, 185));
        card.add(cnetStepLabel, BorderLayout.NORTH);

        cnetDetailsArea.setEditable(false);
        cnetDetailsArea.setFont(new Font("Monospaced", Font.PLAIN, 10));
        cnetDetailsArea.setBackground(new Color(248, 249, 251));
        cnetDetailsArea.setText("No active auctions in this turn.");
        card.add(new JScrollPane(cnetDetailsArea), BorderLayout.CENTER);

        return card;
    }

    private JPanel createEventLogCard() {
        JPanel card = new JPanel(new BorderLayout(4, 4));
        card.setBorder(createCardBorder("Simulation Event Log (FIPA-ACL)"));
        card.setBackground(Color.WHITE);

        // Filter chips bar + Raw ACL toggle
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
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

        eventListView.setModel(formattedEventsModel);
        eventListView.setFont(new Font("Monospaced", Font.PLAIN, 10));
        JScrollPane scroll = new JScrollPane(eventListView);
        scroll.setPreferredSize(new Dimension(420, 110));

        card.add(filterBar, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private TitledBorder createCardBorder(String title) {
        return BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(215, 220, 230), 1, true),
                title, TitledBorder.LEFT, TitledBorder.TOP,
                new Font("SansSerif", Font.BOLD, 11), new Color(44, 62, 80)
        );
    }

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
        turnBar.setString("Turn " + snapshot.turn + " / " + snapshot.maxTurns);

        // 2. Command Center Strategy
        Strategy strat = snapshot.strategy != null ? snapshot.strategy : Strategy.EXPLORE;
        strategyBadge.setText(strat.name());
        if (strat == Strategy.EMERGENCY) {
            strategyBadge.setBackground(new Color(192, 57, 43));
        } else if (strat == Strategy.RESCUE) {
            strategyBadge.setBackground(new Color(230, 126, 34));
        } else {
            strategyBadge.setBackground(new Color(41, 128, 185));
        }
        strategyReasonLabel.setText(snapshot.strategyReason != null ? snapshot.strategyReason : "Patrolling");

        // Urgency Queue
        urgencyTableModel.setRowCount(0);
        for (KnownVictimSnapshot kv : snapshot.knownVictims) {
            urgencyTableModel.addRow(new Object[]{
                    "#" + kv.id, kv.position, kv.distanceToFire,
                    String.format("%.1f", kv.urgency),
                    kv.assignedRescuer != null ? kv.assignedRescuer : "None",
                    kv.status
            });
        }

        // 3. Team Roster Cards
        updateTeamRoster(snapshot.agents);

        // 4. Victims Table
        victimsTableModel.setRowCount(0);
        for (VictimSnapshot v : snapshot.victims) {
            String status = v.rescued ? "RESCUED" : (v.lost ? "LOST" : (v.carried ? "CARRIED" : (v.discovered ? "DISCOVERED" : "HIDDEN")));
            victimsTableModel.addRow(new Object[]{
                    v.id, v.position, status,
                    v.carriedBy != null ? v.carriedBy : "-",
                    v.threatened ? "YES ⚠️" : "No"
            });
        }

        // 5. Contract Net View
        if (snapshot.recentAuctions != null && !snapshot.recentAuctions.isEmpty()) {
            lastAuction = snapshot.recentAuctions.get(snapshot.recentAuctions.size() - 1);
        }
        if (lastAuction != null) {
            cnetDetailsArea.setText("Last Auction for " + lastAuction.taskId + " (Victim #" + lastAuction.victimId + "):\n"
                    + "Winner: " + lastAuction.winner + " (Bid: " + String.format("%.1f", lastAuction.winningBid) + ")\n"
                    + "Bids: " + lastAuction.bids);
        } else {
            cnetDetailsArea.setText("No auctions conducted yet.\nWaiting for survivor discoveries...");
        }
    }

    private void updateTeamRoster(List<AgentSnapshot> agents) {
        teamContainer.removeAll();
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
            teamContainer.add(row);
        }
        teamContainer.revalidate();
        teamContainer.repaint();
    }

    public void addSimulationEvent(SimulationEvent event) {
        if (event == null) return;
        allEvents.add(event);
        if (event.getType() == SimulationEvent.EventType.TACTICAL_ADVICE_ISSUED && event.getPayload() instanceof TacticalAdvicePayload) {
            displayTacticalAdvice((TacticalAdvicePayload) event.getPayload());
        }
        applyEventFilter();
    }

    private JPanel createAdvisorCard() {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(4, 4, 4, 4));

        // Top: Status badge & Latency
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

        // Center: Briefing card + Chain-of-Thought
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
                "Chain-of-Thought & Outils Appelés",
                TitledBorder.LEFT, TitledBorder.TOP,
                new Font("SansSerif", Font.BOLD, 10),
                new Color(60, 65, 75)
        ));

        centerPanel.add(advisorBriefingArea, BorderLayout.NORTH);
        centerPanel.add(cotScroll, BorderLayout.CENTER);

        // Bottom: Interactive Button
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

    public void triggerAdvisorAudit() {
        consultAdvisorBtn.setEnabled(false);
        consultAdvisorBtn.setText("⏳ Analyse en cours...");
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
    }

    private void applyEventFilter() {
        formattedEventsModel.clear();
        int start = Math.max(0, allEvents.size() - 60); // show last 60 events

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
            else if ("C-Net".equalsIgnoreCase(currentFilter) && ev.getDescription().contains("CFP") || ev.getDescription().contains("AWARD")) match = true;

            if (match) {
                if (rawAclEnabled) {
                    formattedEventsModel.addElement("[T=" + ev.getTurn() + "] " + ev.getType() + " " + ev.getSource() + "->" + ev.getDestination() + " " + ev.getDescription());
                } else {
                    formattedEventsModel.addElement(String.format("T%03d: %s", ev.getTurn(), ev.getDescription()));
                }
            }
        }

        // Scroll to bottom
        if (formattedEventsModel.size() > 0) {
            eventListView.ensureIndexIsVisible(formattedEventsModel.size() - 1);
        }
    }

    public void clearEvents() {
        allEvents.clear();
        formattedEventsModel.clear();
    }
}
