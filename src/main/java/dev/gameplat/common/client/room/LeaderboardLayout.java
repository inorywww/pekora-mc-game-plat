package dev.gameplat.common.client.room;

public record LeaderboardLayout(float scale, int left, int top) {
    public static final int WIDTH = 274;
    public static final int HEIGHT = 216;

    public static LeaderboardLayout fit(int width, int height) {
        // 极小窗口容不下整张榜单时才缩小，返回按钮使用同一缩放逆变换。
        float scale = RoomPanelLayout.fit(width, height, 4).scale();
        if (width < WIDTH || height < HEIGHT) {
            scale = Math.min(Math.max(1, width - 6) / (float) WIDTH, Math.max(1, height - 6) / (float) HEIGHT);
        }
        return new LeaderboardLayout(scale, ((int) (width / scale) - WIDTH) / 2, ((int) (height / scale) - HEIGHT) / 2);
    }

    public boolean onBack(double mouseX, double mouseY) {
        double x = mouseX / scale - left, y = mouseY / scale - top;
        return x >= WIDTH - 65 && x < WIDTH - 7 && y >= 5 && y < 22;
    }
}
