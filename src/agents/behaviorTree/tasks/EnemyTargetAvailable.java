package agents.behaviorTree.tasks;

import agents.behaviorTree.bt.Blackboard;
import agents.behaviorTree.bt.Condition;

// some stompable enemy is close enough to go after
public class EnemyTargetAvailable extends Condition {

    @Override
    protected boolean check(Blackboard bb) {
        return Bb.scout(bb).enemy != null;
    }
}
