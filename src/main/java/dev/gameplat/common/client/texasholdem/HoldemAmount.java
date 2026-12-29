package dev.gameplat.common.client.texasholdem;

import dev.gameplat.engine.games.texasholdem.betting.BetOptions;

/** 金额只由滑条、微调和快捷按钮选择，始终保存合法的本轮目标。 */
final class HoldemAmount {
    static final int STEP = 10;

    private final BetOptions options;
    private int target;
    private boolean dragging;

    HoldemAmount(BetOptions options) {
        if (!options.canRaise() || options.minRaiseTo() >= options.allInTo()) {
            throw new IllegalArgumentException("Expected an editable raise range");
        }
        this.options = options;
        pick(options.minRaiseTo());
    }

    int target() { return target; }
    BetOptions.Payment preview() { return options.previewRaiseTo(target); }
    boolean dragging() { return dragging; }
    void endDrag() { dragging = false; }

    void pick(int amount) {
        if (!options.acceptsRaiseTo(amount)) return;
        dragging = false;
        target = amount;
    }

    void step(int direction) {
        pick(Math.max(options.minRaiseTo(), Math.min(options.allInTo(), target + direction * STEP)));
    }

    void slide(double fraction) {
        int span = options.allInTo() - options.minRaiseTo();
        pick(options.minRaiseTo() + (int) Math.round(Math.max(0, Math.min(1, fraction)) * span));
        dragging = true;
    }

    double fraction() {
        return (target - options.minRaiseTo())
                / (double) (options.allInTo() - options.minRaiseTo());
    }
}
