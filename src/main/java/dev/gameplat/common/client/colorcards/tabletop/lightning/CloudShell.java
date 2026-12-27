package dev.gameplat.common.client.colorcards.tabletop.lightning;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormMesh.mix;

/** 局部空间内的体素外壳。只烘焙相邻云柱之间露出的台阶，淡入和消散时没有重叠的内部面。 */
final class CloudShell {
    private static final int LAYERS = 18;
    private final Face[] faces;

    private record Column(int bottom, int top, double light, double phase, double scatter) {}

    private record Face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int overcast, int charged, double cos, double sin, double scatter,
                        boolean upper) {}

    private CloudShell(int n) {
        var columns = new Column[n + 2][n + 2];
        for (int x = 1; x <= n; x++) {
            for (int z = 1; z <= n; z++) {
                columns[x][z] = profile((2.0 * x - 1) / n - 1, (2.0 * z - 1) / n - 1);
            }
        }
        var shell = new ArrayList<Face>();
        for (int x = 1; x <= n; x++) {
            for (int z = 1; z <= n; z++) {
                var cell = columns[x][z];
                if (cell == null) continue;
                double left = (x - 1.0) / n - .5, right = (double) x / n - .5;
                double front = (z - 1.0) / n - .5, back = (double) z / n - .5;
                double low = cell.bottom / (double) LAYERS, high = cell.top / (double) LAYERS;
                plate(shell, cell, left, right, front, back, low, false);
                plate(shell, cell, left, right, front, back, high, true);
                wall(shell, cell, columns[x - 1][z], left, front, left, back, .05);
                wall(shell, cell, columns[x + 1][z], right, back, right, front, .16);
                wall(shell, cell, columns[x][z - 1], right, front, left, front, .09);
                wall(shell, cell, columns[x][z + 1], left, back, right, back, .21);
            }
        }
        faces = shell.toArray(Face[]::new);
    }

    static CloudShell forDistance(boolean detailed) {
        return detailed ? NEAR : FAR;
    }

    /** 相互重叠的积云瓣。每个瓣由局部半径和云顶高度控制，交界处天然形成阴影。 */
    private record Billow(double x, double z, double radius, double height) {
        double dome(double u, double v) {
            double r = ((u - x) * (u - x) + (v - z) * (v - z)) / (radius * radius);
            return height * Math.sqrt(Math.max(0, 1 - r));
        }
    }

    private static final Billow[] BILLOWS = {
            new Billow(-.17, .09, .63, 1), new Billow(.31, -.16, .47, .73),
            new Billow(.21, .55, .38, .53), new Billow(-.48, .48, .36, .65),
            new Billow(-.63, -.16, .37, .42), new Billow(-.29, -.49, .41, .56),
            new Billow(.07, -.70, .30, .37), new Billow(.55, -.49, .33, .34),
            new Billow(.68, .09, .33, .52), new Billow(-.07, .76, .25, .29)
    };

    private static final CloudShell NEAR = new CloudShell(25);
    private static final CloudShell FAR = new CloudShell(11);

    private static Column profile(double x, double z) {
        double high = 0;
        for (var lobe : BILLOWS) high = Math.max(high, lobe.dome(x, z));
        double noise = .52 * Math.sin(15 * x + 8 * z) + .30 * Math.cos(23 * z - 12 * x)
                + .18 * Math.cos(45 * x + 21 * z);
        if (high == 0 || high + .12 * noise < .045) return null;
        double r = Math.hypot(x, z);
        // 云瓣越靠外越薄，收起原来像直墙一样的侧面。云腹保持较平，给名字留出空间。
        double floor = .29 * r + .065 * noise + .043 * Math.sin(10 * x - 5 * z) + .18 * (1 - high);
        int bottom = Math.max(0, Math.min(8, (int) Math.round(floor * LAYERS)));
        int top = Math.min(LAYERS, Math.max(9, 7 + (int) Math.round(10.5 * high + noise)));
        double light = .035 + .17 * r + .075 * noise + .15 * high - .085 * x;
        double scatter = Math.exp(-4.8 * r * r) * (.84 - .16 * noise);
        return new Column(bottom, top, light, 4.5 * x + 6 * z + .58 * noise, scatter);
    }

    private static void plate(List<Face> out, Column c, double x, double u, double z, double v,
                              double y, boolean upper) {
        add(out, c, new Vec3(x, y, z), new Vec3(u, y, z), new Vec3(u, y, v), new Vec3(x, y, v),
                c.light + (upper ? .49 : -.02), upper);
    }

    private static void wall(List<Face> out, Column c, Column next,
                             double x, double z, double u, double v, double shade) {
        // 外壁在中层换色；内侧仅保留露出的上沿和下沿。三个高度带均不重复绘制。
        int lower = next == null ? LAYERS / 2 : next.bottom;
        int upper = next == null ? LAYERS / 2 : next.top;
        if (c.bottom < lower) {
            strip(out, c, x, z, u, v, c.bottom, lower, c.light + shade, false);
        }
        if (c.top > upper) {
            strip(out, c, x, z, u, v, upper, c.top, c.light + shade + .21, true);
        }
    }

    private static void strip(List<Face> out, Column c, double x, double z, double u, double v,
                              int low, int high, double tint, boolean upper) {
        double y = low / (double) LAYERS, h = high / (double) LAYERS;
        add(out, c, new Vec3(x, y, z), new Vec3(u, y, v), new Vec3(u, h, v), new Vec3(x, h, z), tint, upper);
    }

    private static void add(List<Face> out, Column c, Vec3 a, Vec3 b, Vec3 d, Vec3 e, double light, boolean upper) {
        double tint = Math.max(0, Math.min(1, upper ? light : light * .75));
        int overcast = mix(0x354357, 0xE6EDF2, tint);
        int charged = mix(0x0C1322, 0xCED4E1, tint * tint * .72 + .27 * tint);
        out.add(new Face(a, b, d, e, overcast, charged, Math.cos(c.phase), Math.sin(c.phase), c.scatter, upper));
    }

    void draw(StormMesh mesh, double level, double wave, double energy, double opacity) {
        // 同一层的光线沿风向缓移。内闪由云心向四周衰减，避免整团变白。
        double x = Math.cos(wave), y = Math.sin(wave);
        for (var face : faces) {
            double motion = .5 + .5 * (face.cos * x + face.sin * y);
            double glow = .057 * motion + (face.upper ? .22 : 1) * face.scatter * energy;
            int body = mix(face.overcast, face.charged, level);
            mesh.face(face.a, face.b, face.c, face.d, mix(body, 0xF2F6FF, Math.min(.96, glow)), opacity);
        }
    }
}
