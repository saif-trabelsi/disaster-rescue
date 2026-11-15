package fr.univ.iad.core;

import java.io.Serializable;
import java.util.Objects;

/**
 * Represents an injured victim awaiting rescue.
 */
public class Victim implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private Position position;
    private boolean discovered;
    private boolean carried;
    private String carriedByRescuerId;
    private boolean rescued;
    private boolean lostToFire;
    private boolean threatened; // Adjacent to an active fire cell
    private int turnDiscovered = -1;
    private int turnRescued = -1;

    public Victim(int id, Position position) {
        this.id = id;
        this.position = Objects.requireNonNull(position);
        this.discovered = false;
        this.carried = false;
        this.carriedByRescuerId = null;
        this.rescued = false;
        this.lostToFire = false;
        this.threatened = false;
    }

    public int getId() {
        return id;
    }

    public Position getPosition() {
        return position;
    }

    public void setPosition(Position position) {
        this.position = position;
    }

    public boolean isDiscovered() {
        return discovered;
    }

    public void setDiscovered(boolean discovered, int currentTurn) {
        this.discovered = discovered;
        if (discovered && this.turnDiscovered < 0) {
            this.turnDiscovered = currentTurn;
        }
    }

    public boolean isCarried() {
        return carried;
    }

    public void setCarried(boolean carried, String rescuerId) {
        this.carried = carried;
        this.carriedByRescuerId = rescuerId;
    }

    public String getCarriedByRescuerId() {
        return carriedByRescuerId;
    }

    public boolean isRescued() {
        return rescued;
    }

    public void setRescued(boolean rescued, int currentTurn) {
        this.rescued = rescued;
        if (rescued && this.turnRescued < 0) {
            this.turnRescued = currentTurn;
        }
    }

    public boolean isLostToFire() {
        return lostToFire;
    }

    public void setLostToFire(boolean lostToFire) {
        this.lostToFire = lostToFire;
        if (lostToFire) {
            this.threatened = false;
        }
    }

    public boolean isThreatened() {
        return threatened;
    }

    public void setThreatened(boolean threatened) {
        this.threatened = threatened;
    }

    public int getTurnDiscovered() {
        return turnDiscovered;
    }

    public int getTurnRescued() {
        return turnRescued;
    }

    public boolean isAvailableForRescue() {
        return discovered && !carried && !rescued && !lostToFire;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Victim victim = (Victim) o;
        return id == victim.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Victim{" +
                "id=" + id +
                ", pos=" + position +
                ", discovered=" + discovered +
                ", carried=" + carried +
                ", rescued=" + rescued +
                ", lost=" + lostToFire +
                ", threatened=" + threatened +
                '}';
    }
}
