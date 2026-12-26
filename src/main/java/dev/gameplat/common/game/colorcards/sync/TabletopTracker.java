package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** 单个接收者的服务端记录。只收集本刻仍可见的桌子，统一结算离开范围或已消失的桌子。 */
public final class TabletopTracker {
    private static final int VIEW_DISTANCE = 8;
    private final Map<Key, ColorCardsTabletop> previous = new HashMap<>();
    private record Frame(ColorCardsTabletop view, List<PublicAction> actions, boolean opening) {}
    private final Map<Key, Frame> visible = new HashMap<>();
    private long sequence;

    public static boolean nearby(ResourceLocation playerDimension, Vec3 position,
                                 ResourceLocation tableDimension, BlockPos center) {
        return playerDimension.equals(tableDimension) && center.closerToCenterThan(position, VIEW_DISTANCE);
    }

    public void observe(ResourceLocation dimension, BlockPos center, ColorCardsTabletop view) {
        observe(dimension, center, view, List.of(), false);
    }

    void observe(ResourceLocation dimension, BlockPos center, ColorCardsTabletop view,
                 List<PublicAction> actions, boolean opening) {
        var key = new Key(dimension, center, view.tableId(), view.roundId());
        // 新连接、重新进入范围、换桌或换局没有对应的前一帧，直接对齐当前状态。
        boolean known = previous.containsKey(key);
        visible.put(key, new Frame(view, known ? actions : List.of(), !known && opening));
    }

    public void flush(Consumer<TabletopUpdate> send) {
        // 同一刻换局或重放桌子时，先移除旧身份，再发送新身份。
        previous.keySet().removeIf(key -> {
            if (visible.containsKey(key)) return false;
            send.accept(new TabletopUpdate(++sequence, key, Optional.empty()));
            return true;
        });
        visible.forEach((key, frame) -> {
            var view = frame.view();
            if (!frame.actions().isEmpty() || !view.sameSyncState(previous.get(key))) {
                send.accept(new TabletopUpdate(++sequence, key, Optional.of(view), frame.actions(), frame.opening()));
                previous.put(key, view);
            }
        });
        visible.clear();
    }
}
