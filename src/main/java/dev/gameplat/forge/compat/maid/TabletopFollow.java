package dev.gameplat.forge.compat.maid;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidFollowOwnerTask;
import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidFollowOwnerVehicleTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import dev.gameplat.common.world.maid.MaidWork;
import dev.gameplat.common.world.seat.SeatEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.schedule.Activity;

import java.util.ArrayList;

/** 寻座时主人可能在另一桌。仅此工作暂缓跟随和载具联动，保留原跟随距离及溺水自救。 */
record TabletopFollow(BehaviorControl<? super EntityMaid> original) implements BehaviorControl<EntityMaid> {
    static void install(Brain<EntityMaid> brain) {
        // TLM 先注册核心行为，再创建工作行为。通过 Forge 的副本只替换两项，保持原优先级和顺序。
        var builder = brain.createBuilder();
        boolean changed = false;
        for (var activities : builder.getAvailableBehaviorsByPriority().values()) {
            var core = activities.get(Activity.CORE);
            if (core == null) continue;
            var ordered = new ArrayList<>(core);
            for (int i = 0; i < ordered.size(); i++) {
                var task = ordered.get(i);
                if (task instanceof MaidFollowOwnerTask || task instanceof MaidFollowOwnerVehicleTask) {
                    ordered.set(i, new TabletopFollow(task));
                    changed = true;
                }
            }
            core.clear();
            core.addAll(ordered);
        }
        if (!changed) return;
        // copyFromBuilder 追加内容。保留原脑里的活动条件和清理规则，避免重复写入只读集合。
        builder.getActivityRequirements().clear();
        builder.getActivityMemoriesToEraseWhenStopped().clear();
        brain.removeAllBehaviors();
        brain.copyFromBuilder(builder);
    }

    @Override
    public boolean tryStart(ServerLevel level, EntityMaid maid, long tick) {
        if (maid.getVehicle() instanceof SeatEntity) return false;
        if (MaidWork.seekingSeat(maid) && !maid.getSwimManager().isGoingToBreath()) return false;
        return original.tryStart(level, maid, tick);
    }

    @Override public Behavior.Status getStatus() { return original.getStatus(); }
    @Override public void tickOrStop(ServerLevel level, EntityMaid maid, long tick) { original.tickOrStop(level, maid, tick); }
    @Override public void doStop(ServerLevel level, EntityMaid maid, long tick) { original.doStop(level, maid, tick); }
    @Override public String debugString() { return original.debugString(); }
}
