package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ring.DecisionBar;
import dev.gameplat.common.client.ui.TableHud;

/** 居中的手牌、动作位和金额栏共用一条中线。单位均为 GUI 坐标。 */
record HoldemLayout(int width, int height, int inset, boolean expanded) {
    HoldemLayout(int width, int height) {
        this(width, height, 0, true);
    }

    // 决策界面已隐藏快捷栏，生存模式仍给状态条让位。查看、管理和回房时快捷栏可见。
    static HoldemLayout screen(int width, int height, int hudHeight, boolean timed) {
        int space = DecisionBar.hudInset(height, hudHeight);
        // 矮窗口优先容纳金额编辑器和顶部公牌，原版快捷栏只在有计时决定时隐藏。
        if (timed) space = Math.min(Math.max(0, height - 264), Math.min(hudHeight, space));
        return new HoldemLayout(width, height, space, true);
    }

    int bottom() { return height - inset; }
    int returnY() { return bottom() - 34; }

    static final int HEADER_HEIGHT = 22;
    static final int CAPTION_HEIGHT = 20;
    static final int CARDS_TOP = HEADER_HEIGHT + 2;
    // 牌影 2、净空 3、边框 3，左右也留出内距。
    static final int BOARD_PAD = 8;
    static final int BOARD_TEXT_HEIGHT = TableHud.TOP + CARDS_TOP + BOARD_PAD + CAPTION_HEIGHT;

    static int boardHeight(int count, int cardWidth) {
        return count == 0 ? HEADER_HEIGHT : CARDS_TOP + 3 * cardWidth / 2 + BOARD_PAD;
    }

    static final int ACTION_WIDTH = 78;
    private static final int ACTION_STEP = ACTION_WIDTH + 4;

    int cardWidth(boolean expanded) {
        int growth = TableHud.growth(width, height);
        return expanded ? 32 + 2 * growth : 24 + 2 * (growth / 2);
    }

    int handY() {
        return bottom() - DecisionBar.CLEARANCE - 3 * cardWidth(expanded) / 2;
    }

    int actionY() { return handY() - 40; }
    // 保留动作次序，仅给可见按钮分配位置。跟注或过牌始终存在。
    int actionX(int slot, HoldemInput.Slots slots) {
        int first = slots.left() == null ? 1 : 0;
        int last = slots.right() == null ? 1 : 2;
        return width / 2 + (2 * slot - first - last) * ACTION_STEP / 2 - ACTION_WIDTH / 2;
    }

    int editorSpan() { return Math.min(312, width - 8); }
    int editorLeft() { return (width - editorSpan()) / 2; }
    int editorTop() { return actionY() - 72; }

    // 常用窗口预留金额栏，避免编辑时圆环跳动。矮窗口仅在编辑时收小。
    int ringLimit(int handTop, boolean editing) {
        int limit = Math.min(handTop, actionY()) - 4;
        if ((editing || editorTop() >= 160) && editorLeft() < width * .35f) {
            limit = Math.min(limit, editorTop() - 4);
        }
        return limit;
    }

    int boardWidth(int ringRight) {
        return Math.min(280, width - ringRight - 108);
    }

    int boardLeft(int ringRight) {
        int span = boardWidth(ringRight);
        return Math.max(ringRight + 3, Math.min((width - span) / 2, width - 104 - span));
    }

    int boardCard(int span) {
        // 非决策时没有金额栏，矮窗口仍为牌和结算留出空间。
        int limit = Math.max(72, editorTop());
        int fit = Math.min((span - 8 - 2 * BOARD_PAD) / 5, (limit - BOARD_TEXT_HEIGHT - 1) * 2 / 3);
        return Math.min(TableHud.cardWidth(width, height), fit / 2 * 2);
    }
}
