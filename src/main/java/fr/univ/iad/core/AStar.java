package fr.univ.iad.core;

import java.util.*;

/**
 * A* pathfinding algorithm on a 2D grid.
 * Supports obstacle avoidance and danger penalty near fire cells.
 * Rescuers NEVER path through impassable tiles (walls or fire).
 */
public class AStar {

    public static class Node implements Comparable<Node> {
        public final Position position;
        public double gCost;
        public double hCost;
        public Node parent;

        public Node(Position position, double gCost, double hCost, Node parent) {
            this.position = position;
            this.gCost = gCost;
            this.hCost = hCost;
            this.parent = parent;
        }

        public double fCost() {
            return gCost + hCost;
        }

        @Override
        public int compareTo(Node o) {
            return Double.compare(this.fCost(), o.fCost());
        }
    }

    /**
     * Finds the shortest safe path from start to goal.
     *
     * @param start starting position
     * @param goal target position
     * @param width grid width
     * @param height grid height
     * @param impassable set of impassable positions (walls, known fire)
     * @param dangerCells map of positions to risk penalty (cells near fire)
     * @return list of positions from start to goal (inclusive), or empty list if no path exists.
     */
    public static List<Position> findPath(Position start, Position goal, int width, int height,
                                          Set<Position> impassable, Map<Position, Double> dangerCells) {
        if (start == null || goal == null) return Collections.emptyList();
        if (start.equals(goal)) return Collections.singletonList(start);

        // If goal itself is impassable (e.g. burning fire cell or wall), path is impossible
        if (impassable != null && impassable.contains(goal)) {
            return Collections.emptyList();
        }

        PriorityQueue<Node> openSet = new PriorityQueue<>();
        Map<Position, Double> gScores = new HashMap<>();
        Map<Position, Node> allNodes = new HashMap<>();

        Node startNode = new Node(start, 0.0, start.manhattanDistance(goal), null);
        openSet.add(startNode);
        gScores.put(start, 0.0);
        allNodes.put(start, startNode);

        Set<Position> closedSet = new HashSet<>();

        while (!openSet.isEmpty()) {
            Node current = openSet.poll();

            if (current.position.equals(goal)) {
                return reconstructPath(current);
            }

            closedSet.add(current.position);

            for (Position neighbour : current.position.getNeighbours4(width, height)) {
                if (closedSet.contains(neighbour)) continue;

                // Never path through impassable tiles (walls or fire)
                if (impassable != null && impassable.contains(neighbour)) {
                    continue;
                }

                double stepCost = 1.0;
                if (dangerCells != null && dangerCells.containsKey(neighbour)) {
                    stepCost += dangerCells.get(neighbour);
                }

                double tentativeG = current.gCost + stepCost;

                if (!gScores.containsKey(neighbour) || tentativeG < gScores.get(neighbour)) {
                    gScores.put(neighbour, tentativeG);
                    double h = neighbour.manhattanDistance(goal);
                    Node neighbourNode = new Node(neighbour, tentativeG, h, current);
                    allNodes.put(neighbour, neighbourNode);
                    openSet.add(neighbourNode);
                }
            }
        }

        return Collections.emptyList(); // No path found
    }

    public static List<Position> findPath(Position start, Position goal, int width, int height, Set<Position> impassable) {
        return findPath(start, goal, width, height, impassable, Collections.emptyMap());
    }

    private static List<Position> reconstructPath(Node goalNode) {
        List<Position> path = new ArrayList<>();
        Node curr = goalNode;
        while (curr != null) {
            path.add(curr.position);
            curr = curr.parent;
        }
        Collections.reverse(path);
        return path;
    }
}
