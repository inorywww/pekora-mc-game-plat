package dev.gameplat.common.client.doudizhu;

/** 一个 Esc 按下沿只关闭一层。窗口重新激活时，忽略用于激活窗口的点击。 */
final class PokerFocus {
    private boolean interrupted;
    private boolean escapeHeld;
    private long blockUntil;

    void interrupt() {
        interrupted = true;
        escapeHeld = false;
    }

    void resume(long now) {
        if (interrupted) blockUntil = now + 150;
        interrupted = false;
    }

    boolean acceptClick(long now) {
        return !interrupted && now >= blockUntil;
    }

    void escapeHeld(boolean held) {
        escapeHeld = held;
    }

    boolean pressEscape() {
        if (interrupted || escapeHeld) return false;
        escapeHeld = true;
        return true;
    }
}
