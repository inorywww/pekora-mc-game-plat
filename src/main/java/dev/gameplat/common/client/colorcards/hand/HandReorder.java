package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout.Slot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * 个人手牌平滑重排插值器。
 * 按每张实体牌的唯一标识（{@code card.id()}）在 {@value #DURATION_MS} 毫秒内平滑过渡槽位坐标，
 * 输出与当下画面完全一致的 {@link CardHandLayout}，保证绘制、悬停与点击命中严格对齐。
 * 切换牌桌、局次、席位或窗口尺寸时直接对齐目标，不做跨场景滑行。
 */
public final class HandReorder {
    public static final long DURATION_MS = 180L;

    public record Context(UUID tableId, UUID roundId, int seat, int screenWidth, int screenHeight) {
        public Context {
            Objects.requireNonNull(tableId, "tableId");
            Objects.requireNonNull(roundId, "roundId");
        }
    }

    private record Track(double fromX, double fromY, int toX, int toY, long startMillis) {
        static Track settled(int x, int y, long nowMillis) {
            return new Track(x, y, x, y, nowMillis);
        }

        boolean sameTarget(int x, int y) {
            return toX == x && toY == y;
        }

        boolean moving(long nowMillis) {
            return (fromX != toX || fromY != toY) && nowMillis < startMillis + DURATION_MS;
        }

        double xAt(long nowMillis) {
            if (fromX == toX) return toX;
            double t = smoothstep(progress(nowMillis));
            return fromX + (toX - fromX) * t;
        }

        double yAt(long nowMillis) {
            if (fromY == toY) return toY;
            double t = smoothstep(progress(nowMillis));
            return fromY + (toY - fromY) * t;
        }

        Track shiftedX(int dx) {
            return new Track(fromX + dx, fromY, toX + dx, toY, startMillis);
        }

        private double progress(long nowMillis) {
            if (nowMillis <= startMillis) return 0.0;
            long elapsed = nowMillis - startMillis;
            if (elapsed >= DURATION_MS) return 1.0;
            return (double) elapsed / DURATION_MS;
        }
    }

    @Nullable private Context context;
    private final Map<String, Track> tracks = new LinkedHashMap<>();

    /** 清空全部轨迹；退出个人手牌视图、进入结算或重新打开界面时调用。 */
    public void reset() {
        context = null;
        tracks.clear();
    }

    /** 玩家滚轮横向滚动时同步平移当前轨迹，确保手动滚动即时响应且不打断重排动画。 */
    public void shiftHorizontal(int dx) {
        if (dx == 0 || tracks.isEmpty()) return;
        for (var entry : tracks.entrySet()) {
            entry.setValue(entry.getValue().shiftedX(dx));
        }
    }

    /**
     * 按当前已插值的画面位置自右向左检测悬停牌。
     * 未选中牌的底部命中范围延伸至静止底边（baseY + height），避免悬停上浮 5px 时在底部边缘抖动。
     */
    public Optional<String> hoverHitTest(Context nextContext, CardHandLayout target,
                                         double mouseX, double mouseY, long nowMillis) {
        Objects.requireNonNull(nextContext, "nextContext");
        Objects.requireNonNull(target, "target");
        if (mouseX < target.viewportLeft() || mouseX >= target.viewportRight()) {
            return Optional.empty();
        }
        boolean sameContext = nextContext.equals(context);
        List<Slot> slots = target.slots();
        for (int i = slots.size() - 1; i >= 0; i--) {
            Slot slot = slots.get(i);
            Track existing = sameContext ? tracks.get(slot.card().id()) : null;
            int curX = existing == null ? slot.x() : (int) Math.round(existing.xAt(nowMillis));
            int curY = existing == null ? slot.y() : (int) Math.round(existing.yAt(nowMillis));
            int bottom = slot.selected()
                    ? curY + slot.height()
                    : Math.max(curY + slot.height(), target.baseY() + slot.height());
            if (mouseX >= curX && mouseX < curX + slot.width() && mouseY >= curY && mouseY < bottom) {
                return Optional.of(slot.card().id());
            }
        }
        return Optional.empty();
    }

    /** 根据当前单调时钟采样画面布局；新增牌直接落位，已移除牌立即清理轨迹。 */
    public CardHandLayout sample(Context nextContext, CardHandLayout target, long nowMillis) {
        return sample(nextContext, target, null, nowMillis);
    }

    /**
     * 采样画面布局并将悬停上浮（{@link CardHandLayout#HOVER_LIFT}）纳入同一插值轨道，
     * 保证悬停点击选中时从当前悬停高度平滑继续上浮，取消选中时平滑回落至悬停高度。
     */
    public CardHandLayout sample(Context nextContext, CardHandLayout target,
                                 @Nullable String hoveredCardId, long nowMillis) {
        Objects.requireNonNull(nextContext, "nextContext");
        Objects.requireNonNull(target, "target");

        if (!nextContext.equals(context)) {
            context = nextContext;
            tracks.clear();
            if (target.slots().isEmpty()) {
                return target;
            }
            List<Slot> initial = new ArrayList<>(target.slots().size());
            for (Slot slot : target.slots()) {
                int goalY = targetY(slot, hoveredCardId);
                tracks.put(slot.card().id(), Track.settled(slot.x(), goalY, nowMillis));
                initial.add(goalY == slot.y() ? slot : new Slot(slot.index(), slot.card(),
                        slot.x(), goalY, slot.width(), slot.height(),
                        slot.selected(), slot.orderNumber(), slot.interactive()));
            }
            return new CardHandLayout(target.viewportLeft(), target.viewportRight(), target.baseY(),
                    target.scrollOffset(), target.maxScroll(), initial);
        }

        if (target.slots().isEmpty()) {
            tracks.clear();
            return target;
        }

        Map<String, Track> updated = new LinkedHashMap<>(target.slots().size());
        List<Slot> displayed = new ArrayList<>(target.slots().size());
        for (Slot slot : target.slots()) {
            String cardId = slot.card().id();
            int goalY = targetY(slot, hoveredCardId);
            Track existing = tracks.get(cardId);
            Track active;
            if (existing == null) {
                active = Track.settled(slot.x(), goalY, nowMillis);
            } else if (existing.sameTarget(slot.x(), goalY)) {
                active = existing.moving(nowMillis)
                        ? existing
                        : Track.settled(slot.x(), goalY, nowMillis);
            } else {
                // 目标变更（含悬停↔选中）时从当前显示坐标无缝起跳，避免掉回底部或跳变。
                active = new Track(existing.xAt(nowMillis), existing.yAt(nowMillis),
                        slot.x(), goalY, nowMillis);
            }
            updated.put(cardId, active);
            int displayX = (int) Math.round(active.xAt(nowMillis));
            int displayY = (int) Math.round(active.yAt(nowMillis));
            displayed.add(new Slot(slot.index(), slot.card(), displayX, displayY,
                    slot.width(), slot.height(), slot.selected(), slot.orderNumber(), slot.interactive()));
        }

        tracks.clear();
        tracks.putAll(updated);
        return new CardHandLayout(target.viewportLeft(), target.viewportRight(), target.baseY(),
                target.scrollOffset(), target.maxScroll(), displayed);
    }

    private static int targetY(Slot slot, @Nullable String hoveredCardId) {
        boolean hoverLift = !slot.selected() && slot.interactive() && slot.card().id().equals(hoveredCardId);
        return hoverLift ? slot.y() - CardHandLayout.HOVER_LIFT : slot.y();
    }

    public boolean isAnimating(long nowMillis) {
        for (Track track : tracks.values()) {
            if (track.moving(nowMillis)) return true;
        }
        return false;
    }

    private static double smoothstep(double t) {
        return t * t * (3.0 - 2.0 * t);
    }
}
