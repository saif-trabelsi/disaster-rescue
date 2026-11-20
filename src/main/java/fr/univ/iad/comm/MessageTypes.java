package fr.univ.iad.comm;

/**
 * Constants for JADE ontologies, protocols, service names, and conversations.
 */
public final class MessageTypes {
    private MessageTypes() {}

    // Service types in Directory Facilitator (DF)
    public static final String SERVICE_DRONE = "drone";
    public static final String SERVICE_RESCUER = "rescuer";
    public static final String SERVICE_COMMAND = "command";
    public static final String SERVICE_ENVIRONMENT = "environment";
    public static final String SERVICE_ADVISOR = "tactical-advisor";

    // Ontologies
    public static final String ONTOLOGY_SYNC = "DISASTER-SYNC";
    public static final String ONTOLOGY_REPORT = "DISASTER-REPORT";
    public static final String ONTOLOGY_CNET = "DISASTER-CONTRACT-NET";
    public static final String ONTOLOGY_ADVICE = "DISASTER-TACTICAL-ADVICE";

    // Protocols
    public static final String PROTOCOL_TURN_SYNC = "turn-sync-v1";
    public static final String PROTOCOL_CNET = "fipa-contract-net";

    // Actions
    public static final String ACTION_MOVE = "MOVE";
    public static final String ACTION_PICKUP = "PICKUP";
    public static final String ACTION_DROP = "DROP";
    public static final String ACTION_IDLE = "IDLE";
}
