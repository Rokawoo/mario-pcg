package agents.behaviorTree.tasks;

import agents.behaviorTree.bt.Blackboard;
import agents.behaviorTree.bt.Condition;

// a mushroom or flower is out on screen
public class PowerupVisible extends Condition {

    @Override
    protected boolean check(Blackboard bb) {
        return Bb.scout(bb).item != null;
    }
}
