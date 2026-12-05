package fr.univ.iad;

import fr.univ.iad.agents.CommandCenterAgent;
import fr.univ.iad.agents.DroneAgent;
import fr.univ.iad.agents.EnvironmentAgent;
import fr.univ.iad.agents.RescuerAgent;
import fr.univ.iad.agents.TacticalAdvisorAgent;
import fr.univ.iad.comm.SimulationEventManager;
import fr.univ.iad.config.GameConfig;
import fr.univ.iad.core.SimulationController;
import fr.univ.iad.core.SimulationJsonLogger;
import fr.univ.iad.experiments.BatchRunner;
import fr.univ.iad.ui.MainWindow;
import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;

import javax.swing.*;
import java.util.Arrays;

/**
 * Main application launcher for the Disaster Rescue Multi-Agent System.
 * Supports GUI demo mode, headless simulations, and batch experiments.
 */
public class Launcher {

    private static AgentContainer activeContainer;

    public static void main(String[] args) {
        // Prevent Windows hybrid-GPU (iGPU + RTX) Java2D Direct3D Swing flicker/blinking
        System.setProperty("sun.java2d.d3d", "false");
        System.setProperty("sun.java2d.noddraw", "true");

        System.out.println("=================================================================");
        System.out.println("   DISASTER RESCUE - MULTI-AGENT SYSTEM (JADE PLATFORM)");
        System.out.println("   Intelligence and Architectures of Agents - University Project");
        System.out.println("=================================================================");

        GameConfig config = new GameConfig();
        boolean launchRma = false;
        boolean launchSniffer = false;
        boolean runBatch = false;

        // Parse CLI arguments
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if ("--headless".equalsIgnoreCase(arg)) {
                config.setHeadless(true);
            } else if ("--batch".equalsIgnoreCase(arg)) {
                runBatch = true;
                config.setHeadless(true);
            } else if ("--rma".equalsIgnoreCase(arg)) {
                launchRma = true;
            } else if ("--sniffer".equalsIgnoreCase(arg)) {
                launchSniffer = true;
            } else if ("--no-comm".equalsIgnoreCase(arg)) {
                config.setCommunicationEnabled(false);
            } else if ("--seed".equalsIgnoreCase(arg) && i + 1 < args.length) {
                config.setSeed(Long.parseLong(args[++i]));
            } else if ("--policy".equalsIgnoreCase(arg) && i + 1 < args.length) {
                config.setReconsiderationPolicy(args[++i]);
            } else if ("--strategy-mode".equalsIgnoreCase(arg) && i + 1 < args.length) {
                config.setStrategyMode(args[++i]);
            } else if ("--rescuers".equalsIgnoreCase(arg) && i + 1 < args.length) {
                config.setNumRescuers(Integer.parseInt(args[++i]));
            } else if ("--drones".equalsIgnoreCase(arg) && i + 1 < args.length) {
                config.setNumDrones(Integer.parseInt(args[++i]));
            } else if ("--llm-provider".equalsIgnoreCase(arg) && i + 1 < args.length) {
                config.setLlmProvider(args[++i]);
            } else if ("--llm-model".equalsIgnoreCase(arg) && i + 1 < args.length) {
                config.setLlmModel(args[++i]);
            } else if ("--llm-url".equalsIgnoreCase(arg) && i + 1 < args.length) {
                config.setLlmEndpointUrl(args[++i]);
            } else if ("--llm-key".equalsIgnoreCase(arg) && i + 1 < args.length) {
                config.setLlmApiKey(args[++i]);
            } else if ("--no-advisor".equalsIgnoreCase(arg)) {
                config.setAdvisorEnabled(false);
            } else if ("--help".equalsIgnoreCase(arg)) {
                printHelp();
                return;
            }
        }

        if (runBatch) {
            System.out.println("[Launcher] Starting batch experiments mode...");
            BatchRunner.runAllExperiments();
            return;
        }

        // Start JADE Platform
        startSimulation(config, launchRma, launchSniffer);
    }

    public static void launchHeadlessOrGui(GameConfig config) {
        startSimulation(config, false, false);
    }

    private static SimulationJsonLogger activeJsonLogger;

    public static synchronized AgentContainer startSimulation(GameConfig config, boolean launchRma, boolean launchSniffer) {
        try {
            if (activeJsonLogger != null) {
                SimulationEventManager.getInstance().removeListener(activeJsonLogger);
                activeJsonLogger.close();
                activeJsonLogger = null;
            }
            if (activeContainer != null) {
                try {
                    activeContainer.kill();
                } catch (Exception ignored) {}
                activeContainer = null;
                SimulationController.getInstance().reset();
                Thread.sleep(250);
            }

            Runtime rt = Runtime.instance();
            Profile p = new ProfileImpl();
            p.setParameter(Profile.MAIN_HOST, "localhost");
            p.setParameter(Profile.MAIN_PORT, "1099");
            p.setParameter(Profile.GUI, "false");

            AgentContainer mainContainer = rt.createMainContainer(p);
            activeContainer = mainContainer;

            activeJsonLogger = new SimulationJsonLogger(config.getSeed());
            SimulationEventManager.getInstance().addListener(activeJsonLogger);

            // 1. Launch RMA if requested
            if (launchRma) {
                AgentController rma = mainContainer.createNewAgent("rma", "jade.tools.rma.rma", new Object[]{});
                rma.start();
                System.out.println("[Launcher] JADE RMA agent started.");
            }

            // 2. Launch Sniffer if requested
            if (launchSniffer) {
                AgentController sniffer = mainContainer.createNewAgent("sniffer", "jade.tools.sniffer.Sniffer", new Object[]{});
                sniffer.start();
                System.out.println("[Launcher] JADE Sniffer agent started.");
            }

            // 3. Launch Environment Agent (Referee)
            AgentController env = mainContainer.createNewAgent("Environment", EnvironmentAgent.class.getName(), new Object[]{config});
            env.start();

            // 4. Launch Command Center Agent
            AgentController cc = mainContainer.createNewAgent("CommandCenter", CommandCenterAgent.class.getName(),
                    new Object[]{config.isCommunicationEnabled(), config.getGridWidth(), config.getGridHeight(), config});
            cc.start();

            // 5. Launch Rescuer Agents (BDI)
            for (int i = 1; i <= config.getNumRescuers(); i++) {
                String name = "Rescuer-" + i;
                AgentController rescuer = mainContainer.createNewAgent(name, RescuerAgent.class.getName(),
                        new Object[]{config.getReconsiderationPolicy(), config.isCommunicationEnabled(), config.getGridWidth(), config.getGridHeight()});
                rescuer.start();
            }

            // 6. Launch Drone Agents (Reactive)
            for (int i = 1; i <= config.getNumDrones(); i++) {
                String name = "Drone-" + i;
                AgentController drone = mainContainer.createNewAgent(name, DroneAgent.class.getName(),
                        new Object[]{config.isCommunicationEnabled(), config.getGridWidth(), config.getGridHeight()});
                drone.start();
            }

            // 7. Launch Tactical Advisor Agent (Agentic AI / LLM Supervisor)
            if (config.isAdvisorEnabled()) {
                AgentController advisor = mainContainer.createNewAgent("TacticalAdvisor",
                        TacticalAdvisorAgent.class.getName(),
                        new Object[]{config.getLlmProvider(), config.getLlmModel(), config.getLlmEndpointUrl(), config.getLlmApiKey()});
                advisor.start();
                System.out.println("[Launcher] TacticalAdvisorAgent (Agentic LLM Supervisor) started.");
            }

            // 8. Launch Swing GUI if not headless
            if (!config.isHeadless()) {
                SwingUtilities.invokeLater(() -> {
                    MainWindow window = new MainWindow(config);
                    window.setVisible(true);
                });
            }

            return mainContainer;
        } catch (Exception e) {
            System.err.println("[Launcher] Failed to start JADE container: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    private static void printHelp() {
        System.out.println("Disaster Rescue MAS Launcher Options:");
        System.out.println("  --gui             Launch interactive Swing GUI (default)");
        System.out.println("  --headless        Run headless simulation without GUI");
        System.out.println("  --batch           Execute 4 automated batch experiments and generate charts/CSV");
        System.out.println("  --rma             Launch JADE Remote Monitoring Agent (GUI)");
        System.out.println("  --sniffer         Launch JADE Sniffer Agent for message inspection");
        System.out.println("  --seed <long>     Set world generation seed (default: 42)");
        System.out.println("  --no-comm         Disable inter-agent communication (ablation study)");
        System.out.println("  --policy <P>      Set BDI reconsideration policy: CAUTIOUS (default) or BOLD");
        System.out.println("  --rescuers <int>  Number of rescuers (default: 3)");
        System.out.println("  --drones <int>    Number of drones (default: 2)");
        System.out.println("  --strategy-mode   Cognitive strategy mode: DYNAMIC (default) or FIXED_RESCUE");
        System.out.println("  --llm-provider    LLM Supervisor: OFFLINE (default), OLLAMA, OPENAI, OPENROUTER, or GEMINI");
        System.out.println("  --llm-model <M>   LLM model name (default: mistral / llama3)");
        System.out.println("  --llm-url <url>   Ollama/API endpoint URL");
        System.out.println("  --no-advisor      Disable TacticalAdvisorAgent");
        System.out.println("  --help            Show this help message");
    }
}
