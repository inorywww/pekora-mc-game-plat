package dev.gameplat.common.client.input;

import java.util.Objects;
import java.util.UUID;

/** 仅在当前客户端记住本人主动收起的决策。不会关闭订阅或改变服务端计时。 */
public final class DecisionFold {
    private record Decision(UUID table, UUID round, int seat, Object step) {}

    private Decision current;
    private boolean folded;

    // step 由游戏提供稳定的阶段标识。时钟、授权令牌和其他人的状态都可能在同一决策中变化。
    public void sync(UUID table, UUID round, int seat, Object step) {
        if (seat < 0) throw new IllegalArgumentException("A decision requires a seat");
        var next = new Decision(Objects.requireNonNull(table), Objects.requireNonNull(round), seat,
                Objects.requireNonNull(step));
        if (!next.equals(current)) {
            current = next;
            folded = false;
        }
    }

    public boolean fold() {
        if (current == null || folded) return false;
        folded = true;
        return true;
    }

    public boolean folded() {
        return folded;
    }

    public void restore() {
        folded = false;
    }

    public void clear() {
        current = null;
        folded = false;
    }
}
