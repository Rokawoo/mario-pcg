package agents.behaviorTree.tasks;

import agents.behaviorTree.bt.Action;
import agents.behaviorTree.bt.Blackboard;
import agents.behaviorTree.bt.Status;
import agents.behaviorTree.mario.Goal;
import agents.behaviorTree.mario.Keys;
import agents.behaviorTree.mario.WorldModel;

// aim at the flag, touching it is allowed now
// still grabs coins and kills that are right on the way
public class SetFinishTarget extends Action {

    @Override
    public Status run(Blackboard bb) {
        WorldModel w = Bb.world(bb);
        Goal g = Goal.at("finish", null, w.exitX + 24, w.y);
        g.useY = false;
        g.sticky = true;
        g.allowFinish = true;
        // finishing is a must, a hit that only shrinks big mario is fine
        g.hurtOk = w.mode > 0;
        g.wDist = 1.0;
        g.wVel = 4;
        g.wCoin = 60;
        g.wKill = 40;
        bb.put(Keys.GOAL, g);
        return Status.SUCCESS;
    }
}
