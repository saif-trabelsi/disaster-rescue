package fr.univ.iad.core;

import fr.univ.iad.comm.SimulationEvent;
import fr.univ.iad.comm.SimulationEventManager;
import fr.univ.iad.core.SimulationSnapshot.AgentSnapshot;
import fr.univ.iad.core.SimulationSnapshot.AuctionRecord;
import fr.univ.iad.core.SimulationSnapshot.KnownVictimSnapshot;
import fr.univ.iad.core.SimulationSnapshot.VictimSnapshot;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Map;

/**
 * Real-time JSONL logger that records every SimulationEvent and full turn snapshot
 * to experiments/logs/ for complete post-run inspection.
 */
public class SimulationJsonLogger implements SimulationEventManager.Listener {
    private final File logFile;
    private BufferedWriter writer;

    public SimulationJsonLogger(long seed) {
        File dir = new File("experiments/logs");
        dir.mkdirs();
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
        this.logFile = new File(dir, "sim_seed_" + seed + "_" + ts + ".jsonl");
        try {
            this.writer = new BufferedWriter(new FileWriter(this.logFile, true));
            System.out.println("[SimulationJsonLogger] Logging to " + this.logFile.getAbsolutePath());
        } catch (IOException e) {
            System.err.println("[SimulationJsonLogger] Failed to open log file: " + e.getMessage());
        }
    }

    public File getLogFile() {
        return logFile;
    }

    @Override
    public synchronized void onSimulationEvent(SimulationEvent event) {
        if (writer == null || event == null) return;
        try {
            if (event.getType() == SimulationEvent.EventType.TURN_COMPLETED
                    && event.getPayload() instanceof SimulationSnapshot) {
                SimulationSnapshot snap = (SimulationSnapshot) event.getPayload();
                writer.write(serializeSnapshot(snap));
                System.out.println(String.format(
                        "[Turn %3d/%d] %-9s | Rescued=%d/%d | Lost=%d | Fires=%d | Explored=%.1f%% | Score=%d",
                        snap.turn, snap.maxTurns,
                        snap.strategy != null ? snap.strategy.name() : "-",
                        snap.victimsRescued, snap.totalVictims, snap.victimsLost,
                        snap.activeFires != null ? snap.activeFires.size() : 0,
                        snap.mapExploredPercentage, snap.score
                ));
            } else {
                writer.write(serializeEvent(event));
                System.out.println(String.format("[T%3d][%s] %s: %s",
                        event.getTurn(), event.getType(), event.getSource(), event.getDescription()));
            }
            writer.newLine();
            writer.flush();
        } catch (IOException ignored) {
        }
    }

    public synchronized void close() {
        if (writer != null) {
            try {
                writer.close();
            } catch (IOException ignored) {
            }
            writer = null;
        }
    }

    private String serializeEvent(SimulationEvent e) {
        return "{\"type\":" + q(String.valueOf(e.getType()))
                + ",\"turn\":" + e.getTurn()
                + ",\"source\":" + q(e.getSource())
                + ",\"message\":" + q(e.getDescription())
                + "}";
    }

    private String serializeSnapshot(SimulationSnapshot s) {
        StringBuilder sb = new StringBuilder(2048);
        sb.append("{\"type\":\"TURN_SNAPSHOT\"");
        sb.append(",\"turn\":").append(s.turn);
        sb.append(",\"maxTurns\":").append(s.maxTurns);
        sb.append(",\"score\":").append(s.score);
        sb.append(",\"victimsRescued\":").append(s.victimsRescued);
        sb.append(",\"victimsLost\":").append(s.victimsLost);
        sb.append(",\"totalVictims\":").append(s.totalVictims);
        sb.append(",\"exploredPct\":").append(String.format(java.util.Locale.US, "%.2f", s.mapExploredPercentage));
        sb.append(",\"activeFires\":").append(s.activeFires != null ? s.activeFires.size() : 0);
        sb.append(",\"strategy\":").append(q(s.strategy != null ? s.strategy.name() : ""));
        sb.append(",\"strategyReason\":").append(q(s.strategyReason));

        sb.append(",\"agents\":[");
        if (s.agents != null) {
            for (int i = 0; i < s.agents.size(); i++) {
                if (i > 0) sb.append(',');
                AgentSnapshot a = s.agents.get(i);
                sb.append("{\"name\":").append(q(a.name))
                        .append(",\"role\":").append(q(a.role))
                        .append(",\"pos\":").append(q(a.position != null ? a.position.toString() : ""))
                        .append(",\"carryingVictimId\":").append(a.carryingVictimId)
                        .append(",\"disabledTurns\":").append(a.disabledTurns)
                        .append(",\"intention\":").append(q(a.currentIntention))
                        .append(",\"activeRule\":").append(q(a.activeRule))
                        .append(",\"planLength\":").append(a.planLength)
                        .append('}');
            }
        }
        sb.append(']');

        sb.append(",\"victims\":[");
        if (s.victims != null) {
            for (int i = 0; i < s.victims.size(); i++) {
                if (i > 0) sb.append(',');
                VictimSnapshot v = s.victims.get(i);
                sb.append("{\"id\":").append(v.id)
                        .append(",\"pos\":").append(q(v.position != null ? v.position.toString() : ""))
                        .append(",\"discovered\":").append(v.discovered)
                        .append(",\"carried\":").append(v.carried)
                        .append(",\"carriedBy\":").append(q(v.carriedBy))
                        .append(",\"rescued\":").append(v.rescued)
                        .append(",\"lost\":").append(v.lost)
                        .append(",\"threatened\":").append(v.threatened)
                        .append('}');
            }
        }
        sb.append(']');

        sb.append(",\"knownVictims\":[");
        if (s.knownVictims != null) {
            for (int i = 0; i < s.knownVictims.size(); i++) {
                if (i > 0) sb.append(',');
                KnownVictimSnapshot kv = s.knownVictims.get(i);
                sb.append("{\"id\":").append(kv.id)
                        .append(",\"urgency\":").append(String.format(java.util.Locale.US, "%.2f", kv.urgency))
                        .append(",\"distanceToFire\":").append(kv.distanceToFire)
                        .append(",\"assignedRescuer\":").append(q(kv.assignedRescuer))
                        .append(",\"status\":").append(q(kv.status))
                        .append('}');
            }
        }
        sb.append(']');

        sb.append(",\"auctions\":[");
        if (s.recentAuctions != null) {
            for (int i = 0; i < s.recentAuctions.size(); i++) {
                if (i > 0) sb.append(',');
                AuctionRecord ar = s.recentAuctions.get(i);
                sb.append("{\"taskId\":").append(q(ar.taskId))
                        .append(",\"victimId\":").append(ar.victimId)
                        .append(",\"winner\":").append(q(ar.winner))
                        .append(",\"winningBid\":").append(String.format(java.util.Locale.US, "%.2f", ar.winningBid))
                        .append(",\"bids\":{");
                int j = 0;
                for (Map.Entry<String, Double> entry : ar.bids.entrySet()) {
                    if (j++ > 0) sb.append(',');
                    sb.append(q(entry.getKey())).append(':').append(String.format(java.util.Locale.US, "%.2f", entry.getValue()));
                }
                sb.append("}}");
            }
        }
        sb.append(']');

        sb.append('}');
        return sb.toString();
    }

    private static String q(String s) {
        if (s == null) return "null";
        StringBuilder out = new StringBuilder(s.length() + 4);
        out.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': out.append("\\\""); break;
                case '\\': out.append("\\\\"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                default:
                    if (c < 0x20) out.append(' ');
                    else out.append(c);
            }
        }
        out.append('"');
        return out.toString();
    }
}
