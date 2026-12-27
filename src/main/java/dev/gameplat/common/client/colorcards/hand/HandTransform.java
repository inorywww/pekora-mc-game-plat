package dev.gameplat.common.client.colorcards.hand;

/** 缩放已排好的手牌。等待时让出原版快捷栏和状态条，查看时回到底边。 */
public record HandTransform(float scale, float offsetX, float offsetY) {
    public static HandTransform fit(int width, int height, boolean compact) {
        return fit(width, height, compact, false);
    }

    public static HandTransform fit(int width, int height, boolean compact, boolean extraRow) {
        if (!compact) return new HandTransform(1f, 0f, 0f);
        // 底板自身还留有 7 × 0.8 的空隙。普通血条从底部 39 开始，多一行时再让出 10。
        float lift = Math.min(extraRow ? 46f : 36f, height * .2f);
        return new HandTransform(.8f, width * .1f, height * .2f - lift);
    }

    /** Esc 后状态栏立即出现，缩放的第一帧也得给底条留出空间。 */
    private HandTransform above(int height, int usableBottom) {
        float maxY = usableBottom - height * scale;
        return offsetY <= maxY ? this : new HandTransform(scale, offsetX, maxY);
    }

    /** 反复按放查看键时从当前比例折返，不跳回端点。 */
    public static final class Motion {
        private static final long DURATION_MS = 200;
        private HandTransform start;
        private HandTransform target;
        private long changedAt;

        public HandTransform sample(int width, int height, boolean compact, boolean extraRow, long now) {
            return sample(width, height, compact, extraRow, height, now);
        }

        public HandTransform sample(int width, int height, boolean compact, boolean extraRow, int handBottom, long now) {
            // 保留真实显示的目标坐标，展开时从上帧避让过状态栏的位置出发。
            var next = fit(width, height, compact, extraRow).above(height, handBottom);
            if (target == null) {
                start = target = next;
                changedAt = now;
                return next;
            }
            float progress = Math.min(1f, Math.max(0f, (now - changedAt) / (float) DURATION_MS));
            var current = progress == 1f ? target
                    : new HandTransform(start.scale + (target.scale - start.scale) * progress,
                            start.offsetX + (target.offsetX - start.offsetX) * progress,
                            start.offsetY + (target.offsetY - start.offsetY) * progress);
            current = current.above(height, handBottom);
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
