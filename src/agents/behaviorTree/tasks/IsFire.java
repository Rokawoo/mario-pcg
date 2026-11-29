package agents.behaviorTree.tasks;

import agents.behaviorTree.bt.Blackboard;
import agents.behaviorTree.bt.Condition;

// fire mario can throw fireballs
public class IsFire extends Condition {

    @Override
    protected boolean check(Blackboard bb) {
        return Bb.world(bb).mode == 2;
    }
}
