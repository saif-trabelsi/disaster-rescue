package fr.univ.iad.ui;

import fr.univ.iad.Launcher;
import fr.univ.iad.agents.CommandCenterAgent.Strategy;
import fr.univ.iad.comm.SimulationEvent;
import fr.univ.iad.comm.SimulationEventManager;
import fr.univ.iad.config.GameConfig;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.ReplayBuffer;
import fr.univ.iad.core.SimulationController;
import fr.univ.iad.core.SimulationSnapshot;
import fr.univ.iad.experiments.BatchRunner;
import fr.univ.iad.experiments.ChartMaker;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Hashtable;

/**
 * Redesigned, feature-complete Swing GUI for Disaster Rescue MAS.
 * Designed for intuitive oral defense presentations and interactive examination.
 */
public class MainWindow extends JFrame implements SimulationEventManager.Listener {
    private static final long serialVersionUID = 1L;

    private final GameConfig config;
    private final GridPanel gridPanel;
    private final SidePanel sidePanel;

    // Controls
    private final JButton pauseResumeBtn = new JButton("⏸️ Pause");
    private final JButton stepBtn = new JButton("⏭️ Pas (+1)");
    private final JButton stepBackBtn = new JButton("⏮️ (-1)");
    private final JSlider speedSlider = new JSlider(1, 6, 3);
    private final JLabel speedLabel = new JLabel("Vitesse: 1.0x");
    private final JTextField seedField = new JTextField("42", 4);
    private final JButton restartBtn = new JButton("🔄 Relancer");
    private final JToggleButton viewModeToggle = new JToggleButton("✨ Mode Simple", true);
    private final JComboBox<String> fogCombo = new JComboBox<>(new String[]{"Vue Complète (Réalité)", "Vue Command Center", "Vue Agent Sélectionné"});
    private final JToggleButton reasoningToggle = new JToggleButton("Tracé Raisonnement A*", true);
    private final JCheckBox autoPauseCheck = new JCheckBox("Pause sur événements clés", false);
    private final JToggleButton themeToggle = new JToggleButton("🌙 Sombre", true);
    private final JButton guidedDemoBtn = new JButton("🎬 Démo Guidée");
    private final JButton optionsBtn = new JButton("⚙️ Options");
    private final JButton helpBtn = new JButton("❓ Aide");
    private final JButton screenshotBtn = new JButton("📷 Capture");

    // Bottom Bar
    private final JSlider timelineSlider = new JSlider(0, 200, 0);
    private final JLabel statusLineLabel = new JLabel("Turn 0/200 | Rescued 0/9 | Lost 0/9 | Score 0 | Strategy EXPLORE | Explored 0.0%");

    // Tabs
    private final JTabbedPane tabbedPane = new JTabbedPane();
    private JPanel liveMetricsPanel;
    private JPanel experimentsTabPanel;

    // JFreeChart real-time series
    private final XYSeries rescuedSeries = new XYSeries("Rescued");
    private final XYSeries lostSeries = new XYSeries("Lost");
    private final XYSeries fireSeries = new XYSeries("Active Fires");
    private final XYSeries exploredSeries = new XYSeries("Explored %");

    private SimulationSnapshot latestSnapshot;

    public MainWindow(GameConfig config) {
        super("Disaster Rescue - Multi-Agent System (JADE Platform)");
        this.config = config;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1360, 840);
        setMinimumSize(new Dimension(1024, 768));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        this.gridPanel = new GridPanel();
        this.sidePanel = new SidePanel();

        // Connect selection between grid and side panel
        gridPanel.setSelectionListener(new GridPanel.SelectionListener() {
            @Override
            public void onAgentSelected(String agentName) {
                // Focus agent
            }

            @Override
            public void onVictimSelected(int victimId) {
                // Focus victim
            }
        });
        sidePanel.setVictimSelectCallback(victimId -> gridPanel.setSelectedVictim(victimId));

        // Tab 1: Live Mission
        JPanel liveMissionPanel = new JPanel(new BorderLayout(4, 4));
        liveMissionPanel.add(gridPanel, BorderLayout.CENTER);
        liveMissionPanel.add(sidePanel, BorderLayout.EAST);

        // Tab 2: Live Metrics (JFreeChart)
        createLiveMetricsTab();

        // Tab 3: Batch Experiments
        createExperimentsTab();

        tabbedPane.addTab("🗺️ Live Mission", liveMissionPanel);
        tabbedPane.addTab("📈 Live Metrics (Real-Time)", liveMetricsPanel);
        tabbedPane.addTab("🔬 Batch Experiments & Stats", experimentsTabPanel);

        // North Panel: Toolbar + Controls
        JPanel northPanel = new JPanel(new BorderLayout());
        northPanel.add(createTopToolBar(), BorderLayout.NORTH);
        add(northPanel, BorderLayout.NORTH);

        // Center Panel: Tabs
        add(tabbedPane, BorderLayout.CENTER);

        // South Panel: Timeline Scrubber + Status + 2-Row Compact Legend
        JPanel southPanel = new JPanel(new BorderLayout());
        southPanel.add(createTimelineBar(), BorderLayout.NORTH);
        southPanel.add(createLegendPanel(), BorderLayout.SOUTH);
        add(southPanel, BorderLayout.SOUTH);

        // Setup keyboard shortcuts
        setupKeyBindings();

        // Subscribe to simulation events
        SimulationEventManager.getInstance().addListener(this);

        // Initialize values
        seedField.setText(String.valueOf(config.getSeed()));
    }

    private JToolBar createTopToolBar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 4));
        bar.setBackground(new Color(238, 241, 246));
        bar.setBorder(new EmptyBorder(4, 8, 4, 8));

        // Group 1: Contrôles de Simulation
        pauseResumeBtn.setFont(new Font("SansSerif", Font.BOLD, 12));
        pauseResumeBtn.setBackground(new Color(41, 128, 185));
        pauseResumeBtn.setForeground(Color.WHITE);
        pauseResumeBtn.setFocusPainted(false);
        pauseResumeBtn.addActionListener(e -> togglePlayPause());
        bar.add(pauseResumeBtn);

        stepBtn.setFont(new Font("SansSerif", Font.PLAIN, 11));
        stepBtn.setFocusPainted(false);
        stepBtn.addActionListener(e -> stepForward());
        bar.add(stepBtn);

        restartBtn.setFont(new Font("SansSerif", Font.PLAIN, 11));
        restartBtn.setFocusPainted(false);
        restartBtn.addActionListener(e -> restartWithCurrentSeed());
        bar.add(restartBtn);

        speedSlider.setPreferredSize(new Dimension(90, 22));
        speedSlider.setMajorTickSpacing(1);
        speedSlider.setPaintTicks(true);
        speedSlider.setSnapToTicks(true);
        speedSlider.addChangeListener(e -> updateSpeedFromSlider());
        bar.add(speedSlider);
        speedLabel.setFont(new Font("SansSerif", Font.PLAIN, 10));
        bar.add(speedLabel);

        bar.addSeparator(new Dimension(10, 24));

        // Group 2: Scénario & Démo
        JLabel seedLbl = new JLabel("Graine :");
        seedLbl.setFont(new Font("SansSerif", Font.PLAIN, 11));
        bar.add(seedLbl);
        seedField.setPreferredSize(new Dimension(48, 22));
        bar.add(seedField);

        guidedDemoBtn.setFont(new Font("SansSerif", Font.BOLD, 11));
        guidedDemoBtn.setBackground(new Color(243, 156, 18));
        guidedDemoBtn.setForeground(Color.WHITE);
        guidedDemoBtn.setFocusPainted(false);
        guidedDemoBtn.addActionListener(e -> launchGuidedDemo());
        bar.add(guidedDemoBtn);

        bar.addSeparator(new Dimension(10, 24));

        // Group 3: Bascule Mode Simple / Expert
        viewModeToggle.setFont(new Font("SansSerif", Font.BOLD, 11));
        viewModeToggle.setBackground(new Color(39, 174, 96));
        viewModeToggle.setForeground(Color.WHITE);
        viewModeToggle.setFocusPainted(false);
        viewModeToggle.addActionListener(e -> {
            boolean simple = viewModeToggle.isSelected();
            viewModeToggle.setText(simple ? "✨ Mode Simple" : "🔬 Mode Expert");
            viewModeToggle.setBackground(simple ? new Color(39, 174, 96) : new Color(52, 73, 94));
            sidePanel.setSimpleMode(simple);
        });
        bar.add(viewModeToggle);

        // Group 4: Options Menu (regroupant les contrôles avancés pour ne pas encombrer)
        optionsBtn.setFont(new Font("SansSerif", Font.PLAIN, 11));
        optionsBtn.setFocusPainted(false);
        optionsBtn.addActionListener(e -> showOptionsMenu(optionsBtn));
        bar.add(optionsBtn);

        themeToggle.setFont(new Font("SansSerif", Font.PLAIN, 11));
        themeToggle.setFocusPainted(false);
        themeToggle.addActionListener(e -> {
            boolean dark = themeToggle.isSelected();
            themeToggle.setText(dark ? "🌙 Sombre" : "☀️ Clair");
            gridPanel.setDarkMode(dark);
        });
        bar.add(themeToggle);

        helpBtn.setFont(new Font("SansSerif", Font.BOLD, 11));
        helpBtn.setFocusPainted(false);
        helpBtn.addActionListener(e -> showHelpGuide());
        bar.add(helpBtn);

        return bar;
    }

    private void showOptionsMenu(Component parent) {
        JPopupMenu menu = new JPopupMenu();

        JMenuItem fogTitle = new JMenuItem("--- Brouillard de Guerre ---");
        fogTitle.setEnabled(false);
        menu.add(fogTitle);

        JMenuItem fogTruth = new JMenuItem("• Vue Complète (Réalité du terrain)");
        fogTruth.addActionListener(e -> gridPanel.setFogMode(GridPanel.FogMode.GROUND_TRUTH));
        menu.add(fogTruth);

        JMenuItem fogCommand = new JMenuItem("• Vue Centre de Commandement");
        fogCommand.addActionListener(e -> gridPanel.setFogMode(GridPanel.FogMode.COMMAND_CENTER));
        menu.add(fogCommand);

        JMenuItem fogAgent = new JMenuItem("• Vue Agent Sélectionné");
        fogAgent.addActionListener(e -> gridPanel.setFogMode(GridPanel.FogMode.SELECTED_AGENT));
        menu.add(fogAgent);

        menu.addSeparator();

        JCheckBoxMenuItem aStarItem = new JCheckBoxMenuItem("Tracé du raisonnement A* des sauveteurs", reasoningToggle.isSelected());
        aStarItem.addActionListener(e -> {
            reasoningToggle.setSelected(aStarItem.isSelected());
            gridPanel.setReasoningOverlayEnabled(aStarItem.isSelected());
        });
        menu.add(aStarItem);

        JCheckBoxMenuItem autoPauseItem = new JCheckBoxMenuItem("Pause automatique lors des alertes critiques", autoPauseCheck.isSelected());
        autoPauseItem.addActionListener(e -> {
            autoPauseCheck.setSelected(autoPauseItem.isSelected());
            SimulationController.getInstance().setAutoPauseOnKeyEvents(autoPauseItem.isSelected());
        });
        menu.add(autoPauseItem);

        menu.addSeparator();

        JMenuItem snapItem = new JMenuItem("📷 Prendre une capture d'écran de la ville");
        snapItem.addActionListener(e -> takeScreenshot());
        menu.add(snapItem);

        menu.show(parent, 0, parent.getHeight());
    }

    private JPanel createTimelineBar() {
        JPanel bar = new JPanel(new BorderLayout(6, 2));
        bar.setBorder(new EmptyBorder(3, 8, 3, 8));
        bar.setBackground(new Color(230, 235, 242));

        timelineSlider.setPaintTicks(true);
        timelineSlider.setMajorTickSpacing(25);
        timelineSlider.setMinorTickSpacing(5);
        timelineSlider.addChangeListener(e -> {
            if (timelineSlider.getValueIsAdjusting()) {
                int targetTurn = timelineSlider.getValue();
                SimulationSnapshot historical = SimulationController.getInstance().getReplayBuffer().getSnapshot(targetTurn);
                if (historical != null) {
                    SimulationController.getInstance().setReplayTurn(targetTurn);
                    renderSnapshot(historical);
                }
            }
        });

        statusLineLabel.setFont(new Font("SansSerif", Font.PLAIN, 10));
        statusLineLabel.setForeground(new Color(80, 85, 95));

        bar.add(timelineSlider, BorderLayout.NORTH);
        bar.add(statusLineLabel, BorderLayout.SOUTH);
        return bar;
    }

    private JPanel createLegendPanel() {
        JPanel legend = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 2));
        legend.setBorder(new EmptyBorder(3, 8, 3, 8));
        legend.setBackground(new Color(245, 247, 250));

        legend.add(createLegendItem(new Color(39, 174, 96), "🏥 Hôpitaux (Dépôt)"));
        legend.add(createLegendItem(new Color(231, 76, 60), "🔥 Incendie actif"));
        legend.add(createLegendItem(new Color(55, 58, 66), "🧱 Décombres"));
        legend.add(createLegendItem(new Color(80, 75, 72), "💨 Cendres sûres"));
        legend.add(createLegendItem(new Color(241, 196, 15), "👤 Survivants"));
        legend.add(createLegendItem(GridPanel.RESCUER_COLORS[0], "🚒 Sauveteurs BDI"));
        legend.add(createLegendItem(GridPanel.DRONE_COLOR, "🛸 Drones Scouts"));

        return legend;
    }

    private JPanel createLegendItem(Color color, String text) {
        JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 1));
        item.setOpaque(false);

        JLabel swatch = new JLabel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                g.setColor(color);
                g.fillRoundRect(0, 1, 12, 12, 3, 3);
                g.setColor(Color.DARK_GRAY);
                g.drawRoundRect(0, 1, 12, 12, 3, 3);
            }
        };
        swatch.setPreferredSize(new Dimension(14, 14));

        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", Font.PLAIN, 10));
        label.setForeground(new Color(70, 75, 85));

        item.add(swatch);
        item.add(label);
        return item;
    }

    private void createLiveMetricsTab() {
        liveMetricsPanel = new JPanel(new GridLayout(2, 1, 6, 6));
        liveMetricsPanel.setBorder(new EmptyBorder(8, 8, 8, 8));

        // Chart 1: Victims Rescued & Lost over time
        XYSeriesCollection victimsDs = new XYSeriesCollection();
        victimsDs.addSeries(rescuedSeries);
        victimsDs.addSeries(lostSeries);

        NumberAxis vxAxis = new NumberAxis("Turn");
        NumberAxis vyAxis = new NumberAxis("Victims");
        XYLineAndShapeRenderer vRenderer = new XYLineAndShapeRenderer(true, true);
        vRenderer.setSeriesPaint(0, new Color(39, 174, 96)); // Rescued Green
        vRenderer.setSeriesPaint(1, new Color(192, 57, 43)); // Lost Red
        XYPlot vPlot = new XYPlot(victimsDs, vxAxis, vyAxis, vRenderer);
        JFreeChart vChart = new JFreeChart("Survivors Rescued & Lost Over Time", JFreeChart.DEFAULT_TITLE_FONT, vPlot, true);
        liveMetricsPanel.add(new ChartPanel(vChart));

        // Chart 2: Fire propagation and Exploration %
        XYSeriesCollection envDs = new XYSeriesCollection();
        envDs.addSeries(fireSeries);
        envDs.addSeries(exploredSeries);

        NumberAxis exAxis = new NumberAxis("Turn");
        NumberAxis eyAxis = new NumberAxis("Count / Percentage");
        XYLineAndShapeRenderer envRenderer = new XYLineAndShapeRenderer(true, true);
        envRenderer.setSeriesPaint(0, new Color(231, 76, 60)); // Fire Orange/Red
        envRenderer.setSeriesPaint(1, new Color(41, 128, 185)); // Explored Blue
        XYPlot envPlot = new XYPlot(envDs, exAxis, eyAxis, envRenderer);
        JFreeChart envChart = new JFreeChart("Environmental Dynamics & Map Coverage", JFreeChart.DEFAULT_TITLE_FONT, envPlot, true);
        liveMetricsPanel.add(new ChartPanel(envChart));
    }

    private void createExperimentsTab() {
        experimentsTabPanel = new JPanel(new BorderLayout(8, 8));
        experimentsTabPanel.setBorder(new EmptyBorder(10, 10, 10, 10));

        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        JButton runBatchBtn = new JButton("▶️ Run 30 Seeds Headless Batch (Background Worker)");
        runBatchBtn.setFont(new Font("SansSerif", Font.BOLD, 12));
        runBatchBtn.setBackground(new Color(41, 128, 185));
        runBatchBtn.setForeground(Color.WHITE);

        JLabel batchStatusLabel = new JLabel("Status: Ready to execute automated experiments.");
        batchStatusLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));

        runBatchBtn.addActionListener(e -> {
            runBatchBtn.setEnabled(false);
            batchStatusLabel.setText("Status: Running 30-seed benchmark in background... please wait...");
            SwingWorker<Void, Void> worker = new SwingWorker<>() {
                @Override
                protected Void doInBackground() {
                    BatchRunner.runAllExperiments();
                    return null;
                }

                @Override
                protected void done() {
                    runBatchBtn.setEnabled(true);
                    batchStatusLabel.setText("Status: Experiments complete! Results exported to experiments/results/ and docs/figures/.");
                    JOptionPane.showMessageDialog(MainWindow.this,
                            "Batch benchmark completed successfully across all experimental configurations!\n" +
                                    "CSVs generated at experiments/results/\nCharts exported to docs/figures/",
                            "Experiments Complete", JOptionPane.INFORMATION_MESSAGE);
                }
            };
            worker.execute();
        });

        header.add(runBatchBtn);
        header.add(batchStatusLabel);
        experimentsTabPanel.add(header, BorderLayout.NORTH);

        JTextArea summaryArea = new JTextArea();
        summaryArea.setEditable(false);
        summaryArea.setFont(new Font("Monospaced", Font.PLAIN, 11));
        summaryArea.setText("EXPERIMENTAL SUMMARY & CONFIGURATIONS:\n" +
                "1. Multi-Agent Coordination (Contract Net) vs Ablation (No Communication)\n" +
                "2. Rescuer Team Scaling (2 vs 3 vs 4 Rescuers)\n" +
                "3. Reactive Drone Contribution (With Drones vs Without Drones)\n" +
                "4. BDI Reconsideration Policy (Cautious vs Bold)\n" +
                "5. Fire Speed Sensitivity (Interval 5 vs 8 vs 12)\n" +
                "6. Cognitive Strategy Selector (Dynamic vs Fixed Rescue)\n\n" +
                "Click the button above to execute all 6 configurations across 50 seeds with statistical p-values.");
        experimentsTabPanel.add(new JScrollPane(summaryArea), BorderLayout.CENTER);
    }

    private void updateSpeedFromSlider() {
        int v = speedSlider.getValue();
        int ms;
        String desc;
        switch (v) {
            case 1: ms = 1200; desc = "0.25x (1200ms)"; break;
            case 2: ms = 800;  desc = "0.5x (800ms)"; break;
            case 3: ms = 400;  desc = "1.0x (400ms)"; break;
            case 4: ms = 200;  desc = "2.0x (200ms)"; break;
            case 5: ms = 80;   desc = "5.0x (80ms)"; break;
            default: ms = 10;  desc = "Max Speed (10ms)"; break;
        }
        SimulationController.getInstance().setStepDelayMs(ms);
        speedLabel.setText("Vitesse: " + desc);
    }

    private void togglePlayPause() {
        SimulationController.getInstance().togglePause();
        boolean p = SimulationController.getInstance().isPaused();
        pauseResumeBtn.setText(p ? "▶️ Lecture" : "⏸️ Pause");
    }

    private void stepForward() {
        SimulationController.getInstance().requestSingleStep();
    }

    private void stepBack() {
        int cur = SimulationController.getInstance().getReplayTurn();
        if (cur < 0 && latestSnapshot != null) cur = latestSnapshot.turn;
        if (cur > 0) {
            int prev = cur - 1;
            SimulationSnapshot snap = SimulationController.getInstance().getReplayBuffer().getSnapshot(prev);
            if (snap != null) {
                SimulationController.getInstance().setReplayTurn(prev);
                timelineSlider.setValue(prev);
                renderSnapshot(snap);
            }
        }
    }

    private void restartWithCurrentSeed() {
        try {
            long s = Long.parseLong(seedField.getText().trim());
            config.setSeed(s);
            Launcher.launchHeadlessOrGui(config);
            dispose();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Invalid seed: " + ex.getMessage());
        }
    }

    private void launchGuidedDemo() {
        JOptionPane.showMessageDialog(this,
                "Starting Guided Demo on dramatic earthquake scenario (Seed 1001).\n" +
                        "The simulation will automatically pause and display explanatory callouts\n" +
                        "at key architectural moments:\n" +
                        "1. Victim discovery by reactive drone\n" +
                        "2. FIPA Contract Net auction\n" +
                        "3. Cognitive strategy switch to EMERGENCY\n" +
                        "4. BDI rescuer hospital drop-off",
                "Guided Demo Mode", JOptionPane.INFORMATION_MESSAGE);
        config.setSeed(1001L);
        SimulationController.getInstance().setAutoPauseOnKeyEvents(true);
        autoPauseCheck.setSelected(true);
        restartWithCurrentSeed();
    }

    private void showHelpGuide() {
        JDialog dlg = new JDialog(this, "Quick Guide: How to Interpret Disaster Rescue MAS", false);
        dlg.setSize(620, 420);
        dlg.setLocationRelativeTo(this);

        JTextArea text = new JTextArea();
        text.setEditable(false);
        text.setFont(new Font("SansSerif", Font.PLAIN, 12));
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setMargin(new Insets(10, 10, 10, 10));
        text.setText("QUICK GUIDE FOR THE JADE MULTI-AGENT RESCUE DEMO:\n\n" +
                "1. REACTIVE DRONES (Yellow/Gold Quadcopters):\n" +
                "   Fly around scouting using a Subsumption rule table: Avoid Fire > Avoid Obstacles > Explore. " +
                "   When they spot a victim or fire, they broadcast an INFORM alert to the Command Center.\n\n" +
                "2. COGNITIVE COMMAND CENTER (Cognitive Architecture):\n" +
                "   Maintains a persistent world model with fire decay. Calculates dynamic victim Urgency U(v) based on fire proximity. " +
                "   Switches strategies between EXPLORE, RESCUE, and EMERGENCY, and initiates Contract Net auctions.\n\n" +
                "3. BDI RESCUERS (Blue/Purple/Teal Trucks):\n" +
                "   Follow a full BDI cycle (Beliefs-Desires-Intentions). Bid on tasks via Contract Net based on A* path cost + fire risk. " +
                "   Carry victims to the nearest hospital and reconsider intentions if fire threatens their path (Cautious policy).\n\n" +
                "4. DYNAMIC ENVIRONMENT (Deterministic Referee):\n" +
                "   Fire spreads probabilistically to adjacent free cells every N turns. Burnt-out fire turns into ASHES (walkable, safe), " +
                "   producing an advancing firefront rather than an inescapable flood.\n\n" +
                "5. KEYBOARD SHORTCUTS:\n" +
                "   [Space]: Play/Pause | [Right/Left Arrows]: Step Forward / Step Back (Replay)\n" +
                "   [F]: Toggle Fog of War | [M]: Toggle Raw ACL Log | [R]: Restart Seed | [T]: Dark/Light Theme");

        dlg.add(new JScrollPane(text));
        dlg.setVisible(true);
    }

    private void takeScreenshot() {
        BufferedImage img = new BufferedImage(gridPanel.getWidth(), gridPanel.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();
        gridPanel.paint(g2);
        g2.dispose();

        File outDir = new File("docs/screenshots");
        outDir.mkdirs();
        File outFile = new File(outDir, "screenshot_turn_" + (latestSnapshot != null ? latestSnapshot.turn : 0) + ".png");
        try {
            ImageIO.write(img, "png", outFile);
            JOptionPane.showMessageDialog(this, "Screenshot saved to " + outFile.getAbsolutePath(), "Screenshot Captured", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Failed to save screenshot: " + e.getMessage());
        }
    }

    private void setupKeyBindings() {
        JRootPane root = getRootPane();
        InputMap im = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = root.getActionMap();

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "playPause");
        am.put("playPause", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) { togglePlayPause(); }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), "stepForward");
        am.put("stepForward", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) { stepForward(); }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0), "stepBack");
        am.put("stepBack", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) { stepBack(); }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F, 0), "toggleFog");
        am.put("toggleFog", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                int next = (fogCombo.getSelectedIndex() + 1) % 3;
                fogCombo.setSelectedIndex(next);
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_T, 0), "toggleTheme");
        am.put("toggleTheme", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                themeToggle.setSelected(!themeToggle.isSelected());
                gridPanel.setDarkMode(themeToggle.isSelected());
                themeToggle.setText(themeToggle.isSelected() ? "🌙 Dark" : "☀️ Light");
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_H, 0), "showHelp");
        am.put("showHelp", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) { showHelpGuide(); }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_R, 0), "restart");
        am.put("restart", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) { restartWithCurrentSeed(); }
        });
    }

    @Override
    public void onSimulationEvent(SimulationEvent event) {
        SwingUtilities.invokeLater(() -> {
            sidePanel.addSimulationEvent(event);

            if (event.getType() == SimulationEvent.EventType.TURN_COMPLETED && event.getPayload() instanceof SimulationSnapshot) {
                SimulationSnapshot snapshot = (SimulationSnapshot) event.getPayload();
                this.latestSnapshot = snapshot;

                if (!SimulationController.getInstance().isReplaying()) {
                    renderSnapshot(snapshot);
                }

                // Update real-time charts
                rescuedSeries.addOrUpdate((double) snapshot.turn, (double) snapshot.victimsRescued);
                lostSeries.addOrUpdate((double) snapshot.turn, (double) snapshot.victimsLost);
                fireSeries.addOrUpdate((double) snapshot.turn, (double) snapshot.activeFires.size());
                exploredSeries.addOrUpdate((double) snapshot.turn, snapshot.mapExploredPercentage);

                if (snapshot.gameOver) {
                    showGameOverSummary(snapshot);
                }
            }
        });
    }

    private void renderSnapshot(SimulationSnapshot snapshot) {
        gridPanel.updateSnapshot(snapshot);
        sidePanel.updateSnapshot(snapshot);

        timelineSlider.setMaximum(snapshot.maxTurns);
        timelineSlider.setValue(snapshot.turn);

        statusLineLabel.setText(String.format("⏪ Replay : Tour %d / %d (Glissez le curseur pour rejouer l'historique)",
                snapshot.turn, snapshot.maxTurns));
    }

    private void showGameOverSummary(SimulationSnapshot snap) {
        pauseResumeBtn.setText("▶️ Resume");
        String narrative = String.format(
                "MISSION SUMMARY:\nThe rescue team successfully saved %d of %d victims, while %d were lost to advancing fire.\n" +
                        "The simulation completed at turn %d with a final score of %d points.\n" +
                        "Drones and rescuers scouted %.1f%% of the grid city. The FIPA Contract Net protocol efficiently " +
                        "allocated rescue intentions based on dynamic urgency estimation.",
                snap.victimsRescued, snap.totalVictims, snap.victimsLost, snap.turn, snap.score, snap.mapExploredPercentage
        );

        int choice = JOptionPane.showOptionDialog(
                this, narrative, "Simulation Completed - End of Mission",
                JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null,
                new String[]{"Replay Game", "Export Report (PNG+JSON)", "Close"}, "Replay Game"
        );

        if (choice == 0) {
            SimulationController.getInstance().setReplayTurn(0);
            timelineSlider.setValue(0);
            SimulationSnapshot first = SimulationController.getInstance().getReplayBuffer().getSnapshot(0);
            if (first != null) renderSnapshot(first);
        } else if (choice == 1) {
            exportMissionReport(snap, narrative);
        }
    }

    private void exportMissionReport(SimulationSnapshot snap, String narrative) {
        File dir = new File("experiments/reports");
        dir.mkdirs();
        File jsonFile = new File(dir, "mission_report_seed_" + config.getSeed() + ".json");
        try (FileWriter w = new FileWriter(jsonFile)) {
            w.write("{\n");
            w.write("  \"seed\": " + config.getSeed() + ",\n");
            w.write("  \"finalTurn\": " + snap.turn + ",\n");
            w.write("  \"victimsRescued\": " + snap.victimsRescued + ",\n");
            w.write("  \"victimsLost\": " + snap.victimsLost + ",\n");
            w.write("  \"totalVictims\": " + snap.totalVictims + ",\n");
            w.write("  \"finalScore\": " + snap.score + ",\n");
            w.write("  \"mapExploredPct\": " + snap.mapExploredPercentage + ",\n");
            w.write("  \"narrative\": \"" + narrative.replace("\n", " ") + "\"\n");
            w.write("}\n");
            takeScreenshot();
            JOptionPane.showMessageDialog(this, "Mission Report exported to " + jsonFile.getAbsolutePath());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage());
        }
    }
}
