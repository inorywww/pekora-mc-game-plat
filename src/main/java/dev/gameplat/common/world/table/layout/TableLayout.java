package dev.gameplat.common.world.table.layout;

import dev.gameplat.engine.room.ChairOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** 椅位按顺时针提供。椅号由规则层指定，椅子朝向和距桌心的距离由布局指定。 */
public final class TableLayout {
    public record Slot(BlockPos offset, Direction facing, boolean diagonal) {
        public Slot {
            offset = offset.immutable();
            if (offset.getY() != 0 || facing.getAxis().isVertical()) {
                throw new IllegalArgumentException("Non-horizontal chair");
            }
        }

        private Slot rotate() {
            return new Slot(new BlockPos(-offset.getZ(), 0, offset.getX()), facing.getClockWise(), diagonal);
        }
    }

    private final TableFootprint footprint;
    private final ChairOrder order;
    private final Map<Direction, List<Slot>> positions = new EnumMap<>(Direction.class);

    TableLayout(TableFootprint footprint, ChairOrder order, List<Slot> north) {
        this.footprint = footprint;
        this.order = order;
        if (north.size() != order.size()) throw new IllegalArgumentException("Chair count mismatch");
        var occupied = new HashSet<BlockPos>();
        for (var slot : north) {
            var pos = slot.offset();
            if (!occupied.add(pos) || (Math.abs(pos.getX()) <= footprint.halfWidth()
                    && Math.abs(pos.getZ()) <= footprint.halfDepth())) {
                throw new IllegalArgumentException("Overlapping chair at " + pos);
            }
        }
        var slots = List.copyOf(north);
        var front = Direction.NORTH;
        do {
            positions.put(front, slots);
            front = front.getClockWise();
            if (front != Direction.NORTH) slots = slots.stream().map(Slot::rotate).toList();
        } while (front != Direction.NORTH);
    }

    public TableFootprint footprint() {
        return footprint;
    }

    public ChairOrder order() {
        return order;
    }

    public List<Slot> slots(Direction front) {
        var slots = positions.get(front);
        if (slots == null) throw new IllegalArgumentException("Vertical table front");
        return slots;
    }

    public Slot slot(Direction front, int chair) {
        return slots(front).get(order.rank(chair));
    }
}
