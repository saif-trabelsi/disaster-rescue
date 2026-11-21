package fr.univ.iad.agents;

import fr.univ.iad.agentic.LlmAgenticEngine;
import fr.univ.iad.agentic.TacticalAdvicePayload;
import fr.univ.iad.agentic.TacticalAdviceRequest;
import fr.univ.iad.comm.DFHelper;
import fr.univ.iad.comm.MessageTypes;
import fr.univ.iad.comm.SimulationEvent;
import fr.univ.iad.comm.SimulationEventManager;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;

import java.io.IOException;
import java.util.Locale;

/**
 * Tactical Advisor Agent (Agentic AI / LLM Supervisor).
 *
 * Capabilities:
 * 1. Registers as service "tactical-advisor" in JADE Directory Facilitator (DF).
 * 2. Receives FIPA-ACL REQUEST messages from CommandCenterAgent with current crisis state.
 * 3. Executes autonomous Chain-of-Thought reasoning with Tool Calling via LlmAgenticEngine.
 * 4. Responds via FIPA-ACL INFORM with structured TacticalAdvicePayload.
 * 5. Publishes TACTICAL_ADVICE_ISSUED events to GUI for live observation.
 */
public class TacticalAdvisorAgent extends Agent {
    private static final long serialVersionUID = 1L;

    private LlmAgenticEngine engine;
    private static TacticalAdvisorAgent instance;

    public static TacticalAdvisorAgent getInstance() {
        return instance;
    }

    @Override
    protected void setup() {
        instance = this;

        // Parse optional arguments
        Object[] args = getArguments();
        LlmAgenticEngine.Provider provider = LlmAgenticEngine.Provider.OFFLINE;
        String model = "mistral";
        String url = null;
        String apiKey = null;

        if (args != null && args.length > 0 && args[0] != null) {
            try {
                String providerName = args[0].toString().toUpperCase(Locale.ROOT);
                if ("OPENAI".equals(providerName)) providerName = "OPENAI_COMPATIBLE";
                provider = LlmAgenticEngine.Provider.valueOf(providerName);
            } catch (Exception e) {
                provider = LlmAgenticEngine.Provider.OFFLINE;
            }
        }
        if (args != null && args.length > 1 && args[1] != null) {
            model = args[1].toString();
        }
        if (args != null && args.length > 2 && args[2] != null) {
            url = args[2].toString();
        }
        if (args != null && args.length > 3 && args[3] != null) {
            apiKey = args[3].toString();
        }

        this.engine = new LlmAgenticEngine(provider, model, url, apiKey);

        // Register with Directory Facilitator (DF)
        DFHelper.registerService(this, MessageTypes.SERVICE_ADVISOR, "TacticalAdvisor");
        System.out.println("[" + getLocalName() + "] Registered as " + MessageTypes.SERVICE_ADVISOR +
                " with provider: " + engine.getProvider() + " (model: " + engine.getModelName() + ")");

        // Add Behaviour for processing FIPA-ACL advice requests
        addBehaviour(new AdvisorListenerBehaviour());
    }

    @Override
    protected void takeDown() {
        DFHelper.deregister(this);
        System.out.println("[" + getLocalName() + "] Deregistered and stopped.");
        if (instance == this) instance = null;
    }

    public LlmAgenticEngine getEngine() {
        return engine;
    }

    /**
     * Programmatic consultation entrypoint for UI or test harnesses.
     */
    public TacticalAdvicePayload consult(TacticalAdviceRequest request) {
        TacticalAdvicePayload payload = engine.analyze(request);
        SimulationEventManager.getInstance().publish(new SimulationEvent(
                SimulationEvent.EventType.TACTICAL_ADVICE_ISSUED,
                request.getTurn(),
                getLocalName(),
                "GUI",
                "Tactical advice computed: " + payload.getRecommendedStrategy(),
                payload
        ));
        return payload;
    }

    /**
     * JADE CyclicBehaviour that receives REQUEST messages and returns INFORM with TacticalAdvicePayload.
     */
    private class AdvisorListenerBehaviour extends CyclicBehaviour {
        private final MessageTemplate template = MessageTemplate.and(
                MessageTemplate.MatchPerformative(ACLMessage.REQUEST),
                MessageTemplate.MatchOntology(MessageTypes.ONTOLOGY_ADVICE)
        );

        @Override
        public void action() {
            ACLMessage msg = receive(template);
            if (msg != null) {
                try {
                    Object content = msg.getContentObject();
                    if (content instanceof TacticalAdviceRequest) {
                        TacticalAdviceRequest req = (TacticalAdviceRequest) content;
                        TacticalAdvicePayload payload = engine.analyze(req);

                        // Send FIPA-ACL INFORM reply
                        ACLMessage reply = msg.createReply();
                        reply.setPerformative(ACLMessage.INFORM);
                        reply.setOntology(MessageTypes.ONTOLOGY_ADVICE);
                        reply.setContentObject(payload);
                        send(reply);

                        // Broadcast to SimulationEventManager for live Swing GUI inspection
                        SimulationEventManager.getInstance().publish(new SimulationEvent(
                                SimulationEvent.EventType.TACTICAL_ADVICE_ISSUED,
                                req.getTurn(),
                                getLocalName(),
                                msg.getSender().getLocalName(),
                                "Tactical advice issued: " + payload.getRecommendedStrategy() +
                                        " (" + payload.getToolsInvoked().size() + " tools called)",
                                payload
                        ));
                    }
                } catch (Exception e) {
                    System.err.println("[" + getLocalName() + "] Error processing advice request: " + e.getMessage());
                }
            } else {
                block();
            }
        }
    }
}
