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
    private final HospitalWindow hospital1Window = new HospitalWindow(0);
    private final HospitalWindow hospital2Window = new HospitalWindow(1);
    private final TeamWindow teamWindow = new TeamWindow();

    // Controls
    private final JButton pauseResumeBtn = new JButton("Pause");
    private final JButton stepBtn = new JButton("Pas +1");
    private final JButton stepBackBtn = new JButton("Précédent");
    private final JSlider speedSlider = new JSlider(1, 6, 3);
    private final JLabel speedLabel = new JLabel("1.0x (900ms)");
    private final JTextField seedField = new JTextField("42", 4);
    private final JButton restartBtn = new JButton("Relancer");
    private final JToggleButton viewModeToggle = new JToggleButton("Mode simple", true);
    private final JComboBox<String> fogCombo = new JComboBox<>(new String[]{"Vue Complète (Réalité)", "Vue Command Center", "Vue Agent Sélectionné"});
    private final JToggleButton reasoningToggle = new JToggleButton("Tracé A*", true);
    private final JCheckBox autoPauseCheck = new JCheckBox("Pause sur événements clés", false);
    private final JToggleButton themeToggle = new JToggleButton("Thème sombre", true);
    private final JButton guidedDemoBtn = new JButton("Démo guidée");
    private final JButton optionsBtn = new JButton("Options");
    private final JButton helpBtn = new JButton("Aide");
    private final JButton screenshotBtn = new JButton("Capture");

    // Bottom Bar
    private final JSlider timelineSlider = new JSlider(0, 200, 0);
    private final JLabel statusLineLabel = new JLabel("Tour 0 / 200  |  Glissez le curseur pour rejouer un tour");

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
        super("Disaster Rescue — Poste de Commandement Multi-Agent (JADE)");
        UiTheme.installDefaults();
        this.config = config;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1380, 860);
        setMinimumSize(new Dimension(1080, 760));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UiTheme.BG_VOID);

        this.gridPanel = new GridPanel();
        this.sidePanel = new SidePanel();

        // Connect selection between grid and side panel
        gridPanel.setSelectionListener(new GridPanel.SelectionListener() {
            @Override
            public void onAgentSelected(String agentName) { }
            @Override
            public void onVictimSelected(int victimId) { }
        });
        sidePanel.setVictimSelectCallback(victimId -> gridPanel.setSelectedVictim(victimId));

        // Tab 1: Live Mission
        JPanel liveMissionPanel = new JPanel(new BorderLayout(0, 0));
        liveMissionPanel.setBackground(UiTheme.BG_VOID);
        liveMissionPanel.add(gridPanel, BorderLayout.CENTER);
        liveMissionPanel.add(sidePanel, BorderLayout.EAST);

        // Tab 2: Live Metrics (JFreeChart)
        createLiveMetricsTab();

        // Tab 3: Batch Experiments
        createExperimentsTab();

        tabbedPane.setFont(UiTheme.FONT_UI_BOLD);
        tabbedPane.setBackground(UiTheme.BG_SURFACE);
        tabbedPane.setForeground(UiTheme.TEXT_PRIMARY);
        tabbedPane.addTab("Mission en direct", liveMissionPanel);
        tabbedPane.addTab("Métriques temps réel", liveMetricsPanel);
        tabbedPane.addTab("Expériences (Exp 1-7)", experimentsTabPanel);

        // North Panel: Toolbar + Controls
        JPanel northPanel = new JPanel(new BorderLayout());
        northPanel.setBackground(UiTheme.BG_SURFACE);
        northPanel.add(createTopToolBar(), BorderLayout.NORTH);
        add(northPanel, BorderLayout.NORTH);

        // Center Panel: Tabs
        add(tabbedPane, BorderLayout.CENTER);

        // South Panel: Timeline Scrubber + Status + Compact Legend
        JPanel southPanel = new JPanel(new BorderLayout());
        southPanel.setBackground(UiTheme.BG_SURFACE);
        southPanel.add(createTimelineBar(), BorderLayout.NORTH);
        southPanel.add(createLegendPanel(), BorderLayout.SOUTH);
        add(southPanel, BorderLayout.SOUTH);

        // Setup keyboard shortcuts
        setupKeyBindings();

        // Subscribe to simulation events
        SimulationEventManager.getInstance().addListener(this);

        // Initialize values
        seedField.setText(String.valueOf(config.getSeed()));
        updateSpeedFromSlider();

        // Open separate live monitoring windows
        hospital1Window.setLocation(40, 40);
        hospital2Window.setLocation(40, 540);
        teamWindow.setLocation(480, 40);
        hospital1Window.setVisible(true);
        hospital2Window.setVisible(true);
        teamWindow.setVisible(true);
    }

    private JToolBar createTopToolBar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.setLayout(new BorderLayout(12, 0));
        bar.setBackground(UiTheme.BG_SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.BORDER_SUBTLE),
                new EmptyBorder(6, 12, 6, 12)
        ));

        JPanel leftGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        leftGroup.setOpaque(false);

        JLabel brandLbl = new JLabel("DISASTER RESCUE");
        brandLbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        brandLbl.setForeground(UiTheme.ACCENT_CYAN);
        brandLbl.setBorder(new EmptyBorder(0, 0, 0, 10));
        leftGroup.add(brandLbl);

        UiTheme.styleButton(pauseResumeBtn, UiTheme.ACCENT_BLUE, Color.WHITE);
        pauseResumeBtn.addActionListener(e -> togglePlayPause());
        leftGroup.add(pauseResumeBtn);

        UiTheme.styleGhostButton(stepBtn);
        stepBtn.addActionListener(e -> stepForward());
        leftGroup.add(stepBtn);

        UiTheme.styleGhostButton(restartBtn);
        restartBtn.addActionListener(e -> restartWithCurrentSeed());
        leftGroup.add(restartBtn);

        speedSlider.setPreferredSize(new Dimension(88, 24));
        speedSlider.setBackground(UiTheme.BG_SURFACE);
        speedSlider.setForeground(UiTheme.ACCENT_CYAN);
        speedSlider.setMajorTickSpacing(1);
        speedSlider.setPaintTicks(true);
        speedSlider.setSnapToTicks(true);
        speedSlider.addChangeListener(e -> updateSpeedFromSlider());
        leftGroup.add(speedSlider);

        speedLabel.setFont(UiTheme.FONT_MONO);
        speedLabel.setForeground(UiTheme.TEXT_MUTED);
        leftGroup.add(speedLabel);

        JPanel rightGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rightGroup.setOpaque(false);

        JLabel seedLbl = new JLabel("Graine");
        seedLbl.setFont(UiTheme.FONT_SMALL);
        seedLbl.setForeground(UiTheme.TEXT_MUTED);
        rightGroup.add(seedLbl);

        seedField.setPreferredSize(new Dimension(50, 26));
        seedField.setHorizontalAlignment(SwingConstants.CENTER);
        seedField.setFont(UiTheme.FONT_MONO);
        seedField.setBorder(BorderFactory.createLineBorder(UiTheme.BORDER_SUBTLE));
        rightGroup.add(seedField);

        UiTheme.styleButton(guidedDemoBtn, UiTheme.ACCENT_AMBER, new Color(20, 14, 4));
        guidedDemoBtn.addActionListener(e -> launchGuidedDemo());
        rightGroup.add(guidedDemoBtn);

        UiTheme.styleGhostButton(optionsBtn);
        optionsBtn.addActionListener(e -> showOptionsMenu(optionsBtn));
        rightGroup.add(optionsBtn);

        bar.add(leftGroup, BorderLayout.WEST);
        bar.add(rightGroup, BorderLayout.EAST);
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

        JCheckBoxMenuItem darkItem = new JCheckBoxMenuItem("Thème sombre sur la carte", themeToggle.isSelected());
        darkItem.addActionListener(e -> {
            themeToggle.setSelected(darkItem.isSelected());
            gridPanel.setDarkMode(darkItem.isSelected());
        });
        menu.add(darkItem);

        JMenuItem snapItem = new JMenuItem("Prendre une capture d'écran");
        snapItem.addActionListener(e -> takeScreenshot());
        menu.add(snapItem);

        JMenuItem helpItem = new JMenuItem("Guide / Raccourcis clavier");
        helpItem.addActionListener(e -> showHelpGuide());
        menu.add(helpItem);

        menu.addSeparator();

        JMenuItem h1Item = new JMenuItem("Fenêtre Hôpital #1");
        h1Item.addActionListener(e -> { hospital1Window.setVisible(true); hospital1Window.toFront(); });
        menu.add(h1Item);

        JMenuItem h2Item = new JMenuItem("Fenêtre Hôpital #2");
        h2Item.addActionListener(e -> { hospital2Window.setVisible(true); hospital2Window.toFront(); });
        menu.add(h2Item);

        JMenuItem teamItem = new JMenuItem("Fenêtre Équipe (Sauveteurs & Drones)");
        teamItem.addActionListener(e -> { teamWindow.setVisible(true); teamWindow.toFront(); });
        menu.add(teamItem);

        menu.addSeparator();

        JMenuItem staticDemoItem = new JMenuItem("Exemple statique (Seed 9999)");
        staticDemoItem.addActionListener(e -> {
            seedField.setText("9999");
            restartWithCurrentSeed();
        });
        menu.add(staticDemoItem);

        menu.show(parent, 0, parent.getHeight());
    }

    private JPanel createTimelineBar() {
        JPanel bar = new JPanel(new BorderLayout(10, 4));
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 1, 0, UiTheme.BORDER_SUBTLE),
                new EmptyBorder(4, 12, 4, 12)
        ));
        bar.setBackground(UiTheme.BG_SURFACE);

        timelineSlider.setBackground(UiTheme.BG_SURFACE);
        timelineSlider.setForeground(UiTheme.ACCENT_CYAN);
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

        statusLineLabel.setFont(UiTheme.FONT_MONO);
        statusLineLabel.setForeground(UiTheme.TEXT_MUTED);

        bar.add(timelineSlider, BorderLayout.CENTER);
        bar.add(statusLineLabel, BorderLayout.EAST);
        return bar;
    }

    private JPanel createLegendPanel() {
        JPanel legend = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 4));
        legend.setBorder(new EmptyBorder(4, 10, 5, 10));
        legend.setBackground(UiTheme.BG_VOID);

        legend.add(createLegendItem(new Color(16, 185, 129), "Hôpitaux"));
        legend.add(createLegendItem(new Color(239, 68, 68), "Feu actif"));
        legend.add(createLegendItem(new Color(65, 72, 86), "Décombres"));
        legend.add(createLegendItem(new Color(105, 98, 92), "Cendres sûres"));
        legend.add(createLegendItem(new Color(245, 158, 11), "Victimes"));
        legend.add(createLegendItem(GridPanel.RESCUER_COLORS[0], "Sauveteurs BDI"));
        legend.add(createLegendItem(GridPanel.DRONE_COLOR, "Drones réactifs"));

        return legend;
    }

    private JPanel createLegendItem(Color color, String text) {
        JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        item.setOpaque(false);

        JLabel swatch = new JLabel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(color);
                g2.fillRoundRect(0, 2, 11, 11, 4, 4);
                g2.dispose();
            }
        };
        swatch.setPreferredSize(new Dimension(13, 14));

        JLabel label = new JLabel(text);
        label.setFont(UiTheme.FONT_SMALL);
        label.setForeground(UiTheme.TEXT_MUTED);

        item.add(swatch);
        item.add(label);
        return item;
    }

    private void createLiveMetricsTab() {
        liveMetricsPanel = new JPanel(new GridLayout(2, 1, 10, 10));
        liveMetricsPanel.setBackground(UiTheme.BG_VOID);
        liveMetricsPanel.setBorder(new EmptyBorder(10, 10, 10, 10));

        XYSeriesCollection victimsDs = new XYSeriesCollection();
        victimsDs.addSeries(rescuedSeries);
        victimsDs.addSeries(lostSeries);

        NumberAxis vxAxis = new NumberAxis("Tour");
        NumberAxis vyAxis = new NumberAxis("Victimes");
        XYLineAndShapeRenderer vRenderer = new XYLineAndShapeRenderer(true, false);
        vRenderer.setSeriesPaint(0, UiTheme.ACCENT_EMERALD);
        vRenderer.setSeriesPaint(1, UiTheme.ACCENT_CRIMSON);
        vRenderer.setSeriesStroke(0, new BasicStroke(2.2f));
        vRenderer.setSeriesStroke(1, new BasicStroke(2.2f));
        XYPlot vPlot = new XYPlot(victimsDs, vxAxis, vyAxis, vRenderer);
        styleDarkPlot(vPlot, vxAxis, vyAxis);
        JFreeChart vChart = new JFreeChart("Évolution des évacuations et pertes", UiTheme.FONT_TITLE, vPlot, true);
        styleDarkChart(vChart);
        liveMetricsPanel.add(new ChartPanel(vChart));

        XYSeriesCollection envDs = new XYSeriesCollection();
        envDs.addSeries(fireSeries);
        envDs.addSeries(exploredSeries);

        NumberAxis exAxis = new NumberAxis("Tour");
        NumberAxis eyAxis = new NumberAxis("Foyers / % exploré");
        XYLineAndShapeRenderer envRenderer = new XYLineAndShapeRenderer(true, false);
        envRenderer.setSeriesPaint(0, UiTheme.ACCENT_AMBER);
        envRenderer.setSeriesPaint(1, UiTheme.ACCENT_CYAN);
        envRenderer.setSeriesStroke(0, new BasicStroke(2.2f));
        envRenderer.setSeriesStroke(1, new BasicStroke(2.2f));
        XYPlot envPlot = new XYPlot(envDs, exAxis, eyAxis, envRenderer);
        styleDarkPlot(envPlot, exAxis, eyAxis);
        JFreeChart envChart = new JFreeChart("Propagation du feu et couverture de la carte", UiTheme.FONT_TITLE, envPlot, true);
        styleDarkChart(envChart);
        liveMetricsPanel.add(new ChartPanel(envChart));
    }

    private void styleDarkPlot(XYPlot plot, NumberAxis xAxis, NumberAxis yAxis) {
        plot.setBackgroundPaint(UiTheme.BG_VOID);
        plot.setDomainGridlinePaint(UiTheme.BORDER_SUBTLE);
        plot.setRangeGridlinePaint(UiTheme.BORDER_SUBTLE);
        plot.setOutlinePaint(UiTheme.BORDER_SUBTLE);
        xAxis.setLabelPaint(UiTheme.TEXT_MUTED);
        xAxis.setTickLabelPaint(UiTheme.TEXT_MUTED);
        yAxis.setLabelPaint(UiTheme.TEXT_MUTED);
        yAxis.setTickLabelPaint(UiTheme.TEXT_MUTED);
    }

    private void styleDarkChart(JFreeChart chart) {
        chart.setBackgroundPaint(UiTheme.BG_SURFACE);
        chart.getTitle().setPaint(UiTheme.TEXT_PRIMARY);
        if (chart.getLegend() != null) {
            chart.getLegend().setBackgroundPaint(UiTheme.BG_SURFACE);
            chart.getLegend().setItemPaint(UiTheme.TEXT_PRIMARY);
        }
    }

    private void createExperimentsTab() {
        experimentsTabPanel = new JPanel(new BorderLayout(10, 10));
        experimentsTabPanel.setBackground(UiTheme.BG_VOID);
        experimentsTabPanel.setBorder(new EmptyBorder(12, 12, 12, 12));

        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 8));
        header.setBackground(UiTheme.BG_CARD);
        header.setBorder(UiTheme.cardBorder());

        JButton runBatchBtn = new JButton("Lancer les 8 expériences (50 graines chacune)");
        UiTheme.styleButton(runBatchBtn, UiTheme.ACCENT_BLUE, Color.WHITE);

        JLabel batchStatusLabel = new JLabel("Prêt à exécuter la campagne statistique.");
        batchStatusLabel.setFont(UiTheme.FONT_UI);
        batchStatusLabel.setForeground(UiTheme.TEXT_MUTED);

        runBatchBtn.addActionListener(e -> {
            runBatchBtn.setEnabled(false);
            batchStatusLabel.setText("Exécution en cours en arrière-plan...");
            SwingWorker<Void, Void> worker = new SwingWorker<>() {
                @Override
                protected Void doInBackground() {
                    BatchRunner.runAllExperiments();
                    return null;
                }

                @Override
                protected void done() {
                    runBatchBtn.setEnabled(true);
                    batchStatusLabel.setText("Terminé : CSV exportés dans experiments/results/ et graphes dans docs/figures/.");
                    JOptionPane.showMessageDialog(MainWindow.this,
                            "Campagne terminée sur les 7 expériences (Exp 1 à Exp 7) !\n" +
                                    "Résultats : experiments/results/\nGraphes : docs/figures/",
                            "Expériences terminées", JOptionPane.INFORMATION_MESSAGE);
                }
            };
            worker.execute();
        });

        header.add(runBatchBtn);
        header.add(batchStatusLabel);
        experimentsTabPanel.add(header, BorderLayout.NORTH);

        JTextArea summaryArea = new JTextArea();
        summaryArea.setEditable(false);
        summaryArea.setFont(UiTheme.FONT_MONO);
        summaryArea.setBackground(UiTheme.BG_SURFACE);
        summaryArea.setForeground(UiTheme.TEXT_PRIMARY);
        summaryArea.setBorder(new EmptyBorder(12, 14, 12, 14));
        summaryArea.setText("PROTOCOLE EXPÉRIMENTAL (50 GRAINES APPARIÉES PAR CONFIGURATION) :\n\n" +
                "1. Exp 1  : Coordination Contract Net vs Sans Communication (20x20)\n" +
                "2. Exp 1b : Rareté d'information (30x30, rayon de vision = 1)\n" +
                "3. Exp 2  : Mise à l'échelle de l'équipe (2 vs 3 vs 4 sauveteurs)\n" +
                "4. Exp 3  : Apport des drones réactifs (Avec vs Sans drones)\n" +
                "5. Exp 4  : Politique BDI (CAUTIOUS vs BOLD)\n" +
                "6. Exp 5  : Sensibilité à la vitesse du feu (Intervalle 5 vs 8 vs 12)\n" +
                "7. Exp 6  : Sélecteur cognitif de stratégie (DYNAMIC vs FIXED_RESCUE)\n" +
                "8. Exp 7  : Superviseur Agentic AI + RAG Vectoriel (Avec vs Sans Conseiller IA)\n\n" +
                "Cliquez ci-dessus pour exécuter l'ensemble des runs et regénérer CSV + graphes PNG.");
        JScrollPane expScroll = new JScrollPane(summaryArea);
        UiTheme.styleScrollPane(expScroll);
        experimentsTabPanel.add(expScroll, BorderLayout.CENTER);
    }

    private void updateSpeedFromSlider() {
        int v = speedSlider.getValue();
        int ms;
        String desc;
        switch (v) {
            case 1: ms = 2000; desc = "0.25x (2000ms)"; break;
            case 2: ms = 1400; desc = "0.5x (1400ms)"; break;
            case 3: ms = 900;  desc = "1.0x (900ms)"; break;
            case 4: ms = 550;  desc = "1.5x (550ms)"; break;
            case 5: ms = 300;  desc = "3.0x (300ms)"; break;
            default: ms = 120; desc = "6.0x (120ms)"; break;
        }
        SimulationController.getInstance().setStepDelayMs(ms);
        speedLabel.setText(desc);
    }

    private void togglePlayPause() {
        SimulationController.getInstance().togglePause();
        boolean p = SimulationController.getInstance().isPaused();
        pauseResumeBtn.setText(p ? "Reprendre" : "Pause");
    }

    private void stepForward() {
        SimulationController.getInstance().requestSingleStep();
        pauseResumeBtn.setText("Reprendre");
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
                themeToggle.setText(themeToggle.isSelected() ? "Thème sombre" : "Thème clair");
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
        hospital1Window.updateSnapshot(snapshot);
        hospital2Window.updateSnapshot(snapshot);
        teamWindow.updateSnapshot(snapshot);

        timelineSlider.setMaximum(snapshot.maxTurns);
        timelineSlider.setValue(snapshot.turn);
        pauseResumeBtn.setText(SimulationController.getInstance().isPaused() ? "Reprendre" : "Pause");

        statusLineLabel.setText(String.format("Tour %d / %d  |  Sauvés %d/%d  |  Score %d",
                snapshot.turn, snapshot.maxTurns, snapshot.victimsRescued, snapshot.totalVictims, snapshot.score));
    }

    @Override
    public void dispose() {
        hospital1Window.dispose();
        hospital2Window.dispose();
        teamWindow.dispose();
        super.dispose();
    }

    private void showGameOverSummary(SimulationSnapshot snap) {
        pauseResumeBtn.setText("Reprendre");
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
