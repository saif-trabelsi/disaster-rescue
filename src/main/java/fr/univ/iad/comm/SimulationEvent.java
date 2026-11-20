package fr.univ.iad.comm;

import java.io.Serializable;

/**
 * Event published to GUI and loggers during simulation execution.
 */
public class SimulationEvent implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum EventType {
        TURN_STARTED,
        TURN_COMPLETED,
        MESSAGE_EXCHANGED,
        VICTIM_DISCOVERED,
        VICTIM_RESCUED,
        VICTIM_LOST,
        FIRE_SPREAD,
        AGENT_DISABLED,
        STRATEGY_CHANGED,
        TACTICAL_ADVICE_ISSUED,
        GAME_OVER
    }

    private final EventType type;
    private final int turn;
    private final String source;
    private final String destination;
    private final String description;
    private final Object payload;

    public SimulationEvent(EventType type, int turn, String source, String destination, String description, Object payload) {
        this.type = type;
        this.turn = turn;
        this.source = source;
        this.destination = destination;
        this.description = description;
        this.payload = payload;
    }

    public EventType getType() { return type; }
    public int getTurn() { return turn; }
    public String getSource() { return source; }
    public String getDestination() { return destination; }
    public String getDescription() { return description; }
    public Object getPayload() { return payload; }

    @Override
    public String toString() {
        return "[T=" + turn + "][" + type + "] " + (source != null ? source + " -> " + destination + ": " : "") + description;
    }
}
