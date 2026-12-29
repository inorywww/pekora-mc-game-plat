package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ring.DecisionBar;
import dev.gameplat.common.client.ui.TableHud;

/** 私有操作区按当前状态排布，公共区始终按同一窗口下的决策状态预留空间。 */
record HoldemLayout(int width, int height, int hudHeight, boolean expanded, boolean timed) {
    HoldemLayout(int width, int height) {
        this(width, height, 0, true, true);
    }

    static HoldemLayout waiting(int width, int height, int hudHeight) {
        return new HoldemLayout(width, height, hudHeight, false, false);
    }

    static HoldemLayout screen(int width, int height, int hudHeight, boolean timed) {
        return new HoldemLayout(width, height, hudHeight, true, timed);
    }

    // 决策时隐藏快捷栏，仍为生存状态条留位。矮窗口优先容纳金额栏和公共牌。
    private int decisionInset() {
        return Math.min(Math.max(0, height - 264), Math.min(hudHeight, height / 3));
    }

    int bottom() {
        return height - (timed ? decisionInset() : DecisionBar.hudInset(height, hudHeight));
    }

    static final int TOOLBAR_Y = 8;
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

    private int handY(int bottom, boolean large) {
        return bottom - DecisionBar.CLEARANCE - 3 * cardWidth(large) / 2;
    }

    int handY() { return handY(bottom(), expanded); }

    private static final int ACTION_OFFSET = 40;
    private static final int EDITOR_OFFSET = ACTION_OFFSET + 72;
    int actionY() { return handY() - ACTION_OFFSET; }
    // 保留动作次序，仅给可见按钮分配位置。跟注或过牌始终存在。
    int actionX(int slot, HoldemInput.Slots slots) {
        int first = slots.left() == null ? 1 : 0;
        int last = slots.right() == null ? 1 : 2;
        return width / 2 + (2 * slot - first - last) * ACTION_STEP / 2 - ACTION_WIDTH / 2;
    }

    // 金额面板与快捷金额说明共用外宽，内容两侧各留 4。
    static final int EDITOR_WIDTH = 248;
    int editorSpan() { return Math.min(EDITOR_WIDTH, width) - 8; }
    int editorLeft() { return (width - editorSpan()) / 2; }
    // 两侧各留 28 给按钮、4 给滑块半宽和间隙。绘制、点击、拖动使用同一段行程。
    int sliderLeft() { return editorLeft() + 32; }
    int sliderSpan() { return editorSpan() - 64; }
    int editorTop() { return handY() - EDITOR_OFFSET; }

    // 等待、按 Alt 查看和本人操作都要给同一个最大金额栏让位，不能从当前底牌反推。
    int reservedEditorTop() { return handY(height - decisionInset(), true) - EDITOR_OFFSET; }

    // 两侧对称保留右上工具和记录所需的宽度。先固定中轴，再让轮盘适应左栏。
    int boardWidth() { return Math.min(280, width - 2 * 104); }
    int boardLeft() { return (width - boardWidth()) / 2; }
    int boardRight() { return boardLeft() + boardWidth(); }
    int captionWidth() { return Math.min(184, boardWidth()); }

    int ringLimit() {
        // 宽窗允许轮盘留在金额栏左侧，窄窗则止于金额栏上方。
        int room = Math.min(boardLeft() - 4, Math.max(editorLeft() - 8, reservedEditorTop() - 4));
        // 入座默认视角下，左侧席前投入约在屏高 44% 处，给余额标签和筹码数字留出间隔。
        return Math.min(room, height * 42 / 100);
    }

    int boardCard() {
        int fit = Math.min((boardWidth() - 8 - 2 * BOARD_PAD) / 5,
                (reservedEditorTop() - BOARD_TEXT_HEIGHT - 1) * 2 / 3);
        return Math.min(TableHud.cardWidth(width, height), fit / 2 * 2);
    }

    record CardPose(double center, float scale, float flip) {
        private static final float EDGE = .025f;

        static CardPose turn(int center, float flip) {
            float scale = flip <= 0 || flip >= 1 ? 1 : (float) Math.abs(Math.cos(Math.PI * flip));
            return new CardPose(center, Math.max(EDGE, scale), flip);
        }
    }

    CardPose boardPose(HoldemFrame frame, int index, int size) {
        int mid = boardLeft() + boardWidth() / 2;
        int step = size + 2;
        int center = mid + (int) Math.round(frame.boardX(index) * step / .32);
        float flip = frame.flip(index);
        var normal = CardPose.turn(center, flip);
        if (index != 4 || flip < 0 || flip >= .5f) return normal;

        // 四张居中时，从第四张右侧再留一个牌缝，按剩余宽度让河牌侧身入框。
        // 沿用正常翻转的左缘，翻到侧面时自然接回原轨迹，避免逐帧限宽造成先变宽再变窄。
        int startLeft = mid + 2 * step + 1;
        int space = boardRight() - BOARD_PAD - startLeft;
        if (space >= size) return normal;
        float scale = Math.max(CardPose.EDGE, normal.scale() * space / size);
        return new CardPose(center - (normal.scale() - scale) * size / 2, scale, flip);
    }

    int boardBottom() { return TableHud.TOP + boardHeight(5, boardCard()); }
}
