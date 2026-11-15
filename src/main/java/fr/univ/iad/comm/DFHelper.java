package fr.univ.iad.comm;

import jade.core.Agent;
import jade.core.AID;
import jade.domain.DFService;
import jade.domain.FIPAException;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;

import java.util.ArrayList;
import java.util.List;

/**
 * Utility class for interacting with the JADE Directory Facilitator (Yellow Pages).
 */
public class DFHelper {

    /**
     * Registers an agent with a specific service type.
     */
    public static void registerService(Agent agent, String serviceType, String serviceName) {
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(agent.getAID());
        ServiceDescription sd = new ServiceDescription();
        sd.setType(serviceType);
        sd.setName(serviceName != null ? serviceName : serviceType);
        dfd.addServices(sd);

        try {
            DFService.register(agent, dfd);
        } catch (FIPAException fe) {
            // If already registered, attempt to deregister then re-register
            try {
                DFService.deregister(agent);
                DFService.register(agent, dfd);
            } catch (FIPAException e) {
                System.err.println("[" + agent.getLocalName() + "] DF registration error: " + e.getMessage());
            }
        }
    }

    /**
     * Deregisters an agent from the DF.
     */
    public static void deregister(Agent agent) {
        try {
            DFService.deregister(agent);
        } catch (FIPAException fe) {
            // Ignored on teardown
        }
    }

    /**
     * Searches for agents offering a specific service.
     */
    public static List<AID> searchService(Agent agent, String serviceType) {
        List<AID> providers = new ArrayList<>();
        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription sd = new ServiceDescription();
        sd.setType(serviceType);
        template.addServices(sd);

        try {
            DFAgentDescription[] result = DFService.search(agent, template);
            if (result != null) {
                for (DFAgentDescription desc : result) {
                    providers.add(desc.getName());
                }
            }
        } catch (FIPAException fe) {
            System.err.println("[" + agent.getLocalName() + "] DF search error: " + fe.getMessage());
        }
        return providers;
    }
}
