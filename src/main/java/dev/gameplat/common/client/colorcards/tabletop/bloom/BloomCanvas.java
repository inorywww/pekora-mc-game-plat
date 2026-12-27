package dev.gameplat.common.client.colorcards.tabletop.bloom;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.world.phys.Vec3;

/** 公开选色动作的绘制约定。原点在桌布中心，Y 向上，角度以弧度计。无实体或独立粒子时钟。 */
public interface BloomCanvas {
    enum Icon {
        FIRE(0), SUN(1), DROP(2), FLOWER(3);

        private final int row;

        Icon(int row) { this.row = row; }

        public int row() { return row; }
    }

    void glow(Vec3 at, double radius, int argb);
    void ring(Vec3 at, double radius, double width, int argb);
    void spark(Vec3 at, double size, int argb);
    void leaf(Vec3 at, double angle, double size, int argb);
    void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int start, int end);
    void icon(Icon icon, Vec3 at, double angle, double tilt, double size, float phase);
    void wheat(Vec3 root, double angle, double bend, double height);

    default void paint(CardColor color, float progress, double top) {
        switch (color) {
            case RED -> FlameBurst.draw(this, progress, top);
            case YELLOW -> Harvest.draw(this, progress, top);
            case BLUE -> Splash.draw(this, progress, top);
            case GREEN -> Sprouts.draw(this, progress, top);
            case NONE -> { }
        }
    }

    double TURN = Math.PI * 2;

    static Vec3 polar(double r, double y, double a) {
        return new Vec3(Math.cos(a) * r, y, Math.sin(a) * r);
    }

    static double ramp(double start, double end, double t) {
        return Math.max(0, Math.min(1, (t - start) / (end - start)));
    }

    static double ease(double start, double end, double t) {
        double u = ramp(start, end, t);
        return u * u * (3 - 2 * u);
    }
}
