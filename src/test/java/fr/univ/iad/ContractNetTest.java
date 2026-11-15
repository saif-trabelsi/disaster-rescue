package fr.univ.iad;

import fr.univ.iad.agents.bdi.BdiEngine;
import fr.univ.iad.comm.BidProposal;
import fr.univ.iad.comm.RescueTaskCfp;
import fr.univ.iad.config.GameConfig;
import fr.univ.iad.core.Cell;
import fr.univ.iad.core.CellType;
import fr.univ.iad.core.Position;
import fr.univ.iad.core.World.PerceptionData;
import fr.univ.iad.experiments.HeadlessSimulator;
import fr.univ.iad.experiments.RunResult;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class ContractNetTest {

    @Test
    public void testBidComputationFeasibilityAndCost() {
        BdiEngine engine = new BdiEngine("Rescuer-1", "CAUTIOUS", 20, 20);
        Position rescuerPos = new Position(2, 2);

        PerceptionData perc = new PerceptionData("Rescuer-1", rescuerPos,
                Collections.singletonList(new Cell(new Position(0, 0), CellType.HOSPITAL)),
                Collections.emptyList(), Collections.emptyList(), 1, -1, 0, 0, 0, 0);
        engine.getBeliefs().revise(perc);

        // Victim at (2, 6): distance 4
        RescueTaskCfp cfp = new RescueTaskCfp("TASK-1", 10, new Position(2, 6), 80.0);
        BidProposal bid = engine.computeBid(cfp);

        assertTrue(bid.isFeasible());
        assertEquals("Rescuer-1", bid.getRescuerName());
        assertTrue(bid.getCost() >= 4.0, "Cost must be at least direct distance");
    }

    @Test
    public void testInfeasibleBidWhenCarryingVictim() {
        BdiEngine engine = new BdiEngine("Rescuer-Busy", "CAUTIOUS", 20, 20);
        Position rescuerPos = new Position(3, 3);

        // Carrying victim #5
        PerceptionData perc = new PerceptionData("Rescuer-Busy", rescuerPos,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), 1, 5, 0, 0, 0, 0);
        engine.getBeliefs().revise(perc);

        RescueTaskCfp cfp = new RescueTaskCfp("TASK-99", 99, new Position(8, 8), 100.0);
        BidProposal bid = engine.computeBid(cfp);

        assertFalse(bid.isFeasible(), "A rescuer already carrying a victim cannot bid feasibly on new tasks");
    }

    @Test
    public void testInfeasibleBidWhenAlreadyAssignedTask() {
        BdiEngine engine = new BdiEngine("Rescuer-Assigned", "CAUTIOUS", 20, 20);
        Position rescuerPos = new Position(3, 3);
        PerceptionData perc = new PerceptionData("Rescuer-Assigned", rescuerPos,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), 1, -1, 0, 0, 0, 0);
        engine.getBeliefs().revise(perc);
        engine.getBeliefs().assignTask("TASK-1", 1, new Position(5, 5));

        RescueTaskCfp cfp = new RescueTaskCfp("TASK-2", 2, new Position(8, 8), 100.0);
        BidProposal bid = engine.computeBid(cfp);

        assertFalse(bid.isFeasible(), "A rescuer already assigned to an active task cannot accept another task");
    }

    @Test
    public void testContractNetScalingRescuerCountChangesAwards() {
        // Multi-agent task allocation scaling test:
        // When 4 tasks are announced in parallel, 2 rescuers can only win 2 tasks simultaneously,
        // while 4 rescuers can win 4 tasks simultaneously.
        List<BdiEngine> twoRescuers = new ArrayList<>();
        twoRescuers.add(new BdiEngine("R-1", "CAUTIOUS", 20, 20));
        twoRescuers.add(new BdiEngine("R-2", "CAUTIOUS", 20, 20));

        List<BdiEngine> fourRescuers = new ArrayList<>();
        fourRescuers.add(new BdiEngine("R-1", "CAUTIOUS", 20, 20));
        fourRescuers.add(new BdiEngine("R-2", "CAUTIOUS", 20, 20));
        fourRescuers.add(new BdiEngine("R-3", "CAUTIOUS", 20, 20));
        fourRescuers.add(new BdiEngine("R-4", "CAUTIOUS", 20, 20));

        for (BdiEngine r : twoRescuers) {
            r.getBeliefs().revise(new PerceptionData(r.getBeliefs().getAgentName(), new Position(0, 0),
                    Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), 1, -1, 0, 0, 0, 0));
        }
        for (BdiEngine r : fourRescuers) {
            r.getBeliefs().revise(new PerceptionData(r.getBeliefs().getAgentName(), new Position(0, 0),
                    Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), 1, -1, 0, 0, 0, 0));
        }

        List<RescueTaskCfp> cfps = List.of(
                new RescueTaskCfp("T-1", 1, new Position(5, 5), 100.0),
                new RescueTaskCfp("T-2", 2, new Position(6, 6), 90.0),
                new RescueTaskCfp("T-3", 3, new Position(7, 7), 80.0),
                new RescueTaskCfp("T-4", 4, new Position(8, 8), 70.0)
        );

        int awardsWithTwo = allocateTasks(twoRescuers, cfps);
        // Reset assignments for four rescuers
        for (BdiEngine r : fourRescuers) {
            r.getBeliefs().clearAssignment();
        }
        int awardsWithFour = allocateTasks(fourRescuers, cfps);

        assertEquals(2, awardsWithTwo, "2 rescuers must be awarded at most 2 parallel tasks");
        assertEquals(4, awardsWithFour, "4 rescuers must be awarded 4 parallel tasks");
        assertTrue(awardsWithFour > awardsWithTwo, "Rescuer team scaling directly increases parallel task awards");
    }

    private int allocateTasks(List<BdiEngine> rescuers, List<RescueTaskCfp> cfps) {
        int awards = 0;
        for (RescueTaskCfp cfp : cfps) {
            BidProposal bestBid = null;
            for (BdiEngine r : rescuers) {
                BidProposal bid = r.computeBid(cfp);
                if (bid.isFeasible() && (bestBid == null || bid.compareTo(bestBid) < 0)) {
                    bestBid = bid;
                }
            }
            if (bestBid != null) {
                awards++;
                for (BdiEngine r : rescuers) {
                    if (r.getBeliefs().getAgentName().equals(bestBid.getRescuerName())) {
                        r.getBeliefs().assignTask(cfp.getTaskId(), cfp.getVictimId(), cfp.getVictimPosition());
                        break;
                    }
                }
            }
        }
        return awards;
    }
}
