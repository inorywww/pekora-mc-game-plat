package dev.gameplat.common.client.colorcards.hand;

/** 仅缩放已经排好的手牌，以屏幕底边中点为锚，避免重新分页或让页点移出屏幕。 */
public record HandTransform(float scale, float offsetX, float offsetY) {
    static HandTransform at(int width, int height, float scale) {
        return new HandTransform(scale, width * .5f * (1 - scale), height * (1 - scale));
    }

    public static HandTransform fit(int width, int height, boolean compact) {
        return at(width, height, compact ? .8f : 1f);
    }

    /** 反复按放查看键时从当前比例折返，不跳回端点。 */
    public static final class Motion {
        private static final long DURATION_MS = 200;
        private HandTransform start;
        private HandTransform target;
        private long changedAt;

        public HandTransform sample(int width, int height, boolean compact, long now) {
            var next = fit(width, height, compact);
            if (target == null) {
                start = target = next;
                changedAt = now;
                return next;
            }
            float progress = Math.min(1f, Math.max(0f, (now - changedAt) / (float) DURATION_MS));
            var current = progress == 1f ? target
                    : at(width, height, start.scale + (target.scale - start.scale) * progress);
            if (!next.equals(target)) {
                start = current;
                target = next;
                changedAt = now;
            }
            return current;
        }

        public void reset() {
            start = target = null;
        }
    }

    public double localX(double x) { return (x - offsetX) / scale; }
    public double localY(double y) { return (y - offsetY) / scale; }
}
