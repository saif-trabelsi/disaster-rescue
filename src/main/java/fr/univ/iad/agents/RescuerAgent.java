package fr.univ.iad.agents;

import fr.univ.iad.agents.bdi.BdiEngine;
import fr.univ.iad.comm.*;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.Victim;
import fr.univ.iad.core.World.PerceptionData;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;

import java.io.IOException;
import java.util.*;

/**
 * RescuerAgent based on a full BDI (Belief-Desire-Intention) architecture.
 * Implements Contract Net protocol responder and participates in turn synchronization.
 */
public class RescuerAgent extends Agent {
    private static final long serialVersionUID = 1L;

    private BdiEngine bdiEngine;
    private boolean communicationEnabled = true;
    private AID commandCenterAID = null;
    private final Map<Integer, Boolean> reportedVictims = new HashMap<>();
    private final Set<Position> reportedFires = new HashSet<>();

    @Override
    protected void setup() {
        Object[] args = getArguments();
        String policy = "CAUTIOUS";
        int gridW = 20;
        int gridH = 20;

        if (args != null && args.length > 0 && args[0] instanceof String) {
            policy = (String) args[0];
        }
        if (args != null && args.length > 1 && args[1] instanceof Boolean) {
            communicationEnabled = (Boolean) args[1];
        }
        if (args != null && args.length > 2 && args[2] instanceof Integer) {
            gridW = (Integer) args[2];
        }
        if (args != null && args.length > 3 && args[3] instanceof Integer) {
            gridH = (Integer) args[3];
        }

        this.bdiEngine = new BdiEngine(getLocalName(), policy, gridW, gridH);

        // Register in DF as "rescuer"
        DFHelper.registerService(this, MessageTypes.SERVICE_RESCUER, getLocalName());

        // Behaviours
        addBehaviour(new TurnSyncBehaviour());
        addBehaviour(new ContractNetResponderBehaviour());
    }

    @Override
    protected void takeDown() {
        DFHelper.deregister(this);
    }

    public BdiEngine getBdiEngine() {
        return bdiEngine;
    }

    /**
     * Turn Synchronization: receives perception, runs BDI cycle, replies with action.
     */
    private class TurnSyncBehaviour extends CyclicBehaviour {
        @Override
        public void action() {
            MessageTemplate mt = MessageTemplate.and(
                    MessageTemplate.MatchPerformative(ACLMessage.INFORM),
                    MessageTemplate.MatchOntology(MessageTypes.ONTOLOGY_SYNC)
            );
            ACLMessage msg = receive(mt);
            if (msg != null) {
                try {
                    PerceptionData perception = (PerceptionData) msg.getContentObject();
                    if (perception != null) {
                        discoverCommandCenter();

                        // Report discovered items to Command Center
                        if (communicationEnabled) {
                            reportPerception(perception);
                        }

                        // Run full BDI cycle: revise -> options -> filter -> commit -> step
                        ActionPayload action = bdiEngine.step(perception);

                        // Reply to Environment referee with Action REQUEST
                        ACLMessage reply = msg.createReply();
                        reply.setPerformative(ACLMessage.REQUEST);
                        reply.setOntology(MessageTypes.ONTOLOGY_SYNC);
                        reply.setContentObject(action);
                        send(reply);
                    }
                } catch (Exception e) {
                    System.err.println("[" + getLocalName() + "] Error in BDI step: " + e.getMessage());
                }
            } else {
                block();
            }
        }
    }

    /**
     * Contract Net Responder: processes CFP, sends BID (PROPOSE) or REFUSE,
     * then receives ACCEPT_PROPOSAL (award) or REJECT_PROPOSAL.
     */
    private class ContractNetResponderBehaviour extends CyclicBehaviour {
        @Override
        public void action() {
            // Check for CFP
            MessageTemplate mtCfp = MessageTemplate.and(
                    MessageTemplate.MatchPerformative(ACLMessage.CFP),
                    MessageTemplate.MatchOntology(MessageTypes.ONTOLOGY_CNET)
            );
            ACLMessage cfpMsg = receive(mtCfp);
            if (cfpMsg != null) {
                handleCfp(cfpMsg);
                return;
            }

            // Check for ACCEPT_PROPOSAL (Award)
            MessageTemplate mtAccept = MessageTemplate.and(
                    MessageTemplate.MatchPerformative(ACLMessage.ACCEPT_PROPOSAL),
                    MessageTemplate.MatchOntology(MessageTypes.ONTOLOGY_CNET)
            );
            ACLMessage acceptMsg = receive(mtAccept);
            if (acceptMsg != null) {
                handleAccept(acceptMsg);
                return;
            }

            // Check for REJECT_PROPOSAL
            MessageTemplate mtReject = MessageTemplate.and(
                    MessageTemplate.MatchPerformative(ACLMessage.REJECT_PROPOSAL),
                    MessageTemplate.MatchOntology(MessageTypes.ONTOLOGY_CNET)
            );
            ACLMessage rejectMsg = receive(mtReject);
            if (rejectMsg != null) {
                return;
            }

            block();
        }

        private void handleCfp(ACLMessage cfpMsg) {
            try {
                RescueTaskCfp cfp = (RescueTaskCfp) cfpMsg.getContentObject();
                if (cfp == null) return;

                BidProposal bid = bdiEngine.computeBid(cfp);

                ACLMessage reply = cfpMsg.createReply();
                reply.setOntology(MessageTypes.ONTOLOGY_CNET);
                reply.setConversationId(cfpMsg.getConversationId());

                if (bid.isFeasible()) {
                    reply.setPerformative(ACLMessage.PROPOSE);
                    reply.setContentObject(bid);
                } else {
                    reply.setPerformative(ACLMessage.REFUSE);
                    reply.setContent("Infeasible: busy or path blocked");
                }
                send(reply);

                SimulationEventManager.getInstance().publish(new SimulationEvent(
                        SimulationEvent.EventType.MESSAGE_EXCHANGED,
                        bdiEngine.getBeliefs().getCurrentTurn(),
                        getLocalName(), cfpMsg.getSender().getLocalName(),
                        (bid.isFeasible() ? "PROPOSE Bid=" + String.format("%.1f", bid.getCost()) : "REFUSE") + " for " + cfp.getTaskId(),
                        bid
                ));
            } catch (Exception e) {
                System.err.println("[" + getLocalName() + "] Error handling CFP: " + e.getMessage());
            }
        }

        private void handleAccept(ACLMessage acceptMsg) {
            try {
                TaskAward award = (TaskAward) acceptMsg.getContentObject();
                if (award != null) {
                    bdiEngine.getBeliefs().assignTask(award.getTaskId(), award.getVictimId(), award.getVictimPosition());

                    SimulationEventManager.getInstance().publish(new SimulationEvent(
                            SimulationEvent.EventType.MESSAGE_EXCHANGED,
                            bdiEngine.getBeliefs().getCurrentTurn(),
                            acceptMsg.getSender().getLocalName(), getLocalName(),
                            "ACCEPT_PROPOSAL TaskAwarded: " + award.getTaskId() + " (Victim #" + award.getVictimId() + ")",
                            award
                    ));
                }
            } catch (Exception e) {
                System.err.println("[" + getLocalName() + "] Error handling TaskAward: " + e.getMessage());
            }
        }
    }

    private void discoverCommandCenter() {
        if (commandCenterAID == null) {
            List<AID> commanders = DFHelper.searchService(this, MessageTypes.SERVICE_COMMAND);
            if (!commanders.isEmpty()) {
                commandCenterAID = commanders.get(0);
            }
        }
    }

    private void reportPerception(PerceptionData perception) {
        if (commandCenterAID == null) return;

        // 1. Report newly perceived victims (or if threatened status changed)
        for (Victim v : perception.visibleVictims) {
            boolean shouldReport = !reportedVictims.containsKey(v.getId()) ||
                    reportedVictims.get(v.getId()) != v.isThreatened();

            if (shouldReport) {
                reportedVictims.put(v.getId(), v.isThreatened());
                ACLMessage report = new ACLMessage(ACLMessage.INFORM);
                report.addReceiver(commandCenterAID);
                report.setOntology(MessageTypes.ONTOLOGY_REPORT);
                report.setConversationId("rescuer-victim-report-" + v.getId() + "-" + perception.turn);
                try {
                    report.setContentObject(new VictimAlert(v.getId(), v.getPosition(), getLocalName(), perception.turn, v.isThreatened()));
                    send(report);

                    SimulationEventManager.getInstance().publish(new SimulationEvent(
                            SimulationEvent.EventType.MESSAGE_EXCHANGED, perception.turn,
                            getLocalName(), commandCenterAID.getLocalName(),
                            "INFORM VictimAlert #" + v.getId() + (v.isThreatened() ? " [THREATENED]" : "") + " at " + v.getPosition(), null
                    ));
                } catch (IOException e) {
                    // Ignore
                }
            }
        }

        // 2. Aggregate newly perceived fire cells
        List<Position> newFires = new ArrayList<>();
        for (Position f : perception.visibleFires) {
            if (!reportedFires.contains(f)) {
                reportedFires.add(f);
                newFires.add(f);
            }
        }

        if (!newFires.isEmpty()) {
            ACLMessage report = new ACLMessage(ACLMessage.INFORM);
            report.addReceiver(commandCenterAID);
            report.setOntology(MessageTypes.ONTOLOGY_REPORT);
            report.setConversationId("rescuer-fire-report-turn-" + perception.turn);
            try {
                report.setContentObject(new FireAlert(newFires, getLocalName(), perception.turn));
                send(report);

                SimulationEventManager.getInstance().publish(new SimulationEvent(
                        SimulationEvent.EventType.MESSAGE_EXCHANGED, perception.turn,
                        getLocalName(), commandCenterAID.getLocalName(),
                        "INFORM FireAlert (" + newFires.size() + " new fire cells): " + newFires, null
                ));
            } catch (IOException e) {
                // Ignore
            }
        }
    }
}
