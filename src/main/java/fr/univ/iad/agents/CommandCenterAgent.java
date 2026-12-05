package fr.univ.iad.agents;

import fr.univ.iad.agentic.TacticalAdvicePayload;
import fr.univ.iad.agentic.TacticalAdviceRequest;
import fr.univ.iad.comm.*;
import fr.univ.iad.config.GameConfig;
import fr.univ.iad.core.Cell;
import fr.univ.iad.core.CellType;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.SimulationController;
import fr.univ.iad.core.Victim;
import fr.univ.iad.core.World.PerceptionData;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;

import java.io.IOException;
import java.io.Serializable;
import java.util.*;

/**
 * Cognitive Command Center Agent.
 *
 * Capabilities:
 * 1. Cognitive World Model with persistent memory, fire tracking, and ash management.
 * 2. Dynamic Urgency Estimation with configurable weights.
 * 3. Strategy Selector (EXPLORE <-> RESCUE <-> EMERGENCY) logging transitions with reasons.
 * 4. Contract Net Protocol Initiator with retries, cooldowns, and rescuer tracking.
 */
public class CommandCenterAgent extends Agent {
    private static final long serialVersionUID = 1L;

    public enum Strategy {
        EXPLORE,
        RESCUE,
        EMERGENCY
    }

    public static class KnownVictim implements Serializable {
        public final int id;
        public Position position;
        public int discoveredTurn;
        public String status; // UNASSIGNED, ASSIGNED, RESCUED, LOST
        public String assignedRescuer;
        public double urgency;
        public boolean threatened;
        public int retries;
        public int cooldownUntilTurn;

        public KnownVictim(int id, Position position, int discoveredTurn) {
            this.id = id;
            this.position = position;
            this.discoveredTurn = discoveredTurn;
            this.status = "UNASSIGNED";
            this.assignedRescuer = null;
            this.urgency = 0.0;
            this.threatened = false;
            this.retries = 0;
            this.cooldownUntilTurn = 0;
        }
    }

    // Cognitive World Model
    private final Map<Position, CellType> exploredMap = new HashMap<>();
    private final Map<Integer, KnownVictim> knownVictims = new HashMap<>();
    private final Map<Position, Integer> knownFires = new HashMap<>(); // Pos -> lastSeenTurn
    private final Set<Position> knownAshes = new HashSet<>();
    private final Set<Position> hospitals = new HashSet<>();
    private final Map<String, String> rescuerStates = new HashMap<>(); // Rescuer -> IDLE/BUSY/DISABLED

    private Strategy currentStrategy = Strategy.EXPLORE;
    private int currentTurn = 0;
    private int gridWidth = 20;
    private int gridHeight = 20;
    private boolean communicationEnabled = true;

    // Configurable weights
    private double urgencyBase = 50.0;
    private double urgencyFireWeight = 200.0;
    private double urgencyDistEpsilon = 0.5;
    private int maxRetries = 3;
    private int cooldownTurns = 2;
    private String strategyMode = "DYNAMIC";

    private static CommandCenterAgent instance;
    private TacticalAdvicePayload latestAdvice = null;
    private int lastAdviceTurn = -1;

    public static CommandCenterAgent getInstance() {
        return instance;
    }

    public TacticalAdvicePayload getLatestAdvice() {
        return latestAdvice;
    }

    // Active Contract Net negotiation tracking
    private boolean negotiationInProgress = false;
    private String currentTaskId = null;
    private int currentNegotiatingVictimId = -1;
    private final List<BidProposal> receivedBids = new ArrayList<>();
    private final List<AID> respondersContacted = new ArrayList<>();
    private long cfpDeadline = 0;

    @Override
    protected void setup() {
        instance = this;
        Object[] args = getArguments();
        if (args != null && args.length > 0 && args[0] instanceof Boolean) {
            communicationEnabled = (Boolean) args[0];
        }
        if (args != null && args.length > 1 && args[1] instanceof Integer) {
            gridWidth = (Integer) args[1];
        }
        if (args != null && args.length > 2 && args[2] instanceof Integer) {
            gridHeight = (Integer) args[2];
        }
        if (args != null && args.length > 3) {
            if (args[3] instanceof GameConfig) {
                GameConfig cfg = (GameConfig) args[3];
                this.urgencyBase = cfg.getUrgencyBase();
                this.urgencyFireWeight = cfg.getUrgencyFireWeight();
                this.urgencyDistEpsilon = cfg.getUrgencyDistEpsilon();
                this.maxRetries = cfg.getCnetMaxRetries();
                this.cooldownTurns = cfg.getCnetCooldownTurns();
                this.strategyMode = cfg.getStrategyMode();
            } else if (args[3] instanceof String) {
                this.strategyMode = (String) args[3];
            }
        }

        // Register in DF as "command"
        DFHelper.registerService(this, MessageTypes.SERVICE_COMMAND, getLocalName());

        addBehaviour(new MessageDispatcherBehaviour());
        addBehaviour(new CognitiveCycleBehaviour());
    }

    @Override
    protected void takeDown() {
        DFHelper.deregister(this);
        if (instance == this) instance = null;
    }

    public Strategy getCurrentStrategy() {
        return currentStrategy;
    }

    public Map<Position, CellType> getExploredMap() {
        return Collections.unmodifiableMap(exploredMap);
    }

    public double getExplorationPercentage() {
        int total = gridWidth * gridHeight;
        return total > 0 ? (exploredMap.size() * 100.0) / total : 0.0;
    }

    public Map<Integer, KnownVictim> getKnownVictims() {
        return Collections.unmodifiableMap(knownVictims);
    }

    public Map<Position, Integer> getKnownFires() {
        return Collections.unmodifiableMap(knownFires);
    }

    /**
     * Dispatcher behaviour for receiving perception sync, alerts, and Contract Net messages.
     */
    private class MessageDispatcherBehaviour extends CyclicBehaviour {
        @Override
        public void action() {
            ACLMessage msg = receive();
            if (msg != null) {
                try {
                    String ontology = msg.getOntology();

                    if (MessageTypes.ONTOLOGY_SYNC.equals(ontology)) {
                        handleTurnSync(msg);
                    } else if (MessageTypes.ONTOLOGY_REPORT.equals(ontology)) {
                        handleReport(msg);
                    } else if (MessageTypes.ONTOLOGY_CNET.equals(ontology)) {
                        handleContractNetResponse(msg);
                    } else if (MessageTypes.ONTOLOGY_ADVICE.equals(ontology)) {
                        handleTacticalAdvice(msg);
                    }
                } catch (Exception e) {
                    System.err.println("[" + getLocalName() + "] Error processing message: " + e.getMessage());
                }
            } else {
                block();
            }
        }

        private void handleTurnSync(ACLMessage msg) throws Exception {
            PerceptionData perception = (PerceptionData) msg.getContentObject();
            if (perception != null) {
                currentTurn = perception.turn;
                // Integrate direct perception into cognitive world model
                for (Cell c : perception.visibleCells) {
                    exploredMap.put(c.getPosition(), c.getType());
                    if (c.getType() == CellType.HOSPITAL) {
                        hospitals.add(c.getPosition());
                    } else if (c.getType() == CellType.ASHES) {
                        knownFires.remove(c.getPosition());
                        knownAshes.add(c.getPosition());
                    }
                }
                for (Position f : perception.visibleFires) {
                    knownFires.put(f, currentTurn);
                    exploredMap.put(f, CellType.FIRE);
                }
                for (Victim v : perception.visibleVictims) {
                    KnownVictim kv = knownVictims.computeIfAbsent(v.getId(), id -> new KnownVictim(id, v.getPosition(), currentTurn));
                    kv.position = v.getPosition();
                    kv.threatened = v.isThreatened();
                    if (v.isRescued()) kv.status = "RESCUED";
                    else if (v.isLostToFire()) kv.status = "LOST";
                }

                // Reply to environment
                ACLMessage reply = msg.createReply();
                reply.setPerformative(ACLMessage.REQUEST);
                reply.setOntology(MessageTypes.ONTOLOGY_SYNC);
                reply.setContentObject(new ActionPayload(getLocalName(), MessageTypes.ACTION_IDLE, null, currentTurn));
                send(reply);
            }
        }

        private void handleReport(ACLMessage msg) throws Exception {
            Object content = msg.getContentObject();
            if (content instanceof VictimAlert) {
                VictimAlert alert = (VictimAlert) content;
                KnownVictim kv = knownVictims.computeIfAbsent(alert.getVictimId(),
                        id -> new KnownVictim(id, alert.getPosition(), alert.getTurn()));
                kv.position = alert.getPosition();
                kv.threatened = alert.isThreatened();
                exploredMap.put(alert.getPosition(), CellType.FREE);
            } else if (content instanceof FireAlert) {
                FireAlert alert = (FireAlert) content;
                for (Position pos : alert.getFirePositions()) {
                    knownFires.put(pos, alert.getTurn());
                    exploredMap.put(pos, CellType.FIRE);
                }
            } else if (content instanceof TaskFailure) {
                TaskFailure failure = (TaskFailure) content;
                KnownVictim kv = knownVictims.get(failure.getVictimId());
                if (kv != null && !"RESCUED".equals(kv.status) && !"LOST".equals(kv.status)) {
                    kv.status = "UNASSIGNED";
                    kv.assignedRescuer = null;
                    kv.retries++;
                    kv.cooldownUntilTurn = currentTurn + cooldownTurns;
                    SimulationEventManager.getInstance().publish(new SimulationEvent(
                            SimulationEvent.EventType.MESSAGE_EXCHANGED, currentTurn,
                            msg.getSender().getLocalName(), getLocalName(),
                            "TaskFailure reported for Victim #" + kv.id + " (retry=" + kv.retries + ")", failure
                    ));
                }
            }
        }

        private void handleContractNetResponse(ACLMessage msg) throws Exception {
            if (!negotiationInProgress) return;

            int perf = msg.getPerformative();
            if (perf == ACLMessage.PROPOSE) {
                Object obj = msg.getContentObject();
                if (obj instanceof BidProposal) {
                    receivedBids.add((BidProposal) obj);
                }
            } else if (perf == ACLMessage.REFUSE) {
                // Rescuer refused (busy or no safe path)
            }
        }

        private void handleTacticalAdvice(ACLMessage msg) throws Exception {
            Object content = msg.getContentObject();
            if (content instanceof TacticalAdvicePayload) {
                TacticalAdvicePayload advice = (TacticalAdvicePayload) content;
                latestAdvice = advice;
                SimulationEventManager.getInstance().publish(new SimulationEvent(
                        SimulationEvent.EventType.MESSAGE_EXCHANGED, currentTurn,
                        msg.getSender().getLocalName(), getLocalName(),
                        "Tactical advice received: " + advice.getRecommendedStrategy(), advice
                ));
            }
        }
    }

    /**
     * Cognitive reasoning cycle: updates urgency, selects strategy, and triggers task allocation.
     */
    private class CognitiveCycleBehaviour extends CyclicBehaviour {
        @Override
        public void action() {
            if (SimulationController.getInstance().isPaused()) {
                block(100);
                return;
            }

            // Check Contract Net deadline
            if (negotiationInProgress && (System.currentTimeMillis() >= cfpDeadline || receivedBids.size() >= respondersContacted.size())) {
                finalizeContractNet();
            }

            // Update victim urgency
            updateUrgencyScores();

            // Cognitive Strategy Selector
            Strategy previousStrategy = currentStrategy;
            StrategySelectionResult decision = selectStrategy();
            currentStrategy = decision.strategy;

            if (previousStrategy != currentStrategy) {
                SimulationEventManager.getInstance().publish(new SimulationEvent(
                        SimulationEvent.EventType.STRATEGY_CHANGED, currentTurn,
                        getLocalName(), "BROADCAST",
                        "Strategy shifted from " + previousStrategy + " to " + currentStrategy + " [" + decision.reason + "]",
                        currentStrategy
                ));
            }

            // If not negotiating, consider launching Contract Net for the most urgent unassigned victim
            if (!negotiationInProgress && communicationEnabled) {
                KnownVictim urgentVictim = findMostUrgentUnassignedVictim();
                if (urgentVictim != null) {
                    initiateContractNet(urgentVictim);
                }
            }

            // Periodic or event-driven consultation of TacticalAdvisorAgent (LLM supervisor)
            boolean strategyShiftedToEmergency = (previousStrategy != currentStrategy && currentStrategy == Strategy.EMERGENCY);
            if (communicationEnabled && currentTurn > 0 &&
                    (currentTurn == 1 || currentTurn % 20 == 0 || strategyShiftedToEmergency) &&
                    (currentTurn - lastAdviceTurn >= 10)) {
                requestTacticalAdvice();
            }

            block(150);
        }
    }

    public void requestTacticalAdvice() {
        List<AID> advisors = DFHelper.searchService(this, MessageTypes.SERVICE_ADVISOR);
        if (advisors.isEmpty()) return;

        lastAdviceTurn = currentTurn;
        TacticalAdviceRequest req = buildAdviceRequest();

        ACLMessage requestMsg = new ACLMessage(ACLMessage.REQUEST);
        requestMsg.addReceiver(advisors.get(0));
        requestMsg.setOntology(MessageTypes.ONTOLOGY_ADVICE);
        requestMsg.setConversationId("advice-" + currentTurn);
        try {
            requestMsg.setContentObject(req);
            send(requestMsg);
        } catch (IOException e) {
            // ignore
        }
    }

    public TacticalAdviceRequest buildAdviceRequest() {
        List<TacticalAdviceRequest.VictimSummary> victimSummaries = new ArrayList<>();
        int rescued = 0;
        int lost = 0;
        for (KnownVictim kv : knownVictims.values()) {
            if ("RESCUED".equals(kv.status)) rescued++;
            else if ("LOST".equals(kv.status)) lost++;
            victimSummaries.add(new TacticalAdviceRequest.VictimSummary(
                    kv.id, kv.position, kv.status, kv.urgency, kv.threatened, kv.assignedRescuer
            ));
        }
        int remaining = Math.max(0, knownVictims.size() - rescued - lost);
        return new TacticalAdviceRequest(
                currentTurn, gridWidth, gridHeight,
                rescued, lost, remaining,
                currentStrategy != null ? currentStrategy.name() : "EXPLORE",
                victimSummaries,
                new ArrayList<>(knownFires.keySet()),
                new HashMap<>(rescuerStates)
        );
    }

    private void updateUrgencyScores() {
        for (KnownVictim kv : knownVictims.values()) {
            if ("RESCUED".equals(kv.status) || "LOST".equals(kv.status)) {
                kv.urgency = 0.0;
                continue;
            }

            int minFireDist = Integer.MAX_VALUE;
            for (Position f : knownFires.keySet()) {
                int d = kv.position.manhattanDistance(f);
                if (d < minFireDist) minFireDist = d;
            }

            double fireProximityBonus = 0.0;
            if (minFireDist < Integer.MAX_VALUE) {
                fireProximityBonus = urgencyFireWeight / (minFireDist + urgencyDistEpsilon);
            }

            kv.urgency = urgencyBase + fireProximityBonus;
        }
    }

    private static class StrategySelectionResult {
        final Strategy strategy;
        final String reason;
        StrategySelectionResult(Strategy strategy, String reason) {
            this.strategy = strategy;
            this.reason = reason;
        }
    }

    private StrategySelectionResult selectStrategy() {
        if ("FIXED_RESCUE".equalsIgnoreCase(strategyMode)) {
            return new StrategySelectionResult(Strategy.RESCUE, "Ablation mode: Fixed RESCUE strategy");
        }

        // Condition for EMERGENCY: any unrescued victim has fire within distance <= 2 (or AI Coach escalation)
        for (KnownVictim kv : knownVictims.values()) {
            if (!"RESCUED".equals(kv.status) && !"LOST".equals(kv.status)) {
                for (Position f : knownFires.keySet()) {
                    if (kv.position.manhattanDistance(f) <= 2) {
                        return new StrategySelectionResult(Strategy.EMERGENCY, "Fire within 2 tiles of Victim #" + kv.id);
                    }
                }
            }
        }
        if (latestAdvice != null && (currentTurn - latestAdvice.getTurn()) <= 15
                && "EMERGENCY".equalsIgnoreCase(latestAdvice.getRecommendedStrategy())) {
            KnownVictim advised = knownVictims.get(latestAdvice.getPriorityVictimId());
            if (advised != null && !"RESCUED".equals(advised.status) && !"LOST".equals(advised.status)) {
                return new StrategySelectionResult(Strategy.EMERGENCY, "AI Coach + RAG escalated Victim #" + advised.id);
            }
        }

        // Condition for RESCUE: at least one unassigned victim known
        long unassignedCount = knownVictims.values().stream()
                .filter(kv -> "UNASSIGNED".equals(kv.status))
                .count();

        if (unassignedCount > 0) {
            return new StrategySelectionResult(Strategy.RESCUE, unassignedCount + " unassigned victim(s) pending rescue");
        }

        // Default: EXPLORE
        return new StrategySelectionResult(Strategy.EXPLORE, "No imminent fire threats; search and explore map");
    }

    private KnownVictim findMostUrgentUnassignedVictim() {
        if (latestAdvice != null && (currentTurn - latestAdvice.getTurn()) <= 15
                && latestAdvice.getPriorityVictimId() > 0) {
            KnownVictim advised = knownVictims.get(latestAdvice.getPriorityVictimId());
            if (advised != null && "UNASSIGNED".equals(advised.status)
                    && currentTurn >= advised.cooldownUntilTurn && advised.retries <= maxRetries) {
                return advised;
            }
        }

        KnownVictim top = null;
        double maxUrgency = -1.0;

        for (KnownVictim kv : knownVictims.values()) {
            if ("UNASSIGNED".equals(kv.status) && currentTurn >= kv.cooldownUntilTurn && kv.retries <= maxRetries) {
                if (kv.urgency > maxUrgency) {
                    maxUrgency = kv.urgency;
                    top = kv;
                }
            }
        }
        return top;
    }

    private void initiateContractNet(KnownVictim victim) {
        List<AID> rescuers = DFHelper.searchService(this, MessageTypes.SERVICE_RESCUER);
        if (rescuers.isEmpty()) return;

        negotiationInProgress = true;
        currentTaskId = "TASK-" + victim.id + "-" + currentTurn;
        currentNegotiatingVictimId = victim.id;
        receivedBids.clear();
        respondersContacted.clear();
        respondersContacted.addAll(rescuers);
        cfpDeadline = System.currentTimeMillis() + 350;

        RescueTaskCfp cfp = new RescueTaskCfp(currentTaskId, victim.id, victim.position, victim.urgency);

        ACLMessage cfpMsg = new ACLMessage(ACLMessage.CFP);
        for (AID r : rescuers) {
            cfpMsg.addReceiver(r);
        }
        cfpMsg.setOntology(MessageTypes.ONTOLOGY_CNET);
        cfpMsg.setConversationId(currentTaskId);
        try {
            cfpMsg.setContentObject(cfp);
            send(cfpMsg);

            SimulationEventManager.getInstance().publish(new SimulationEvent(
                    SimulationEvent.EventType.MESSAGE_EXCHANGED, currentTurn,
                    getLocalName(), "RESCUERS",
                    "CFP issued: " + currentTaskId + " for Victim #" + victim.id + " (urgency=" + String.format("%.1f", victim.urgency) + ")",
                    cfp
            ));
        } catch (IOException e) {
            negotiationInProgress = false;
        }
    }

    private void finalizeContractNet() {
        negotiationInProgress = false;

        if (receivedBids.isEmpty()) {
            return;
        }

        Collections.sort(receivedBids);
        BidProposal winningBid = receivedBids.get(0);

        if (!winningBid.isFeasible()) {
            return;
        }

        KnownVictim victim = knownVictims.get(currentNegotiatingVictimId);
        if (victim != null) {
            victim.status = "ASSIGNED";
            victim.assignedRescuer = winningBid.getRescuerName();
            rescuerStates.put(winningBid.getRescuerName(), "BUSY");
        }

        // Send ACCEPT_PROPOSAL to winner
        AID winnerAID = new AID(winningBid.getRescuerName(), AID.ISLOCALNAME);
        ACLMessage accept = new ACLMessage(ACLMessage.ACCEPT_PROPOSAL);
        accept.addReceiver(winnerAID);
        accept.setOntology(MessageTypes.ONTOLOGY_CNET);
        accept.setConversationId(currentTaskId);
        try {
            accept.setContentObject(new TaskAward(currentTaskId, currentNegotiatingVictimId, victim != null ? victim.position : null));
            send(accept);

            SimulationEventManager.getInstance().publish(new SimulationEvent(
                    SimulationEvent.EventType.MESSAGE_EXCHANGED, currentTurn,
                    getLocalName(), winningBid.getRescuerName(),
                    "TASK_AWARD for " + currentTaskId + " to " + winningBid.getRescuerName() + " (bid=" + String.format("%.1f", winningBid.getCost()) + ")",
                    winningBid
            ));
        } catch (IOException e) {
            // Ignore
        }

        // Send REJECT_PROPOSAL to other bidders
        for (int i = 1; i < receivedBids.size(); i++) {
            BidProposal loser = receivedBids.get(i);
            AID loserAID = new AID(loser.getRescuerName(), AID.ISLOCALNAME);
            ACLMessage reject = new ACLMessage(ACLMessage.REJECT_PROPOSAL);
            reject.addReceiver(loserAID);
            reject.setOntology(MessageTypes.ONTOLOGY_CNET);
            reject.setConversationId(currentTaskId);
            send(reject);
        }
    }
}
