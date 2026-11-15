package fr.univ.iad.core;

import java.io.Serializable;

/**
 * Grid cell types.
 */
public enum CellType implements Serializable {
    FREE,
    WALL,
    FIRE,
    HOSPITAL,
    ASHES,
    UNKNOWN;

    public boolean isTraversable() {
        return this == FREE || this == HOSPITAL || this == FIRE || this == ASHES;
    }

    public boolean isSafe() {
        return this == FREE || this == HOSPITAL || this == ASHES;
    }
}
