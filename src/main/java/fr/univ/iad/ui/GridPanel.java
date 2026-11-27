package fr.univ.iad.ui;

import fr.univ.iad.core.CellType;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.SimulationSnapshot;
import fr.univ.iad.core.SimulationSnapshot.AgentSnapshot;
import fr.univ.iad.core.SimulationSnapshot.VictimSnapshot;
import fr.univ.iad.core.SimulationSnapshot.VisualPulse;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.*;
import java.util.List;

/**
 * High-performance Java2D rendering panel for the 20x20 Disaster Rescue simulation.
 * Includes 60 FPS movement interpolation, color-blind accessible symbology,
 * animated fire flicker, ashes, warning hatches, A* trajectory overlays, and hover tooltips.
 */
public class GridPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    public enum FogMode {
        GROUND_TRUTH,
        COMMAND_CENTER,
        SELECTED_AGENT
    }

    // Rescuer accent colors (Color-blind friendly)
    public static final Color[] RESCUER_COLORS = {
            new Color(41, 128, 185),   // Rescuer 1: Bold Blue
            new Color(142, 68, 173),  // Rescuer 2: Royal Purple
            new Color(22, 160, 133),  // Rescuer 3: Deep Teal
            new Color(211, 84, 0)     // Rescuer 4: Burnt Orange
    };

    public static final Color DRONE_COLOR = new Color(243, 156, 18); // Amber Gold

    private SimulationSnapshot currentSnapshot;
    private FogMode fogMode = FogMode.GROUND_TRUTH;
    private boolean reasoningOverlayEnabled = true;
    private boolean darkMode = true;
    private String selectedAgentName = null;
    private Integer selectedVictimId = null;

    // Animation & interpolation state
    private float animationProgress = 1.0f; // 0.0 -> 1.0 between turns
    private long lastTurnReceivedTime = System.currentTimeMillis();
    private int animationFrame = 0;
    private final javax.swing.Timer animTimer;

    // Hover tooltip tracking
    private Position hoveredCell = null;

    // Active message pulse animations
    private final List<VisualPulse> activePulses = Collections.synchronizedList(new ArrayList<>());

    // Listener for agent/victim click selection
    public interface SelectionListener {
        void onAgentSelected(String agentName);
        void onVictimSelected(int victimId);
    }
    private SelectionListener selectionListener;

    public GridPanel() {
        setBackground(new Color(24, 26, 31));
        setDoubleBuffered(true);

        // 60 FPS repaint timer (~16ms)
        animTimer = new javax.swing.Timer(16, e -> {
            animationFrame++;
            long elapsed = System.currentTimeMillis() - lastTurnReceivedTime;
            // Scale interpolation over ~250ms or current speed
            animationProgress = Math.min(1.0f, elapsed / 250.0f);
            repaint();
        });
        animTimer.start();

        // Mouse listeners for click selection and hover tooltips
        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                Position p = getCellAt(e.getX(), e.getY());
                if (!Objects.equals(hoveredCell, p)) {
                    hoveredCell = p;
                    updateHoverTooltip(e.getX(), e.getY());
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                Position p = getCellAt(e.getX(), e.getY());
                if (p != null && currentSnapshot != null) {
                    // Check if clicked an agent
                    for (AgentSnapshot a : currentSnapshot.agents) {
                        if (a.position.equals(p)) {
                            selectedAgentName = a.name;
                            selectedVictimId = null;
                            if (selectionListener != null) selectionListener.onAgentSelected(a.name);
                            repaint();
                            return;
                        }
                    }
                    // Check if clicked a victim
                    for (VictimSnapshot v : currentSnapshot.victims) {
                        if (v.position.equals(p)) {
                            selectedVictimId = v.id;
                            selectedAgentName = null;
                            if (selectionListener != null) selectionListener.onVictimSelected(v.id);
                            repaint();
                            return;
                        }
                    }
                    // Clicked empty cell -> deselect
                    selectedAgentName = null;
                    selectedVictimId = null;
                    repaint();
                }
            }
        };
        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
    }

    public void setSelectionListener(SelectionListener listener) {
        this.selectionListener = listener;
    }

    public void updateSnapshot(SimulationSnapshot snapshot) {
        this.currentSnapshot = snapshot;
        this.lastTurnReceivedTime = System.currentTimeMillis();
        this.animationProgress = 0.0f;

        if (snapshot != null && snapshot.visualPulses != null) {
            synchronized (activePulses) {
                activePulses.addAll(snapshot.visualPulses);
            }
        }
        repaint();
    }

    public void setFogMode(FogMode mode) {
        this.fogMode = mode;
        repaint();
    }

    public FogMode getFogMode() { return fogMode; }

    public void setReasoningOverlayEnabled(boolean enabled) {
        this.reasoningOverlayEnabled = enabled;
        repaint();
    }

    public boolean isReasoningOverlayEnabled() { return reasoningOverlayEnabled; }

    public void setDarkMode(boolean dark) {
        this.darkMode = dark;
        setBackground(dark ? new Color(24, 26, 31) : new Color(240, 243, 248));
        repaint();
    }

    public boolean isDarkMode() { return darkMode; }

    public void setSelectedAgent(String name) {
        this.selectedAgentName = name;
        this.selectedVictimId = null;
        repaint();
    }

    public void setSelectedVictim(int id) {
        this.selectedVictimId = id;
        this.selectedAgentName = null;
        repaint();
    }

    public void triggerMessagePulse(Position from, Position to, String label, Color color) {
        if (from != null && to != null) {
            activePulses.add(new VisualPulse(from, to, label, color));
        }
    }

    private Position getCellAt(int mx, int my) {
        if (currentSnapshot == null) return null;
        int cols = currentSnapshot.width;
        int rows = currentSnapshot.height;

        int availableWidth = getWidth() - 20;
        int availableHeight = getHeight() - 20;
        int cellSize = Math.max(16, Math.min(availableWidth / cols, availableHeight / rows));
        int offsetX = (getWidth() - cellSize * cols) / 2;
        int offsetY = (getHeight() - cellSize * rows) / 2;

        int cx = (mx - offsetX) / cellSize;
        int cy = (my - offsetY) / cellSize;

        if (cx >= 0 && cx < cols && cy >= 0 && cy < rows) {
            return new Position(cx, cy);
        }
        return null;
    }

    private void updateHoverTooltip(int mx, int my) {
        if (hoveredCell == null || currentSnapshot == null) {
            setToolTipText(null);
            return;
        }

        CellType type = currentSnapshot.gridCopy[hoveredCell.getX()][hoveredCell.getY()];
        StringBuilder tip = new StringBuilder("<html><body style='font-family:sans-serif; padding:4px;'>");
        tip.append("<b>Cell ").append(hoveredCell).append("</b>: ").append(type).append("<br/>");

        if (currentSnapshot.activeFires.contains(hoveredCell)) {
            tip.append("<span style='color:red;'><b>ACTIVE FIRE</b></span><br/>");
        } else if (currentSnapshot.ashes.contains(hoveredCell)) {
            tip.append("<span style='color:gray;'>ASHES (Safe, non-flammable)</span><br/>");
        } else if (currentSnapshot.warningHatchCells.contains(hoveredCell)) {
            tip.append("<span style='color:orange;'>⚠️ Warning: Fire spreading imminent!</span><br/>");
        }

        for (VictimSnapshot v : currentSnapshot.victims) {
            if (v.position.equals(hoveredCell)) {
                tip.append("<span style='color:#e67e22;'><b>Victim #").append(v.id).append("</b> (");
                if (v.rescued) tip.append("Rescued)");
                else if (v.lost) tip.append("Lost to fire)");
                else if (v.carried) tip.append("Carried by ").append(v.carriedBy).append(")");
                else if (v.threatened) tip.append("THREATENED by fire!)");
                else if (v.discovered) tip.append("Discovered)");
                else tip.append("Hidden)");
                tip.append("</span><br/>");
            }
        }

        for (AgentSnapshot a : currentSnapshot.agents) {
            if (a.position.equals(hoveredCell)) {
                tip.append("<span style='color:#2980b9;'><b>").append(a.name).append("</b> [").append(a.role).append("]: ")
                        .append(a.currentIntention).append("</span><br/>");
            }
        }

        tip.append("</body></html>");
        setToolTipText(tip.toString());
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (currentSnapshot == null) {
            g.setColor(darkMode ? Color.LIGHT_GRAY : Color.DARK_GRAY);
            g.setFont(new Font("SansSerif", Font.BOLD, 16));
            g.drawString("Awaiting simulation snapshot...", 50, 50);
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int cols = currentSnapshot.width;
        int rows = currentSnapshot.height;

        int availableWidth = getWidth() - 20;
        int availableHeight = getHeight() - 20;
        int cellSize = Math.max(16, Math.min(availableWidth / cols, availableHeight / rows));
        int offsetX = (getWidth() - cellSize * cols) / 2;
        int offsetY = (getHeight() - cellSize * rows) / 2;

        // Determine visibility mask according to Fog of War mode
        Set<Position> visibleMask = computeVisibleMask();

        // 1. Draw Grid Cells
        for (int x = 0; x < cols; x++) {
            for (int y = 0; y < rows; y++) {
                Position p = new Position(x, y);
                int px = offsetX + x * cellSize;
                int py = offsetY + y * cellSize;

                boolean isVisible = visibleMask.contains(p);
                drawCell(g2, p, currentSnapshot.gridCopy[x][y], px, py, cellSize, isVisible);
            }
        }

        // 2. Draw Warning Hatches ("About to ignite" warning)
        if (fogMode == FogMode.GROUND_TRUTH || fogMode == FogMode.COMMAND_CENTER) {
            for (Position wp : currentSnapshot.warningHatchCells) {
                if (visibleMask.contains(wp)) {
                    int px = offsetX + wp.getX() * cellSize;
                    int py = offsetY + wp.getY() * cellSize;
                    drawWarningHatch(g2, px, py, cellSize);
                }
            }
        }

        // 3. Draw Reasoning Overlays (A* trajectories and targets)
        if (reasoningOverlayEnabled) {
            drawReasoningOverlays(g2, offsetX, offsetY, cellSize);
        }

        // 4. Draw Victims
        for (VictimSnapshot v : currentSnapshot.victims) {
            if (v.rescued || v.carried) continue; // Carried victims drawn with rescuer; rescued drawn at hospital
            boolean isVisible = (fogMode == FogMode.GROUND_TRUTH) ? true : (visibleMask.contains(v.position) && v.discovered);
            if (isVisible) {
                int px = offsetX + v.position.getX() * cellSize;
                int py = offsetY + v.position.getY() * cellSize;
                drawVictim(g2, v, px, py, cellSize);
            }
        }

        // 5. Draw Agents with smooth 60 FPS motion interpolation
        for (AgentSnapshot a : currentSnapshot.agents) {
            float ix = lerp(a.prevPosition.getX(), a.position.getX(), animationProgress);
            float iy = lerp(a.prevPosition.getY(), a.position.getY(), animationProgress);

            float px = offsetX + ix * cellSize;
            float py = offsetY + iy * cellSize;

            if ("RESCUER".equalsIgnoreCase(a.role)) {
                drawRescuer(g2, a, px, py, cellSize);
            } else {
                drawDrone(g2, a, px, py, cellSize);
            }
        }

        // 6. Draw Selected Highlight Ring
        if (selectedAgentName != null) {
            for (AgentSnapshot a : currentSnapshot.agents) {
                if (a.name.equals(selectedAgentName)) {
                    float ix = lerp(a.prevPosition.getX(), a.position.getX(), animationProgress);
                    float iy = lerp(a.prevPosition.getY(), a.position.getY(), animationProgress);
                    float px = offsetX + ix * cellSize;
                    float py = offsetY + iy * cellSize;
                    drawSelectionGlow(g2, px, py, cellSize, RESCUER_COLORS[a.colorIndex % RESCUER_COLORS.length]);
                    break;
                }
            }
        }

        // 7. Draw Animated Message Pulses
        drawMessagePulses(g2, offsetX, offsetY, cellSize);

        g2.dispose();
    }

    private Set<Position> computeVisibleMask() {
        Set<Position> mask = new HashSet<>();
        if (fogMode == FogMode.GROUND_TRUTH || currentSnapshot == null) {
            for (int x = 0; x < currentSnapshot.width; x++) {
                for (int y = 0; y < currentSnapshot.height; y++) {
                    mask.add(new Position(x, y));
                }
            }
        } else if (fogMode == FogMode.COMMAND_CENTER) {
            mask.addAll(currentSnapshot.commandExploredCells);
        } else if (fogMode == FogMode.SELECTED_AGENT) {
            Position focusPos = null;
            if (selectedAgentName != null) {
                for (AgentSnapshot a : currentSnapshot.agents) {
                    if (a.name.equals(selectedAgentName)) {
                        focusPos = a.position;
                        break;
                    }
                }
            }
            if (focusPos == null && !currentSnapshot.agents.isEmpty()) {
                focusPos = currentSnapshot.agents.get(0).position;
            }
            if (focusPos != null) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dy = -2; dy <= 2; dy++) {
                        int nx = focusPos.getX() + dx;
                        int ny = focusPos.getY() + dy;
                        if (nx >= 0 && nx < currentSnapshot.width && ny >= 0 && ny < currentSnapshot.height) {
                            mask.add(new Position(nx, ny));
                        }
                    }
                }
            }
        }
        return mask;
    }

    private void drawCell(Graphics2D g2, Position pos, CellType type, int px, int py, int size, boolean isVisible) {
        if (!isVisible) {
            // Fog of War: dimmed unknown cell
            g2.setColor(darkMode ? new Color(15, 17, 21) : new Color(210, 214, 222));
            g2.fillRect(px, py, size, size);
            g2.setColor(darkMode ? new Color(30, 34, 42) : new Color(190, 195, 205));
            g2.drawRect(px, py, size, size);
            return;
        }

        switch (type) {
            case FREE:
                g2.setColor(darkMode ? new Color(36, 40, 50) : new Color(248, 250, 252));
                g2.fillRect(px, py, size, size);
                g2.setColor(darkMode ? new Color(48, 54, 68) : new Color(225, 230, 238));
                g2.drawRect(px, py, size, size);
                break;

            case WALL:
                // Rubble / Wall: Clean modern stone block with subtle rounded border
                g2.setColor(darkMode ? new Color(42, 46, 54) : new Color(160, 166, 176));
                g2.fillRoundRect(px + 1, py + 1, size - 2, size - 2, 4, 4);
                g2.setColor(darkMode ? new Color(58, 63, 74) : new Color(185, 190, 200));
                g2.drawRoundRect(px + 1, py + 1, size - 2, size - 2, 4, 4);
                // Subtle central rubble icon or stone marker
                g2.setColor(darkMode ? new Color(68, 74, 86) : new Color(140, 146, 156));
                int rw = Math.max(3, size / 3);
                g2.fillRoundRect(px + size / 2 - rw / 2, py + size / 2 - rw / 2, rw, rw, 2, 2);
                break;

            case HOSPITAL:
                // Hospital: Soft Green with clean white cross + H1 / H2 badge
                g2.setColor(new Color(39, 174, 96));
                g2.fillRect(px, py, size, size);
                g2.setColor(Color.WHITE);
                int crossThick = Math.max(2, size / 5);
                int crossLen = Math.max(6, (int) (size * 0.6));
                int cx = px + size / 2;
                int cy = py + size / 2;
                g2.fillRect(cx - crossLen / 2, cy - crossThick / 2, crossLen, crossThick);
                g2.fillRect(cx - crossThick / 2, cy - crossLen / 2, crossThick, crossLen);

                // Label H1 or H2
                String hLabel = (pos.getX() < 10 && pos.getY() < 10) ? "H1" : "H2";
                g2.setFont(new Font("SansSerif", Font.BOLD, Math.max(9, size / 3)));
                g2.setColor(new Color(230, 255, 230));
                g2.drawString(hLabel, px + 3, py + size - 3);
                break;

            case ASHES:
                // Burnt-out ashes: Grey-brown with stipple
                g2.setColor(darkMode ? new Color(80, 75, 72) : new Color(160, 150, 145));
                g2.fillRect(px, py, size, size);
                g2.setColor(darkMode ? new Color(50, 46, 44) : new Color(120, 110, 105));
                g2.drawRect(px, py, size, size);
                // Stipple dots
                g2.fillRect(px + size / 4, py + size / 4, 2, 2);
                g2.fillRect(px + 3 * size / 4, py + size / 3, 2, 2);
                g2.fillRect(px + size / 2, py + 2 * size / 3, 2, 2);
                break;

            case FIRE:
                // Animated 2-frame flicker with heat ripples
                int flickerOffset = ((animationFrame / 6 + pos.getX() * 3 + pos.getY() * 7) % 2);
                Color fireColor = (flickerOffset == 0) ? new Color(231, 76, 60) : new Color(243, 110, 34);
                g2.setColor(fireColor);
                g2.fillRect(px, py, size, size);

                // Flame core
                g2.setColor(new Color(241, 196, 15));
                int flameW = size / 2;
                int flameH = (int) (size * 0.7);
                g2.fillOval(px + size / 4, py + size / 4 + flickerOffset * 2, flameW, flameH);
                g2.setColor(new Color(192, 57, 43));
                g2.drawRect(px, py, size, size);
                break;

            default:
                g2.setColor(Color.DARK_GRAY);
                g2.fillRect(px, py, size, size);
                break;
        }
    }

    private void drawWarningHatch(Graphics2D g2, int px, int py, int size) {
        g2.setColor(new Color(243, 156, 18, 45)); // Soft glowing amber tint
        g2.fillRect(px + 1, py + 1, size - 2, size - 2);
        g2.setColor(new Color(243, 156, 18, 180));
        Stroke old = g2.getStroke();
        g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0, new float[]{4, 4}, 0));
        g2.drawRoundRect(px + 1, py + 1, size - 2, size - 2, 4, 4);
        g2.setStroke(old);
    }

    private void drawVictim(Graphics2D g2, VictimSnapshot v, int px, int py, int size) {
        int vRadius = Math.max(6, size / 2 - 2);
        int vx = px + size / 2;
        int vy = py + size / 2;

        if (v.lost) {
            // Dark red "X"
            g2.setColor(new Color(192, 57, 43));
            g2.setStroke(new BasicStroke(3.0f));
            g2.drawLine(vx - vRadius, vy - vRadius, vx + vRadius, vy + vRadius);
            g2.drawLine(vx - vRadius, vy + vRadius, vx + vRadius, vy - vRadius);
            return;
        }

        // Threatened pulsing outline
        if (v.threatened) {
            float pulseScale = 1.0f + 0.25f * (float) Math.sin(animationFrame * 0.2);
            int pulseRadius = (int) (vRadius * pulseScale);
            g2.setColor(new Color(231, 76, 60, 180));
            g2.setStroke(new BasicStroke(2.5f));
            g2.drawOval(vx - pulseRadius, vy - pulseRadius, pulseRadius * 2, pulseRadius * 2);

            // Warning "!" badge
            g2.setColor(Color.RED);
            g2.fillOval(px + size - 8, py, 9, 9);
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 8));
            g2.drawString("!", px + size - 6, py + 8);
        }

        // Victim body: Solid Yellow circle
        g2.setColor(new Color(241, 196, 15));
        g2.fillOval(vx - vRadius, vy - vRadius, vRadius * 2, vRadius * 2);
        g2.setColor(new Color(211, 84, 0));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawOval(vx - vRadius, vy - vRadius, vRadius * 2, vRadius * 2);

        // Person icon silhouette
        g2.setColor(new Color(44, 62, 80));
        g2.fillOval(vx - 2, vy - vRadius + 3, 5, 5); // Head
        g2.fillRect(vx - 3, vy - vRadius + 8, 7, 5); // Torso
    }

    private void drawRescuer(Graphics2D g2, AgentSnapshot a, float px, float py, int size) {
        Color accent = RESCUER_COLORS[a.colorIndex % RESCUER_COLORS.length];

        // Vehicle Chassis
        int bodyW = (int) (size * 0.85);
        int bodyH = (int) (size * 0.70);
        int rx = (int) (px + (size - bodyW) / 2.0f);
        int ry = (int) (py + (size - bodyH) / 2.0f);

        // Drop shadow
        g2.setColor(new Color(0, 0, 0, 90));
        g2.fillRoundRect(rx + 2, ry + 3, bodyW, bodyH, 6, 6);

        // Vehicle Base
        g2.setColor(accent);
        g2.fillRoundRect(rx, ry, bodyW, bodyH, 6, 6);
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(rx, ry, bodyW, bodyH, 6, 6);

        // Front Windshield
        g2.setColor(new Color(230, 245, 255));
        g2.fillRect(rx + bodyW - 6, ry + 3, 4, bodyH - 6);

        // Rescuer Label: R1, R2, ...
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, Math.max(9, size / 3)));
        String shortName = a.name.replaceAll("[^0-9]", "");
        g2.drawString("R" + shortName, rx + 4, ry + bodyH / 2 + 4);

        // Carried Victim Indicator
        if (a.carryingVictimId > 0) {
            g2.setColor(new Color(241, 196, 15));
            g2.fillOval(rx + bodyW / 2 - 4, ry - 4, 8, 8);
            g2.setColor(Color.BLACK);
            g2.drawOval(rx + bodyW / 2 - 4, ry - 4, 8, 8);
        }

        // State Badge ([E], [M], [P], [C], [D])
        drawStateBadge(g2, a, rx, ry, size);
    }

    private void drawStateBadge(Graphics2D g2, AgentSnapshot a, int rx, int ry, int size) {
        String badge = "E"; // Exploring
        Color badgeColor = new Color(52, 152, 219);

        if (a.disabledTurns > 0) {
            badge = "D" + a.disabledTurns;
            badgeColor = new Color(192, 57, 43);
        } else if (a.carryingVictimId > 0) {
            badge = "C"; // Carrying
            badgeColor = new Color(39, 174, 96);
        } else if (a.currentIntention != null && a.currentIntention.contains("Victim")) {
            badge = "M"; // Moving to victim
            badgeColor = new Color(230, 126, 34);
        }

        g2.setFont(new Font("SansSerif", Font.BOLD, 8));
        int badgeW = (badge.length() > 1) ? 14 : 10;
        g2.setColor(badgeColor);
        g2.fillRoundRect(rx - 2, ry - 5, badgeW, 10, 3, 3);
        g2.setColor(Color.WHITE);
        g2.drawString(badge, rx, ry + 3);
    }

    private void drawDrone(Graphics2D g2, AgentSnapshot a, float px, float py, int size) {
        int cx = (int) (px + size / 2.0f);
        int cy = (int) (py + size / 2.0f);
        int radius = Math.max(5, size / 3);

        // Quadcopter rotating cross
        g2.setColor(DRONE_COLOR);
        g2.fillOval(cx - 4, cy - 4, 8, 8);
        g2.setColor(darkMode ? Color.WHITE : Color.BLACK);
        g2.setStroke(new BasicStroke(1.5f));

        double angle = animationFrame * 0.15;
        int arm = (int) (radius * 1.1);
        int dx = (int) (Math.cos(angle) * arm);
        int dy = (int) (Math.sin(angle) * arm);
        g2.drawLine(cx - dx, cy - dy, cx + dx, cy + dy);
        g2.drawLine(cx + dy, cy - dx, cx - dy, cy + dx);

        // Rotors
        g2.setColor(new Color(52, 152, 219, 160));
        g2.fillOval(cx - dx - 3, cy - dy - 3, 6, 6);
        g2.fillOval(cx + dx - 3, cy + dy - 3, 6, 6);
        g2.fillOval(cx + dy - 3, cy - dx - 3, 6, 6);
        g2.fillOval(cx - dy - 3, cy + dx - 3, 6, 6);

        // Label D1, D2
        g2.setColor(darkMode ? Color.WHITE : Color.BLACK);
        g2.setFont(new Font("SansSerif", Font.BOLD, 8));
        String num = a.name.replaceAll("[^0-9]", "");
        g2.drawString("D" + num, cx - 6, cy + radius + 7);
    }

    private void drawReasoningOverlays(Graphics2D g2, int offsetX, int offsetY, int cellSize) {
        if (currentSnapshot.agents == null) return;

        for (AgentSnapshot a : currentSnapshot.agents) {
            // Show path if agent is selected or if no agent selected
            boolean shouldShow = (selectedAgentName == null) || a.name.equals(selectedAgentName);
            if (!shouldShow || a.plannedPath.isEmpty()) continue;

            Color accent = RESCUER_COLORS[a.colorIndex % RESCUER_COLORS.length];
            g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 160));
            Stroke old = g2.getStroke();
            g2.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0, new float[]{4, 4}, 0));

            Position prev = a.position;
            for (Position p : a.plannedPath) {
                int x1 = offsetX + prev.getX() * cellSize + cellSize / 2;
                int y1 = offsetY + prev.getY() * cellSize + cellSize / 2;
                int x2 = offsetX + p.getX() * cellSize + cellSize / 2;
                int y2 = offsetY + p.getY() * cellSize + cellSize / 2;
                g2.drawLine(x1, y1, x2, y2);
                prev = p;
            }
            g2.setStroke(old);

            // Pulsating destination target marker
            Position goal = a.plannedPath.get(a.plannedPath.size() - 1);
            int gx = offsetX + goal.getX() * cellSize + cellSize / 2;
            int gy = offsetY + goal.getY() * cellSize + cellSize / 2;
            int ringRadius = (int) (cellSize * 0.4 + 2 * Math.sin(animationFrame * 0.2));
            g2.setColor(accent);
            g2.drawOval(gx - ringRadius, gy - ringRadius, ringRadius * 2, ringRadius * 2);
        }
    }

    private void drawSelectionGlow(Graphics2D g2, float px, float py, int size, Color accent) {
        float glowRadius = size * 0.75f + (float) Math.sin(animationFrame * 0.15) * 3.0f;
        float cx = px + size / 2.0f;
        float cy = py + size / 2.0f;

        g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 80));
        g2.setStroke(new BasicStroke(3.0f));
        g2.draw(new Ellipse2D.Float(cx - glowRadius, cy - glowRadius, glowRadius * 2, glowRadius * 2));
    }

    private void drawMessagePulses(Graphics2D g2, int offsetX, int offsetY, int cellSize) {
        synchronized (activePulses) {
            Iterator<VisualPulse> it = activePulses.iterator();
            long now = System.currentTimeMillis();

            while (it.hasNext()) {
                VisualPulse pulse = it.next();
                long age = now - pulse.timestamp;
                if (age > 600) { // 600ms pulse duration
                    it.remove();
                    continue;
                }

                float t = age / 600.0f;
                float x1 = offsetX + pulse.from.getX() * cellSize + cellSize / 2.0f;
                float y1 = offsetY + pulse.from.getY() * cellSize + cellSize / 2.0f;
                float x2 = offsetX + pulse.to.getX() * cellSize + cellSize / 2.0f;
                float y2 = offsetY + pulse.to.getY() * cellSize + cellSize / 2.0f;

                float curX = lerp(x1, x2, t);
                float curY = lerp(y1, y2, t);

                // Draw flying packet dot
                g2.setColor(pulse.color);
                g2.fillOval((int) curX - 4, (int) curY - 4, 8, 8);
                g2.setColor(Color.WHITE);
                g2.drawOval((int) curX - 4, (int) curY - 4, 8, 8);
            }
        }
    }

    private float lerp(float a, float b, float t) {
        return a + (b - a) * Math.max(0.0f, Math.min(1.0f, t));
    }
}
