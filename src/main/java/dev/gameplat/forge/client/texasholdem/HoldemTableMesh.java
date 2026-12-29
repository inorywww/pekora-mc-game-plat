package dev.gameplat.forge.client.texasholdem;

/** 桌心原点在地板上。中央直段与两块半圆在 x = ±1 共边，端盖以右端为正向。 */
final class HoldemTableMesh {
    enum Part { CENTER, END, ITEM }
    record Point(double x, double y, double z) {}
    interface Faces {
        void quad(int rgb, Point a, Point b, Point c, Point d);
    }

    private final Part part;
    private final Faces faces;

    HoldemTableMesh(Part part, Faces faces) {
        this.part = part;
        this.faces = faces;
    }

    // 烘焙时生成一次。各层沿 T1 截面从桌底绕过木边、扶手，最后向内铺毡。
    void build() {
        band(0, .81, 1.39, .81, 0x392222);
        band(1.39, .81, 1.48, .86, 0x67392c);
        band(1.48, .86, 1.48, .94, 0x84452c);
        band(1.48, .94, 1.48, .954, 0xd39a4a);
        band(1.48, .954, 1.50, 1.026, 0x241b21);
        band(1.50, 1.026, 1.47, 1.058, 0x493236);
        band(1.47, 1.058, 1.34, 1.058, 0x654039);
        band(1.34, 1.058, 1.31, 1.035, 0x432a28);
        band(1.31, 1.035, 1.30, 1, 0x2a1d20);
        band(1.30, 1, 1.28, 1, 0xe6b765);
        band(1.28, 1, .85, 1, 0x15584e);
        band(.85, 1, .84, 1, 0x9f9954);
        band(.84, 1, .81, 1, 0x1b6757);
        band(.81, 1, .805, 1, 0x73a579);
        band(.805, 1, 0, 1, 0x1c6a58);
        if (part != Part.CENTER) {
            pedestal(1);
            if (part == Part.ITEM) pedestal(-1);
        }
        if (part != Part.ITEM) weave();
    }

    private void band(double r, double y, double next, double h, int rgb) {
        if (part != Part.END) {
            for (int s = -1; s <= 1; s += 2) {
                faces.quad(rgb, new Point(-s, y, s*r), new Point(s, y, s*r),
                        new Point(s, h, s*next), new Point(-s, h, s*next));
            }
        }
        if (part != Part.CENTER) {
            arc(1, r, y, next, h, rgb);
            if (part == Part.ITEM) arc(-1, r, y, next, h, rgb);
        }
    }

    private void arc(int side, double r, double y, double next, double h, int rgb) {
        for (int i = -8; i < 8; i++) {
            double a = i * Math.PI / 16, b = (i + 1) * Math.PI / 16;
            // 半径收至零时两个顶点重合，形成三角扇。
            faces.quad(rgb, rim(side, a, r, y), rim(side, a, next, h),
                    rim(side, b, next, h), rim(side, b, r, y));
        }
    }

    private static Point rim(int side, double angle, double radius, double y) {
        return new Point(side * (1 + radius * Math.cos(angle)), y, side * radius * Math.sin(angle));
    }

    private void pedestal(int side) {
        double x = side * 1.23;
        cylinder(x, 0, .09, .48, 0x372323, 0x77402c);
        cylinder(x, .09, .16, .34, 0x9e6333, 0xd69f4c);
        cylinder(x, .16, .73, .28, 0x58312a, 0x69382b);
        cylinder(x, .73, .82, .44, 0x3c2420, 0x77402c);
    }

    private void cylinder(double x, double y, double top, double r, int wall, int lid) {
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6, b = (i + 1) * Math.PI / 6;
            var left = new Point(x + r * Math.cos(a), top, r * Math.sin(a));
            var right = new Point(x + r * Math.cos(b), top, r * Math.sin(b));
            faces.quad(wall, new Point(left.x, y, left.z), left, right, new Point(right.x, y, right.z));
            var center = new Point(x, top, 0);
            faces.quad(lid, right, left, center, center);
        }
    }

    private void weave() {
        int first = part == Part.CENTER ? -20 : 20;
        int last = part == Part.CENTER ? 20 : 45;
        for (int i = first; i < last; i++) {
            for (int j = -24; j <= 24; j++) {
                if (Math.floorMod(i * 11 + j * 7 + i * j, 9) > 1) continue;
                double x = i * .05, z = j * .05;
                double r = Math.hypot(Math.max(0, Math.abs(x) - 1), z);
                if (r > 1.26 || Math.abs(r - .826) < .05) continue;
                double y = 1.0006;
                faces.quad(r < .8 ? 0x24715c : 0x1a6054, new Point(x, y, z), new Point(x, y, z + .014),
                        new Point(x + .018, y, z + .014), new Point(x + .018, y, z));
            }
        }
    }
}
