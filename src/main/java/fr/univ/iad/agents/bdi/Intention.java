package fr.univ.iad.agents.bdi;

import fr.univ.iad.core.Position;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Committed Intention representing an active plan to satisfy a Desire.
 */
public class Intention implements Serializable {
    private static final long serialVersionUID = 1L;

    private final Desire desire;
    private final Position targetPosition;
    private final int targetVictimId;
    private final List<Position> plan;
    private int stepIndex;

    public Intention(Desire desire, Position targetPosition, int targetVictimId, List<Position> plan) {
        this.desire = desire;
        this.targetPosition = targetPosition;
        this.targetVictimId = targetVictimId;
        this.plan = plan != null ? new ArrayList<>(plan) : new ArrayList<>();
        this.stepIndex = 0;
    }

    public Desire getDesire() {
        return desire;
    }

    public Position getTargetPosition() {
        return targetPosition;
    }

    public int getTargetVictimId() {
        return targetVictimId;
    }

    public List<Position> getPlan() {
        return Collections.unmodifiableList(plan);
    }

    public int getStepIndex() {
        return stepIndex;
    }

    public boolean hasNextStep() {
        return plan != null && stepIndex < plan.size();
    }

    public Position getNextStep() {
        if (hasNextStep()) {
            return plan.get(stepIndex);
        }
        return null;
    }

    public void advanceStep() {
        stepIndex++;
    }

    public boolean isCompleted(Position currentPos) {
        if (targetPosition != null && targetPosition.equals(currentPos)) {
            return true;
        }
        return !hasNextStep();
    }

    @Override
    public String toString() {
        return desire + " -> " + targetPosition + " [step " + stepIndex + "/" + (plan != null ? plan.size() : 0) + "]";
    }
}
