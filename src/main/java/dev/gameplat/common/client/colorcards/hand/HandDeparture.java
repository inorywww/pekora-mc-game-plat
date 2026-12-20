package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout.Slot;
import dev.gameplat.engine.games.colorcards.card.Card;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nullable;

/**
 * 个人出牌确认后的离手抬起淡出控制器。
 * 仅在同上下文（桌、局、席位、窗口尺寸）下由服务端权威快照确认某张可见手牌移除后生成残影，
 * 从该牌上一帧的画面位置向上抬起 {@value #LIFT_DISTANCE} 像素并在 {@value #DURATION_MS} 毫秒内平滑淡出；
 * 拒绝请求或未确认提交绝不触发，且残影仅用于绘制，绝不拦截剩余手牌点击。
 */
public final class HandDeparture {
    public static final long DURATION_MS = 220L;
    public static final int LIFT_DISTANCE = 26;

    public record Ghost(Card card, int x, int y, int width, int height, float alpha) {}

    private record ActiveGhost(Card card, int originX, int originY, int width, int height, long startMillis) {
        boolean expired(long nowMillis) {
            return nowMillis >= startMillis + DURATION_MS;
        }

        ActiveGhost shiftedX(int dx) {
            return new ActiveGhost(card, originX + dx, originY, width, height, startMillis);
        }

        Ghost sample(long nowMillis) {
            double t = progress(nowMillis);
            double eased = smoothstep(t);
            int y = originY - (int) Math.round(LIFT_DISTANCE * eased);
            float alpha = (float) (1.0 - eased);
            return new Ghost(card, originX, y, width, height, alpha);
        }

        private double progress(long nowMillis) {
            if (nowMillis <= startMillis) return 0.0;
            long elapsed = nowMillis - startMillis;
            if (elapsed >= DURATION_MS) return 1.0;
            return (double) elapsed / DURATION_MS;
        }
    }

    @Nullable private HandReorder.Context context;
    private final Map<String, Slot> lastVisibleSlots = new LinkedHashMap<>();
    private final List<ActiveGhost> activeGhosts = new ArrayList<>();

    public void reset() {
        context = null;
        lastVisibleSlots.clear();
        activeGhosts.clear();
    }

    /** 玩家滚轮横向滚动时同步平移上一帧基线与离手残影，保持与手牌条一致。 */
    public void shiftHorizontal(int dx) {
        if (dx == 0) return;
        for (var entry : lastVisibleSlots.entrySet()) {
            Slot s = entry.getValue();
            entry.setValue(new Slot(s.index(), s.card(), s.x() + dx, s.y(), s.width(), s.height(),
                    s.selected(), s.orderNumber(), s.interactive()));
        }
        for (int i = 0; i < activeGhosts.size(); i++) {
            activeGhosts.set(i, activeGhosts.get(i).shiftedX(dx));
        }
    }

    /** 根据当前帧布局检测服务端确认离手的手牌并采样全部仍在淡出的残影。 */
    public List<Ghost> sample(HandReorder.Context nextContext, HandArrival.Frame currentFrame, long nowMillis) {
        Objects.requireNonNull(nextContext, "nextContext");
        Objects.requireNonNull(currentFrame, "currentFrame");

        var slots = currentFrame.layout().slots();
        var visuals = currentFrame.visuals();

        if (!nextContext.equals(context)) {
            context = nextContext;
            activeGhosts.clear();
            recordVisibleSlots(slots, visuals);
            return List.of();
        }

        Set<String> currentIds = new HashSet<>(slots.size());
        for (Slot slot : slots) {
            currentIds.add(slot.card().id());
        }

        for (var entry : lastVisibleSlots.entrySet()) {
            if (!currentIds.contains(entry.getKey())) {
                Slot origin = entry.getValue();
                activeGhosts.add(new ActiveGhost(origin.card(), origin.x(), origin.y(),
                        origin.width(), origin.height(), nowMillis));
            }
        }
        recordVisibleSlots(slots, visuals);

        activeGhosts.removeIf(ghost -> ghost.expired(nowMillis));
        if (activeGhosts.isEmpty()) {
            return List.of();
        }
        List<Ghost> rendered = new ArrayList<>(activeGhosts.size());
        for (ActiveGhost ghost : activeGhosts) {
            Ghost sampled = ghost.sample(nowMillis);
            if (sampled.alpha() > 0.01f) {
                rendered.add(sampled);
            }
        }
        return List.copyOf(rendered);
    }

    public boolean isAnimating(long nowMillis) {
        for (ActiveGhost ghost : activeGhosts) {
            if (!ghost.expired(nowMillis)) return true;
        }
        return false;
    }

    private void recordVisibleSlots(List<Slot> slots, List<HandArrival.Visual> visuals) {
        lastVisibleSlots.clear();
        for (int i = 0; i < slots.size(); i++) {
            if (visuals.get(i).alpha() > 0.01f) {
                Slot slot = slots.get(i);
                lastVisibleSlots.put(slot.card().id(), slot);
            }
        }
    }

    private static double smoothstep(double t) {
        return t * t * (3.0 - 2.0 * t);
    }
}
