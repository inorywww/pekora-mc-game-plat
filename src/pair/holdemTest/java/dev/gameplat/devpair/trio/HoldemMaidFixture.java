package dev.gameplat.devpair.trio;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskManager;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.registry.SeatRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.UUID;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.CENTER;

/** 仅混合局加载依赖类。先用真实乘坐验证七席上限，再让其中两名同主女仆参加对局。 */
final class HoldemMaidFixture {
    private static EntityMaid first;

    static UUID prepare(TableBlockEntity table, ServerPlayer owner) {
        var level = owner.serverLevel();
        var seats = TableSeats.at(level, CENTER);
        var task = TaskManager.findTask(ResourceLocation.tryBuild(GamePlat.MOD_ID, "tabletop")).orElseThrow();
        var group = new ArrayList<EntityMaid>();
        for (int i = 0; i < 8; i++) {
            var maid = new EntityMaid(level);
            var p = seats.get(i).chair();
            maid.moveTo(p.getX() + .5, p.getY(), p.getZ() + .5, 0, 0);
            maid.setOwnerUUID(owner.getUUID());
            maid.setTame(true);
            maid.setHomeModeEnable(false);
            maid.setCustomName(Component.literal("陪玩" + (i + 1)));
            check(level.addFreshEntity(maid), "spawn maid");
            maid.setTask(task);
            var mount = SeatRegistry.MAID_SEAT.get().create(level);
            check(mount != null && mount.seatMaid(maid, table, seats.get(i)) == (i < 7), "reserve chair " + i);
            group.add(maid);
        }
        check(table.room().maids().size() == 7 && table.room().host().isEmpty(), "seven maids before host");
        first = group.get(0);
        // 预留检查结束后，未参赛的测试实体各自留在镜头外的实地上，避免跟随或挤落高台。
        for (int i = 2; i < group.size(); i++) {
            var maid = group.get(i);
            maid.setTask(TaskManager.getIdleTask());
            maid.stopRiding();
            var spot = CENTER.offset(i - 5, 0, 10);
            level.setBlockAndUpdate(spot.below(), Blocks.OAK_PLANKS.defaultBlockState());
            maid.setNoAi(true);
            maid.teleportTo(spot.getX() + .5, spot.getY(), spot.getZ() + .5);
        }
        return first.getUUID();
    }

    static void leaveWork() {
        first.setTask(TaskManager.getIdleTask());
    }
}
