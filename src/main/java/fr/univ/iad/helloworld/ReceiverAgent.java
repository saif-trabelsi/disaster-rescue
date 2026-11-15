package fr.univ.iad.helloworld;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;

public class ReceiverAgent extends Agent {
    @Override
    protected void setup() {
        System.out.println("[ReceiverAgent] Initialized with AID: " + getAID().getName());
        addBehaviour(new CyclicBehaviour() {
            @Override
            public void action() {
                ACLMessage msg = receive();
                if (msg != null) {
                    System.out.println("[ReceiverAgent] RECEIVED ACL Message!");
                    System.out.println("  Sender: " + msg.getSender().getLocalName());
                    System.out.println("  Performative: " + ACLMessage.getPerformative(msg.getPerformative()));
                    System.out.println("  Ontology: " + msg.getOntology());
                    System.out.println("  Content: " + msg.getContent());
                    System.out.println("[ReceiverAgent] Verification SUCCESSFUL: JADE 4.6.0 platform is working.");
                } else {
                    block();
                }
            }
        });
    }
}
