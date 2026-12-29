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

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.CENTER;

/** 只在带女仆模组的 T5-C 混合场加载，登记实体和实椅的对应关系。 */
final class FullTableMaids {
    static Map<UUID, Integer> seat(TableBlockEntity table, ServerPlayer owner) {
        var level = owner.serverLevel();
        var chairs = TableSeats.at(level, CENTER);
        var task = TaskManager.findTask(ResourceLocation.tryBuild(GamePlat.MOD_ID, "tabletop")).orElseThrow();
        var seated = new HashMap<UUID, Integer>();
        for (int index = 4; index <= 5; index++) {
            var chair = chairs.get(index);
            var pos = chair.chair();
            var maid = new EntityMaid(level);
            maid.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 0, 0);
            maid.setOwnerUUID(owner.getUUID());
            maid.setTame(true);
            maid.setHomeModeEnable(false);
            maid.setCustomName(Component.literal("女仆" + (index - 3)));
            check(level.addFreshEntity(maid), "spawn maid");
            maid.setTask(task);
            var mount = SeatRegistry.MAID_SEAT.get().create(level);
            check(chair.index() == index && mount != null && mount.seatMaid(maid, table, chair), "maid " + index);
            seated.put(maid.getUUID(), index);
        }
        check(table.room().maids().equals(seated.keySet()) && table.room().host().isEmpty(), "waiting maids");
        return Map.copyOf(seated);
    }
}
