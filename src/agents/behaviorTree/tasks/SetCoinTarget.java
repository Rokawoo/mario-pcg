package agents.behaviorTree.tasks;

import agents.behaviorTree.bt.Action;
import agents.behaviorTree.bt.Blackboard;
import agents.behaviorTree.bt.Status;
import agents.behaviorTree.mario.Goal;
import agents.behaviorTree.mario.Keys;
import agents.behaviorTree.mario.Nav;
import agents.behaviorTree.mario.Scout;
import agents.behaviorTree.mario.WorldModel;

// head for the best coin, others on the way count too
// if it is more than one jump up, aim for a stepping stone floor first
public class SetCoinTarget extends Action {

    @Override
    public Status run(Blackboard bb) {
        Scout.Cand c = Bb.scout(bb).coin;
        if (c == null) {
            return Status.FAILURE;
        }
        WorldModel w = Bb.world(bb);
        float[] hop = Nav.waypoint(w, c.tx, c.ty);
        Goal g;
        if (hop != null) {
            g = Goal.at("coinStep", c.id, hop[0], hop[1] - w.marioHeight() / 2f);
            g.tolX = 6;
            g.tolY = 8;
            g.reachBonus = 30;
        } else {
            g = Goal.at("coin", c.id, c.x, c.y);
            g.tolX = 11;
            g.tolY = 13;
            g.reachBonus = 40;
        }
        bb.put(Keys.GOAL, g);
        return Status.SUCCESS;
    }
}
