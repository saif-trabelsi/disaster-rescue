package fr.univ.iad.core;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable 2D grid position with utility methods for distance and neighbourhood.
 */
public final class Position implements Serializable, Comparable<Position> {
    private static final long serialVersionUID = 1L;

    private final int x;
    private final int y;

    public Position(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int manhattanDistance(Position other) {
        if (other == null) return Integer.MAX_VALUE;
        return Math.abs(this.x - other.x) + Math.abs(this.y - other.y);
    }

    public double euclideanDistance(Position other) {
        if (other == null) return Double.MAX_VALUE;
        int dx = this.x - other.x;
        int dy = this.y - other.y;
        return Math.sqrt(dx * dx + dy * dy);
    }

    public List<Position> getNeighbours4(int width, int height) {
        List<Position> neighbours = new ArrayList<>(4);
        int[] dx = {0, 0, -1, 1};
        int[] dy = {-1, 1, 0, 0};
        for (int i = 0; i < 4; i++) {
            int nx = x + dx[i];
            int ny = y + dy[i];
            if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                neighbours.add(new Position(nx, ny));
            }
        }
        return neighbours;
    }

    public List<Position> getNeighbours8(int width, int height) {
        List<Position> neighbours = new ArrayList<>(8);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx == 0 && dy == 0) continue;
                int nx = x + dx;
                int ny = y + dy;
                if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                    neighbours.add(new Position(nx, ny));
                }
            }
        }
        return neighbours;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Position)) return false;
        Position position = (Position) o;
        return x == position.x && y == position.y;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y);
    }

    @Override
    public int compareTo(Position o) {
        if (this.y != o.y) return Integer.compare(this.y, o.y);
        return Integer.compare(this.x, o.x);
    }

    @Override
    public String toString() {
        return "(" + y + "," + x + ")";
    }
}
