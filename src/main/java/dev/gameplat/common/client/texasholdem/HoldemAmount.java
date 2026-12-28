package dev.gameplat.common.client.texasholdem;

import dev.gameplat.engine.games.texasholdem.betting.BetOptions;

import java.util.Optional;

/** 只编辑本轮目标。允许暂时留空或超出范围，非法输入绝不能回退成上一个可提交的值。 */
final class HoldemAmount {
    private final BetOptions options;
    private String value;
    private boolean focused;
    private boolean selected;
    private boolean dragging;

    HoldemAmount(BetOptions options) {
        if (!options.canRaise() || options.minRaiseTo() >= options.allInTo()) {
            throw new IllegalArgumentException("Expected an editable raise range");
        }
        this.options = options;
        pick(options.minRaiseTo());
    }

    String value() { return value; }
    boolean focused() { return focused; }
    boolean selected() { return selected; }
    boolean dragging() { return dragging; }

    int target() {
        return value.isEmpty() || value.equals("?") ? -1 : Integer.parseInt(value);
    }

    Optional<BetOptions.Payment> preview() {
        int target = target();
        return options.acceptsRaiseTo(target) ? Optional.of(options.previewRaiseTo(target)) : Optional.empty();
    }

    void blur() {
        focused = selected = dragging = false;
    }

    void focus() {
        dragging = false;
        focused = selected = true;
    }

    void replace(String raw) {
        if (!focused) return;
        // 长串不能截掉高位或低位后变成另一笔有效下注。
        value = raw.length() <= 6 && raw.chars().allMatch(c -> c >= '0' && c <= '9') ? raw : "?";
        selected = false;
    }

    void digit(int digit) {
        if (digit >= 0 && digit <= 9) replace((selected ? "" : value) + digit);
    }

    void erase() {
        replace(selected || value.isEmpty() ? "" : value.substring(0, value.length() - 1));
    }

    void pick(int amount) {
        if (!options.acceptsRaiseTo(amount)) return;
        blur();
        value = Integer.toString(amount);
    }

    void slide(double fraction) {
        int span = options.allInTo() - options.minRaiseTo();
        pick(options.minRaiseTo() + (int) Math.round(Math.max(0, Math.min(1, fraction)) * span));
        dragging = true;
    }

    double fraction() {
        return preview().isEmpty() ? 0 : (target() - options.minRaiseTo())
                / (double) (options.allInTo() - options.minRaiseTo());
    }
}
