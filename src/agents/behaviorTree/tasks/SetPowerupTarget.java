package agents.behaviorTree.tasks;

import agents.behaviorTree.bt.Action;
import agents.behaviorTree.bt.Blackboard;
import agents.behaviorTree.bt.Status;
import agents.behaviorTree.mario.Goal;
import agents.behaviorTree.mario.Keys;
import agents.behaviorTree.mario.Scout;

// chase the mushroom or flower thats out
public class SetPowerupTarget extends Action {

    @Override
    public Status run(Blackboard bb) {
        Scout.Cand c = Bb.scout(bb).item;
        if (c == null) {
            return Status.FAILURE;
        }
        // items move so one id for all of them
        Goal g = Goal.at("powerUp", "item", c.x, c.y);
        g.wPower = 600;
        g.reachBonus = 80;
        g.tolX = 12;
        g.tolY = 14;
        bb.put(Keys.GOAL, g);
        return Status.SUCCESS;
    }
}
