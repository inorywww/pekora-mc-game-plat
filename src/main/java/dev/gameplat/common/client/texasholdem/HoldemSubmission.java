package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.input.ScreenPresses;
import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemUpdate;

/** 当前连接只有一个本人的决定。收起界面、换窗口和整秒计时包都不应把同一次操作解锁。 */
final class HoldemSubmission {
    enum Phase { SENDING, PENDING, DELAYED, REJECTED }
    record Feedback(Phase phase, HoldemRequest request) {}

    private HoldemRequest request;
    private int seat;
    private long decision;
    private long sentAt;
    private long rejectedAt;

    void begin(HoldemState s, HoldemRequest request, long now) {
        this.request = request;
        seat = s.self();
        decision = s.decision().orElseThrow().id();
        sentAt = now;
        rejectedAt = -1;
    }

    private boolean matches(HoldemState s) {
        return request != null && s != null && s.self() == seat && request.token() == s.token()
                && s.decision().isPresent() && s.decision().get().id() == decision
                && request.tableId().equals(s.tableId()) && request.roundId().equals(s.roundId())
                && request.center().equals(s.center()) && request.dimension().equals(s.dimension());
    }

    /** 过期回执也可能带着旧视图，必须在替换本人快照之前过滤。 */
    boolean receive(HoldemUpdate update, long now) {
        if (update.rejected() != 0 && (request == null || rejectedAt >= 0
                || request.sequence() != update.rejected())) return false;
        if (!matches(update.state().orElse(null))) request = null;
        else if (update.rejected() != 0) rejectedAt = now;
        return true;
    }

    boolean pending(HoldemState s) {
        return matches(s) && rejectedAt < 0;
    }

    boolean blocks(HoldemState s, long now) {
        // 即时拒绝后即使刚重建了界面，也要拦住同一次双击。
        return matches(s) && (rejectedAt < 0 || now - sentAt < ScreenPresses.DOUBLE_CLICK_MS);
    }

    Feedback feedback(HoldemState s, long now) {
        if (!matches(s)) return null;
        if (rejectedAt >= 0) return now - rejectedAt < 3000 ? new Feedback(Phase.REJECTED, request) : null;
        long age = now - sentAt;
        return new Feedback(age >= 2000 ? Phase.DELAYED : age >= 500 ? Phase.PENDING : Phase.SENDING, request);
    }
}
