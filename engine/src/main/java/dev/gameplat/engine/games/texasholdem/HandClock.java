package dev.gameplat.engine.games.texasholdem;

/** 发牌和翻牌展示由服务端显式放行。暂停期间冻结剩余时间，展示也不能提前开启决定。 */
final class HandClock {
    static final long DECISION_MS = TexasHoldem.DECISION_MILLIS;

    private boolean paused;
    private boolean showing;
    private long started;
    private long budget;

    void waitForDeal() {
        showing = true;
        budget = 0;
    }

    boolean showing() {
        return showing;
    }

    void restore(HoldemSnapshot.Phase phase, long remaining, HandResult result) {
        long limit = switch (phase) {
            case DECISION -> DECISION_MS;
            case RESULT -> result.displayMillis();
            default -> 0;
        };
        if (remaining < 0 || remaining > limit) throw new IllegalArgumentException("Invalid remaining time");
        showing = phase == HoldemSnapshot.Phase.DEAL;
        budget = remaining;
        paused = true;
    }

    void startDecision(long now) {
        start(now, DECISION_MS);
    }

    void startResult(long now, HandResult result) {
        start(now, result.displayMillis());
    }

    private void start(long now, long duration) {
        showing = false;
        started = now;
        budget = duration;
    }

    long remaining(long now) {
        if (paused || showing) return budget;
        long elapsed = Math.max(0, now - started);
        return Math.max(0, budget - elapsed);
    }

    boolean paused() {
        return paused;
    }

    void pause(long now) {
        if (paused) return;
        budget = remaining(now);
        paused = true;
    }

    void resume(long now) {
        if (!paused) return;
        started = now;
        paused = false;
    }
}
