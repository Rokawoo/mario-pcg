package agents.behaviorTree.tasks;

import agents.behaviorTree.bt.Action;
import agents.behaviorTree.bt.Blackboard;
import agents.behaviorTree.bt.Status;
import agents.behaviorTree.mario.Goal;
import agents.behaviorTree.mario.Keys;
import agents.behaviorTree.mario.Scout;

// go land on the best enemy, the kill itself is the reward
public class SetEnemyTarget extends Action {

    @Override
    public Status run(Blackboard bb) {
        Scout.Cand c = Bb.scout(bb).enemy;
        if (c == null) {
            return Status.FAILURE;
        }
        Goal g = Goal.at("stomp", c.id, c.x, c.y);
        g.wKill = 140;
        g.wDist = 0.5;
        g.reachBonus = 0;
        g.tolX = 0;
        g.tolY = 0;
        bb.put(Keys.GOAL, g);
        return Status.SUCCESS;
    }
}
