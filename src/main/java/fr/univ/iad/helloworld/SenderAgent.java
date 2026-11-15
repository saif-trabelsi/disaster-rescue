package fr.univ.iad.helloworld;

import jade.core.Agent;
import jade.core.AID;
import jade.core.behaviours.OneShotBehaviour;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;

public class SenderAgent extends Agent {
    @Override
    protected void setup() {
        System.out.println("[SenderAgent] Initialized with AID: " + getAID().getName());
        addBehaviour(new OneShotBehaviour() {
            @Override
            public void action() {
                ACLMessage msg = new ACLMessage(ACLMessage.INFORM);
                msg.addReceiver(new AID("receiver", AID.ISLOCALNAME));
                msg.setLanguage("English");
                msg.setOntology("HelloWorld-Ontology");
                msg.setContent("Hello JADE World from SenderAgent!");
                System.out.println("[SenderAgent] Sending ACL message to receiver...");
                send(msg);
            }
        });
    }
}
