package fr.univ.iad.config;

import fr.univ.iad.core.Position;

import java.io.FileInputStream;
import java.io.InputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Global game and simulation configuration.
 */
public class GameConfig implements Serializable, Cloneable {
    private static final long serialVersionUID = 1L;

    private int gridWidth = 20;
    private int gridHeight = 20;
    private long seed = 42L;
    private int maxTurns = 200;
    private int numVictims = 9;
    private int visionRadius = 2;
    private int fireSpreadInterval = 5; // spread every N turns
    private double fireSpreadProb = 0.45; // spread probability per free neighbour
    private int initialFires = 4; // initial fires
    private int fireBurnDuration = 14; // turns before burning cell turns to ASHES
    private double wallRatio = 0.14;
    private int disabledDuration = 4; // K turns when agent steps on fire
    private int numDrones = 2;
    private int numRescuers = 3;
    private boolean communicationEnabled = true;
    private String reconsiderationPolicy = "CAUTIOUS"; // CAUTIOUS or BOLD
    private int stepDelayMs = 600; // default 600ms for clear observation
    private boolean headless = false;
    private List<Position> hospitalPositions = new ArrayList<>();

    // Urgency weights: U(v) = urgencyBase + urgencyFireWeight / (distanceToNearestFire + urgencyDistEpsilon)
    private double urgencyBase = 50.0;
    private double urgencyFireWeight = 200.0;
    private double urgencyDistEpsilon = 0.5;

    // Contract Net retry and cooldown
    private int cnetMaxRetries = 3;
    private int cnetCooldownTurns = 2;

    // Cognitive strategy mode: DYNAMIC (EXPLORE/RESCUE/EMERGENCY) vs FIXED_RESCUE
    private String strategyMode = "DYNAMIC";

    // Agentic AI / LLM Supervisor settings (Primary: GEMINI, Fallback: OLLAMA, Tertiary: OFFLINE)
    private String llmProvider = "GEMINI";
    private String llmModel = "gemini-2.5-flash";
    private String llmEndpointUrl = "https://generativelanguage.googleapis.com/v1beta/models/";
    private String llmApiKey = System.getenv("GEMINI_API_KEY") != null ? System.getenv("GEMINI_API_KEY") : "";
    private boolean advisorEnabled = true;

    public GameConfig() {
        hospitalPositions.add(new Position(0, 0));
        hospitalPositions.add(new Position(19, 19));
    }

    public static GameConfig loadFromProperties(String path) {
        GameConfig config = new GameConfig();
        Properties props = new Properties();
        try (InputStream in = new FileInputStream(path)) {
            props.load(in);
            if (props.containsKey("grid.width")) config.setGridWidth(Integer.parseInt(props.getProperty("grid.width")));
            if (props.containsKey("grid.height")) config.setGridHeight(Integer.parseInt(props.getProperty("grid.height")));
            if (props.containsKey("seed")) config.setSeed(Long.parseLong(props.getProperty("seed")));
            if (props.containsKey("maxTurns")) config.setMaxTurns(Integer.parseInt(props.getProperty("maxTurns")));
            if (props.containsKey("victims.count")) config.setNumVictims(Integer.parseInt(props.getProperty("victims.count")));
            if (props.containsKey("vision.radius")) config.setVisionRadius(Integer.parseInt(props.getProperty("vision.radius")));
            if (props.containsKey("fire.interval")) config.setFireSpreadInterval(Integer.parseInt(props.getProperty("fire.interval")));
            if (props.containsKey("fire.prob")) config.setFireSpreadProb(Double.parseDouble(props.getProperty("fire.prob")));
            if (props.containsKey("fire.initial")) config.setInitialFires(Integer.parseInt(props.getProperty("fire.initial")));
            if (props.containsKey("fire.burnDuration")) config.setFireBurnDuration(Integer.parseInt(props.getProperty("fire.burnDuration")));
            if (props.containsKey("fire.disabledDuration")) config.setDisabledDuration(Integer.parseInt(props.getProperty("fire.disabledDuration")));
            if (props.containsKey("drones.count")) config.setNumDrones(Integer.parseInt(props.getProperty("drones.count")));
            if (props.containsKey("rescuers.count")) config.setNumRescuers(Integer.parseInt(props.getProperty("rescuers.count")));
            if (props.containsKey("communication.enabled")) config.setCommunicationEnabled(Boolean.parseBoolean(props.getProperty("communication.enabled")));
            if (props.containsKey("reconsideration.policy")) config.setReconsiderationPolicy(props.getProperty("reconsideration.policy"));
            if (props.containsKey("stepDelayMs")) config.setStepDelayMs(Integer.parseInt(props.getProperty("stepDelayMs")));
            if (props.containsKey("headless")) config.setHeadless(Boolean.parseBoolean(props.getProperty("headless")));
            if (props.containsKey("strategy.mode")) config.setStrategyMode(props.getProperty("strategy.mode"));
            if (props.containsKey("llm.provider")) config.setLlmProvider(props.getProperty("llm.provider"));
            if (props.containsKey("llm.model")) config.setLlmModel(props.getProperty("llm.model"));
            if (props.containsKey("llm.url")) config.setLlmEndpointUrl(props.getProperty("llm.url"));
            if (props.containsKey("llm.apiKey")) config.setLlmApiKey(props.getProperty("llm.apiKey"));
            if (props.containsKey("advisor.enabled")) config.setAdvisorEnabled(Boolean.parseBoolean(props.getProperty("advisor.enabled")));
        } catch (Exception e) {
            System.err.println("Notice: Could not load properties file (" + path + "), using defaults: " + e.getMessage());
        }
        return config;
    }

    @Override
    public GameConfig clone() {
        try {
            GameConfig copy = (GameConfig) super.clone();
            copy.hospitalPositions = new ArrayList<>(this.hospitalPositions);
            return copy;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError();
        }
    }

    public int getGridWidth() { return gridWidth; }
    public void setGridWidth(int gridWidth) { this.gridWidth = gridWidth; }

    public int getGridHeight() { return gridHeight; }
    public void setGridHeight(int gridHeight) { this.gridHeight = gridHeight; }

    public long getSeed() { return seed; }
    public void setSeed(long seed) { this.seed = seed; }

    public int getMaxTurns() { return maxTurns; }
    public void setMaxTurns(int maxTurns) { this.maxTurns = maxTurns; }

    public int getNumVictims() { return numVictims; }
    public void setNumVictims(int numVictims) { this.numVictims = numVictims; }

    public int getVisionRadius() { return visionRadius; }
    public void setVisionRadius(int visionRadius) { this.visionRadius = visionRadius; }

    public int getFireSpreadInterval() { return fireSpreadInterval; }
    public void setFireSpreadInterval(int fireSpreadInterval) { this.fireSpreadInterval = fireSpreadInterval; }

    public double getFireSpreadProb() { return fireSpreadProb; }
    public void setFireSpreadProb(double fireSpreadProb) { this.fireSpreadProb = fireSpreadProb; }

    public int getInitialFires() { return initialFires; }
    public void setInitialFires(int initialFires) { this.initialFires = initialFires; }

    public int getFireBurnDuration() { return fireBurnDuration; }
    public void setFireBurnDuration(int fireBurnDuration) { this.fireBurnDuration = fireBurnDuration; }

    public double getWallRatio() { return wallRatio; }
    public void setWallRatio(double wallRatio) { this.wallRatio = wallRatio; }

    public int getDisabledDuration() { return disabledDuration; }
    public void setDisabledDuration(int disabledDuration) { this.disabledDuration = disabledDuration; }

    public int getNumDrones() { return numDrones; }
    public void setNumDrones(int numDrones) { this.numDrones = numDrones; }

    public int getNumRescuers() { return numRescuers; }
    public void setNumRescuers(int numRescuers) { this.numRescuers = numRescuers; }

    public boolean isCommunicationEnabled() { return communicationEnabled; }
    public void setCommunicationEnabled(boolean communicationEnabled) { this.communicationEnabled = communicationEnabled; }

    public String getReconsiderationPolicy() { return reconsiderationPolicy; }
    public void setReconsiderationPolicy(String reconsiderationPolicy) { this.reconsiderationPolicy = reconsiderationPolicy; }

    public int getStepDelayMs() { return stepDelayMs; }
    public void setStepDelayMs(int stepDelayMs) { this.stepDelayMs = stepDelayMs; }

    public boolean isHeadless() { return headless; }
    public void setHeadless(boolean headless) { this.headless = headless; }

    public List<Position> getHospitalPositions() { return hospitalPositions; }
    public void setHospitalPositions(List<Position> hospitalPositions) { this.hospitalPositions = hospitalPositions; }

    public double getUrgencyBase() { return urgencyBase; }
    public void setUrgencyBase(double urgencyBase) { this.urgencyBase = urgencyBase; }

    public double getUrgencyFireWeight() { return urgencyFireWeight; }
    public void setUrgencyFireWeight(double urgencyFireWeight) { this.urgencyFireWeight = urgencyFireWeight; }

    public double getUrgencyDistEpsilon() { return urgencyDistEpsilon; }
    public void setUrgencyDistEpsilon(double urgencyDistEpsilon) { this.urgencyDistEpsilon = urgencyDistEpsilon; }

    public int getCnetMaxRetries() { return cnetMaxRetries; }
    public void setCnetMaxRetries(int cnetMaxRetries) { this.cnetMaxRetries = cnetMaxRetries; }

    public int getCnetCooldownTurns() { return cnetCooldownTurns; }
    public void setCnetCooldownTurns(int cnetCooldownTurns) { this.cnetCooldownTurns = cnetCooldownTurns; }

    public String getStrategyMode() { return strategyMode; }
    public void setStrategyMode(String strategyMode) { this.strategyMode = strategyMode; }

    public String getLlmProvider() { return llmProvider; }
    public void setLlmProvider(String llmProvider) { this.llmProvider = llmProvider; }

    public String getLlmModel() { return llmModel; }
    public void setLlmModel(String llmModel) { this.llmModel = llmModel; }

    public String getLlmEndpointUrl() { return llmEndpointUrl; }
    public void setLlmEndpointUrl(String llmEndpointUrl) { this.llmEndpointUrl = llmEndpointUrl; }

    public String getLlmApiKey() { return llmApiKey; }
    public void setLlmApiKey(String llmApiKey) { this.llmApiKey = llmApiKey; }

    public boolean isAdvisorEnabled() { return advisorEnabled; }
    public void setAdvisorEnabled(boolean advisorEnabled) { this.advisorEnabled = advisorEnabled; }
}
