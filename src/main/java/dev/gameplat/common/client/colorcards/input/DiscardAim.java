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
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** 指向公开弃牌堆的顶面，使用玩家眼睛所在的世界坐标。 */
public final class DiscardAim {
    private DiscardAim() {}

    public static Optional<Vec3> target(Minecraft mc, ColorCardsSnapshot snapshot) {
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
}
