package agents.behaviorTree.tasks;

import agents.behaviorTree.bt.Action;
import agents.behaviorTree.bt.Blackboard;
import agents.behaviorTree.bt.Status;
import agents.behaviorTree.mario.Goal;
import agents.behaviorTree.mario.Keys;
import agents.behaviorTree.mario.Scout;

// get under a block and bonk it with mario's head
// pick="smash" uses the brick smashing pick instead of the ? block one
public class SetBlockTarget extends Action {
    private boolean smash;

    @Override
    protected void setup() {
        smash = "smash".equals(params.get("pick"));
    }

    @Override
    public Status run(Blackboard bb) {
        Scout.Cand c = smash ? Bb.scout(bb).smash : Bb.scout(bb).block;
        if (c == null) {
            return Status.FAILURE;
        }
        Goal g = Goal.at(smash ? "smash" : "block", c.id, c.x, c.y);
        g.bumpX = c.tx;
        g.bumpY = c.ty;
        g.reachBonus = 120 * c.value;
        bb.put(Keys.GOAL, g);
        return Status.SUCCESS;
    }
}
