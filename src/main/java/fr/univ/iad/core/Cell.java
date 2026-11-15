package fr.univ.iad.core;

import java.io.Serializable;
import java.util.Objects;

/**
 * Represents a cell in the simulation grid.
 */
public class Cell implements Serializable {
    private static final long serialVersionUID = 1L;

    private final Position position;
    private CellType type;

    public Cell(Position position, CellType type) {
        this.position = Objects.requireNonNull(position);
        this.type = Objects.requireNonNull(type);
    }

    public Position getPosition() {
        return position;
    }

    public CellType getType() {
        return type;
    }

    public void setType(CellType type) {
        this.type = Objects.requireNonNull(type);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Cell)) return false;
        Cell cell = (Cell) o;
        return Objects.equals(position, cell.position) && type == cell.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(position, type);
    }

    @Override
    public String toString() {
        return "Cell{" + position + ", " + type + "}";
    }
}
