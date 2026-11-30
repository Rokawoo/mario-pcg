package agents.behaviorTree.tasks;

import agents.behaviorTree.bt.Action;
import agents.behaviorTree.bt.Blackboard;
import agents.behaviorTree.bt.Status;
import agents.behaviorTree.mario.Keys;
import agents.behaviorTree.mario.WorldModel;
import engine.helper.MarioActions;

// a fireball comes out on a fresh press of speed
// so flip speed vs last frame, but only if the plan still lives with it
public class ShootFireball extends Action {

    @Override
    public Status run(Blackboard bb) {
        boolean[] act = bb.get(Keys.ACTION);
        if (act == null) {
            return Status.FAILURE;
        }
        WorldModel w = Bb.world(bb);
        int speed = MarioActions.SPEED.getValue();
        boolean[] shot = act.clone();
        shot[speed] = !w.lastAction[speed];
        if (shot[speed] == act[speed]) {
            return Status.SUCCESS;
        }
        if (Bb.planner(bb).variantIsSafe(Bb.model(bb), shot)) {
            bb.put(Keys.ACTION, shot);
            return Status.SUCCESS;
        }
        return Status.FAILURE;
    }
}
