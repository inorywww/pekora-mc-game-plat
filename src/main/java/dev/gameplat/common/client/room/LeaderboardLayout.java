package dev.gameplat.common.client.room;

public record LeaderboardLayout(int scale, int left, int top) {
    public static final int WIDTH = 274;
    public static final int HEIGHT = 216;

    public static LeaderboardLayout fit(int width, int height) {
        int scale = RoomPanelLayout.fit(width, height, 4).scale();
        return new LeaderboardLayout(scale, (width / scale - WIDTH) / 2, (height / scale - HEIGHT) / 2);
    }

    public boolean onBack(double mouseX, double mouseY) {
        double x = mouseX / scale - left, y = mouseY / scale - top;
        return x >= WIDTH - 65 && x < WIDTH - 7 && y >= 5 && y < 22;
    }
}
