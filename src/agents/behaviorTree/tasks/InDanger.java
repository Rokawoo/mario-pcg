package agents.behaviorTree.tasks;

import agents.behaviorTree.bt.Blackboard;
import agents.behaviorTree.bt.Condition;
import agents.behaviorTree.mario.Scout;

// an enemy is right next to mario and closing in
public class InDanger extends Condition {
    private double range;

    @Override
    protected void setup() {
        range = num("range", 40);
    }

    @Override
    protected boolean check(Blackboard bb) {
        Scout s = Bb.scout(bb);
        s.threat = Scout.nearestThreat(Bb.world(bb), range);
        return s.threat != null;
    }
}
