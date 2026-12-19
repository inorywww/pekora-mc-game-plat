package dev.gameplat.common.game.colorcards;

import dev.gameplat.common.game.colorcards.network.TabletopUpdate;
import dev.gameplat.common.game.colorcards.network.TabletopUpdate.Key;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** 单个接收者的服务端记录。只收集本刻仍可见的桌子，统一结算离开范围或已消失的桌子。 */
public final class TabletopTracker {
    private static final int VIEW_DISTANCE = 8;
    private final Map<Key, ColorCardsTabletop> previous = new HashMap<>();
    private final Map<Key, ColorCardsTabletop> visible = new HashMap<>();
    private long sequence;

    public static boolean nearby(ResourceLocation playerDimension, Vec3 position,
                                 ResourceLocation tableDimension, BlockPos center) {
        return playerDimension.equals(tableDimension) && center.closerToCenterThan(position, VIEW_DISTANCE);
    }

    public void observe(ResourceLocation dimension, BlockPos center, ColorCardsTabletop view) {
        visible.put(new Key(dimension, center, view.tableId(), view.roundId()), view);
    }

    public void flush(Consumer<TabletopUpdate> send) {
        // 同一刻换局或重放桌子时，先移除旧身份，再发送新身份。
        previous.keySet().removeIf(key -> {
            if (visible.containsKey(key)) return false;
            send.accept(new TabletopUpdate(++sequence, key, Optional.empty()));
            return true;
        });
        visible.forEach((key, view) -> {
            if (!view.equals(previous.get(key))) {
                send.accept(new TabletopUpdate(++sequence, key, Optional.of(view)));
                previous.put(key, view);
            }
        });
        visible.clear();
    }
}
