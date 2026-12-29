package dev.gameplat.common.client.texasholdem.guide;

/** 以准备房缩放后的 GUI 单位布局，点击也按同一比例映射。小窗覆盖席位时始终让出准备按钮。 */
public record GuideLayout(int left, int top, float scale) {
    public static final int WIDTH = 428;
    public static final int HEIGHT = 300;

    public static GuideLayout fit(int width, int height, int roomLeft, int buttonTop) {
        boolean overlay = roomLeft < 300;
        int space = overlay ? width : roomLeft;
        int limit = overlay ? buttonTop - 3 : height - 30;
        float scale = Math.min(1, Math.min((space - 16f) / WIDTH, (limit - 8f) / HEIGHT));
        return new GuideLayout(Math.round((space - WIDTH * scale) / 2),
                Math.round((limit - HEIGHT * scale) / 2), scale);
    }

    public enum Target { NONE, PANEL, BACK, NEXT, CLOSE }

    public Target target(int page, double px, double py) {
        if (page == 0) return Target.NONE;
        double x = (px - left) / scale, y = (py - top) / scale;
        if (x < 0 || x >= WIDTH || y < 0 || y >= HEIGHT) return Target.NONE;
        if (page < 5 && x >= 344 && x < 412 && y >= 9 && y < 29) return Target.CLOSE;
        if (y >= 271 && y < 291) {
            if (page == 5) {
                if (x >= 159 && x < 269) return Target.CLOSE;
            } else {
                if (x >= 16 && x < 108) return Target.BACK;
                if (x >= 320 && x < 412) return Target.NEXT;
            }
        }
        return Target.PANEL;
    }
}
