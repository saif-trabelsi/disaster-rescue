package fr.univ.iad.core;

/**
 * Thread-safe controller for pausing, stepping, speed adjustment,
 * auto-pause on key events, and historical replay.
 */
public class SimulationController {
    private static final SimulationController INSTANCE = new SimulationController();

    private final ReplayBuffer replayBuffer = new ReplayBuffer();

    private volatile boolean paused = false;
    private volatile boolean singleStepRequested = false;
    private volatile int stepDelayMs = 900;
    private volatile boolean stopRequested = false;

    private volatile int replayTurn = -1; // -1 if running live, >= 0 if scrubbing replay
    private volatile boolean autoPauseOnKeyEvents = false;
    private volatile boolean guidedDemoRunning = false;

    private SimulationController() {}

    public static SimulationController getInstance() {
        return INSTANCE;
    }

    public synchronized void pause() {
        this.paused = true;
    }

    public synchronized void resume() {
        this.paused = false;
        this.replayTurn = -1; // return to live mode
        notifyAll();
    }

    public synchronized void togglePause() {
        if (paused) {
            resume();
        } else {
            pause();
        }
    }

    public synchronized void requestSingleStep() {
        this.singleStepRequested = true;
        this.paused = false;
        notifyAll();
    }

    public synchronized boolean consumeSingleStepIfReady() {
        if (!paused) return true;
        if (singleStepRequested) {
            singleStepRequested = false;
            paused = true;
            return true;
        }
        return false;
    }

    public synchronized void waitIfPaused() throws InterruptedException {
        while (paused && !singleStepRequested && !stopRequested) {
            wait();
        }
        if (singleStepRequested) {
            singleStepRequested = false;
            paused = true; // Pause again after executing the single step
        }
    }

    public void stopSimulation() {
        this.stopRequested = true;
        resume();
    }

    public void reset() {
        this.paused = false;
        this.singleStepRequested = false;
        this.stopRequested = false;
        this.replayTurn = -1;
        this.replayBuffer.clear();
    }

    public ReplayBuffer getReplayBuffer() {
        return replayBuffer;
    }

    public boolean isPaused() { return paused; }
    public int getStepDelayMs() { return stepDelayMs; }
    public void setStepDelayMs(int delayMs) { this.stepDelayMs = delayMs; }
    public boolean isStopRequested() { return stopRequested; }

    public int getReplayTurn() { return replayTurn; }
    public void setReplayTurn(int turn) {
        this.replayTurn = turn;
        if (turn >= 0) {
            this.paused = true;
        }
    }
    public boolean isReplaying() { return replayTurn >= 0; }

    public boolean isAutoPauseOnKeyEvents() { return autoPauseOnKeyEvents; }
    public void setAutoPauseOnKeyEvents(boolean autoPause) { this.autoPauseOnKeyEvents = autoPause; }

    public boolean isGuidedDemoRunning() { return guidedDemoRunning; }
    public void setGuidedDemoRunning(boolean guidedDemoRunning) { this.guidedDemoRunning = guidedDemoRunning; }
}
