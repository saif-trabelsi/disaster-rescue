package fr.univ.iad.core;

import fr.univ.iad.comm.SimulationEvent;

import java.io.Serializable;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe buffer recording complete turn snapshots for timeline scrubbing,
 * step-back, and full simulation replay.
 */
public class ReplayBuffer implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum EventMarkerType {
        VICTIM_FOUND,
        VICTIM_RESCUED,
        VICTIM_LOST,
        STRATEGY_CHANGED
    }

    public static class EventMarker implements Serializable {
        public final int turn;
        public final EventMarkerType type;
        public final String label;

        public EventMarker(int turn, EventMarkerType type, String label) {
            this.turn = turn;
            this.type = type;
            this.label = label;
        }
    }

    private final Map<Integer, SimulationSnapshot> snapshots = new ConcurrentHashMap<>();
    private final List<EventMarker> markers = Collections.synchronizedList(new ArrayList<>());
    private volatile int maxTurnRecorded = 0;

    public void record(SimulationSnapshot snapshot) {
        if (snapshot == null) return;
        int t = snapshot.turn;
        snapshots.put(t, snapshot);
        if (t > maxTurnRecorded) {
            maxTurnRecorded = t;
        }

        // Detect event markers from turn events
        for (SimulationEvent ev : snapshot.turnEvents) {
            if (ev.getType() == SimulationEvent.EventType.VICTIM_DISCOVERED) {
                markers.add(new EventMarker(t, EventMarkerType.VICTIM_FOUND, "Victim Found"));
            } else if (ev.getType() == SimulationEvent.EventType.VICTIM_RESCUED) {
                markers.add(new EventMarker(t, EventMarkerType.VICTIM_RESCUED, "Victim Rescued"));
            } else if (ev.getType() == SimulationEvent.EventType.VICTIM_LOST) {
                markers.add(new EventMarker(t, EventMarkerType.VICTIM_LOST, "Victim Lost"));
            } else if (ev.getType() == SimulationEvent.EventType.STRATEGY_CHANGED) {
                markers.add(new EventMarker(t, EventMarkerType.STRATEGY_CHANGED, "Strategy Shift"));
            }
        }
    }

    public SimulationSnapshot getSnapshot(int turn) {
        return snapshots.get(turn);
    }

    public int getMaxTurnRecorded() {
        return maxTurnRecorded;
    }

    public List<EventMarker> getMarkers() {
        synchronized (markers) {
            return new ArrayList<>(markers);
        }
    }

    public void clear() {
        snapshots.clear();
        markers.clear();
        maxTurnRecorded = 0;
    }
}
