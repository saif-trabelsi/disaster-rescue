package fr.univ.iad;

import fr.univ.iad.comm.*;
import fr.univ.iad.core.Position;
import jade.lang.acl.ACLMessage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class SerializationTest {

    @Test
    public void testAclMessageSerialization() throws Exception {
        // Test ActionPayload
        ActionPayload action = new ActionPayload("Rescuer-1", MessageTypes.ACTION_MOVE, new Position(3, 4), 12);
        ACLMessage msgAction = new ACLMessage(ACLMessage.REQUEST);
        msgAction.setContentObject(action);

        ActionPayload deserializedAction = (ActionPayload) msgAction.getContentObject();
        assertNotNull(deserializedAction);
        assertEquals("Rescuer-1", deserializedAction.getAgentName());
        assertEquals(MessageTypes.ACTION_MOVE, deserializedAction.getActionType());
        assertEquals(new Position(3, 4), deserializedAction.getTargetPosition());
        assertEquals(12, deserializedAction.getTurn());

        // Test VictimAlert
        VictimAlert vAlert = new VictimAlert(7, new Position(8, 9), "Drone-1", 5);
        ACLMessage msgVictim = new ACLMessage(ACLMessage.INFORM);
        msgVictim.setContentObject(vAlert);

        VictimAlert desVictim = (VictimAlert) msgVictim.getContentObject();
        assertEquals(7, desVictim.getVictimId());
        assertEquals(new Position(8, 9), desVictim.getPosition());

        // Test RescueTaskCfp & BidProposal
        RescueTaskCfp cfp = new RescueTaskCfp("TASK-10", 3, new Position(12, 14), 150.0);
        ACLMessage msgCfp = new ACLMessage(ACLMessage.CFP);
        msgCfp.setContentObject(cfp);
        RescueTaskCfp desCfp = (RescueTaskCfp) msgCfp.getContentObject();
        assertEquals("TASK-10", desCfp.getTaskId());
        assertEquals(150.0, desCfp.getUrgency());

        BidProposal bid = new BidProposal("TASK-10", "Rescuer-2", 14.5, 20, true);
        ACLMessage msgBid = new ACLMessage(ACLMessage.PROPOSE);
        msgBid.setContentObject(bid);
        BidProposal desBid = (BidProposal) msgBid.getContentObject();
        assertEquals(14.5, desBid.getCost());
        assertTrue(desBid.isFeasible());
    }
}
