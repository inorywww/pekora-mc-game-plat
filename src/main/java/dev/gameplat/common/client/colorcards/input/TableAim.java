package dev.gameplat.common.client.colorcards.input;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** 指向公开弃牌堆的顶面，使用玩家眼睛所在的世界坐标。 */
record TableAim(float yaw, float pitch) {
    static Optional<Vec3> target(Minecraft mc, ColorCardsSnapshot snapshot) {
        var level = mc.level;
        if (level == null || mc.player == null || snapshot.table().isEmpty()
                || !level.dimension().location().equals(snapshot.dimension())
                || !level.getChunkSource().hasChunk(snapshot.center().getX() >> 4, snapshot.center().getZ() >> 4)) return Optional.empty();
        var state = level.getBlockState(snapshot.center());
        if (!(state.getBlock() instanceof TableBlock table) || !ColorCards.GAME.equals(table.game())) {
            return Optional.empty();
        }
        return ClientTabletops.at(snapshot.dimension(), snapshot.center())
                .filter(t -> t.tableId().equals(snapshot.tableId()) && t.roundId().equals(snapshot.roundId()))
                .map(t -> top(snapshot.center(), state.getValue(TableBlock.FACING), t.piles().discardSize()));
    }

    static Vec3 top(BlockPos center, Direction facing, int count) {
        return TabletopLayout.forFacing(facing).discard().anchor().world(center)
                .add(0, PileProfile.of(count).height(), 0);
    }

    Optional<TableAim> towards(Vec3 eye, Vec3 target) {
        Vec3 delta = target.subtract(eye);
        if (delta.lengthSqr() < 1e-10) return Optional.empty();
        double horizontal = delta.horizontalDistance();
        // MC 正南为 0，向下俯视为正。正上、正下保留当前水平朝向。
        float desired = horizontal < 1e-6 ? yaw : (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float down = (float) Math.toDegrees(Math.atan2(-delta.y, horizontal));
        return Optional.of(new TableAim(yaw + Mth.wrapDegrees(desired - yaw), Mth.clamp(down, -90, 90)));
    }
}
