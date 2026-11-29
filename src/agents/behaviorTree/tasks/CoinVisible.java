package agents.behaviorTree.tasks;

import agents.behaviorTree.bt.Blackboard;
import agents.behaviorTree.bt.Condition;

// a coin we havent given up on is in view (or remembered near by)
public class CoinVisible extends Condition {

    @Override
    protected boolean check(Blackboard bb) {
        return Bb.scout(bb).coin != null;
    }
}
