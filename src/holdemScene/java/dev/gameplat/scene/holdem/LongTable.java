package dev.gameplat.scene.holdem;

/** 原型基准朝向。+X 向东，+Z 向南，原点在桌心正下方的地板顶面。 */
final class LongTable {
    static final double TOP = 1.0;
    record Point(double x, double z) {
        Point turn(int quarters) {
            return switch (Math.floorMod(quarters, 4)) {
                case 0 -> this;
                case 1 -> new Point(-z, x);
                case 2 -> new Point(-x, -z);
                default -> new Point(z, -x);
            };
        }

        float yaw() {
            return (float) Math.toDegrees(Math.atan2(x, -z));
        }
    }
    private static final Point[] CHAIRS = {new Point(-2,-2), new Point(0,-2), new Point(2,-2),
            new Point(3,0), new Point(2,2), new Point(0,2), new Point(-2,2), new Point(-3,0)};

    static Point chair(int i) { return CHAIRS[i]; }

    static Point hand(int i) {
        var p = chair(i);
        return new Point(p.x == 0 ? 0 : Math.copySign(p.z == 0 ? 1.96 : 1.26, p.x),
                p.z == 0 ? 0 : Math.copySign(p.x == 0 ? 1.06 : .76, p.z));
    }

    // 右侧留余额，左侧庄牌，推注沿各自的独立通道向内。斜席以实际椅位决定旋转。
    static Point local(int chair, double right, double inward) {
        var at = LongTable.hand(chair);
        var eye = LongTable.chair(chair);
        double len = Math.hypot(eye.x(), eye.z());
        return new Point(at.x() + (right * eye.z() - inward * eye.x()) / len,
                at.z() - (right * eye.x() + inward * eye.z()) / len);
    }

    static Point board(int i) { return new Point((i - 2) * .32, 0); }
    static Point pot() { return new Point(0, -.49); }
}
