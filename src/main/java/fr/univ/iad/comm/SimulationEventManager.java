package fr.univ.iad.comm;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Event manager to decouple JADE agent threads from Swing GUI.
 */
public class SimulationEventManager {
    private static final SimulationEventManager INSTANCE = new SimulationEventManager();

    public interface Listener {
        void onSimulationEvent(SimulationEvent event);
    }

    private final List<Listener> listeners = new CopyOnWriteArrayList<>();

    private SimulationEventManager() {}

    public static SimulationEventManager getInstance() {
        return INSTANCE;
    }

    public void addListener(Listener listener) {
        listeners.add(listener);
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    public void clearListeners() {
        listeners.clear();
    }

    public void publish(SimulationEvent event) {
        for (Listener l : listeners) {
            try {
                l.onSimulationEvent(event);
            } catch (Exception e) {
                // Ignore listener exceptions to protect simulation thread
            }
        }
    }
}
