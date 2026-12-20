package dev.gameplat.common.client.colorcards.tabletop.layout;

/** 顶牌计入总张数。前四张保留单牌厚度，之后压缩高度，侧面最多画十条色带。 */
public record PileProfile(float height, int bands) {
    private static final float CARD_DEPTH = 0.012f;
    private static final float MAX_HEIGHT = 0.20f;
    private static final int MAX_BANDS = 10;

    public static PileProfile of(int count) {
        if (count < 0) throw new IllegalArgumentException("Negative pile size");
        float height = Math.min(count, 4) * CARD_DEPTH + Math.max(0, count - 4) * 0.00125f;
        return new PileProfile(Math.min(height, MAX_HEIGHT), Math.min(count, MAX_BANDS));
    }
}
