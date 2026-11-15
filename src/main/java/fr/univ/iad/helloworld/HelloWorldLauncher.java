package fr.univ.iad.helloworld;

import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;

public class HelloWorldLauncher {
    public static void main(String[] args) {
        System.out.println("=== Testing JADE Platform: Hello World ===");
        Runtime rt = Runtime.instance();
        Profile p = new ProfileImpl();
        p.setParameter(Profile.MAIN_HOST, "localhost");
        p.setParameter(Profile.MAIN_PORT, "1099");
        p.setParameter(Profile.GUI, "false");

        AgentContainer mainContainer = rt.createMainContainer(p);
        try {
            AgentController receiver = mainContainer.createNewAgent("receiver", ReceiverAgent.class.getName(), null);
            receiver.start();

            Thread.sleep(500);

            AgentController sender = mainContainer.createNewAgent("sender", SenderAgent.class.getName(), null);
            sender.start();

            Thread.sleep(1500);
            System.out.println("=== Hello World test finished successfully ===");
            mainContainer.kill();
            rt.shutDown();
            System.exit(0);
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}
