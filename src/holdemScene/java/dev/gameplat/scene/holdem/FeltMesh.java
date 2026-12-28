package dev.gameplat.scene.holdem;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

import static dev.gameplat.scene.holdem.LongTable.TOP;

/** T1 临时实体几何。桌缘是两条直边加两段半圆，底座和筹码用分面圆柱。 */
final class FeltMesh {
    private final Matrix4f matrix;
    private final VertexConsumer out;

    FeltMesh(Matrix4f matrix, VertexConsumer out) {
        this.matrix = matrix;
        this.out = out;
    }

    private void vertex(double x, double y, double z, int rgb) {
        out.vertex(matrix, (float) x, (float) y, (float) z).color(0xff000000 | rgb).endVertex();
    }

    void table() {
        for (int side : new int[]{-1, 1}) {
            double x = side * 1.23;
            cylinder(x, 0, 0, .48, .09, 0x372323, 0x77402c);
            cylinder(x, 0, .09, .34, .07, 0x9e6333, 0xd69f4c);
            cylinder(x, 0, .16, .28, .57, 0x58312a, 0x69382b);
            cylinder(x, 0, .73, .44, .10, 0x3c2420, 0x77402c);
        }
        // 各层共边。桌心到半圆圆心长 1 格，外半径 1.5 格。
        band(0, .81, 1.39, .81, 0x392222);
        band(1.39, .81, 1.48, .86, 0x67392c);
        band(1.48, .86, 1.48, .94, 0x84452c);
        band(1.48, .94, 1.48, .954, 0xd39a4a);
        band(1.48, .954, 1.50, 1.026, 0x241b21);
        band(1.50, 1.026, 1.47, 1.058, 0x493236);
        band(1.47, 1.058, 1.34, 1.058, 0x654039);
        band(1.34, 1.058, 1.31, 1.035, 0x432a28);
        band(1.31, 1.035, 1.30, TOP, 0x2a1d20);
        band(1.30, TOP, 1.28, TOP, 0xe6b765);
        band(1.28, TOP, .85, TOP, 0x15584e);
        band(.85, TOP, .84, TOP, 0x9f9954);
        band(.84, TOP, .81, TOP, 0x1b6757);
        band(.81, TOP, .805, TOP, 0x73a579);
        band(.805, TOP, 0, TOP, 0x1c6a58);

        // 低对比度编织纹，微抬离开绒面，避免与底色深度冲突。
        for (int i = -44; i <= 44; i++) {
            for (int j = -24; j <= 24; j++) {
                if (Math.floorMod(i * 11 + j * 7 + i * j, 9) > 1) continue;
                double x = i * .05, z = j * .05;
                double r = Math.hypot(Math.max(0, Math.abs(x) - 1), z);
                if (r > 1.26 || Math.abs(r - .826) < .05) continue;
                int dye = r < .8 ? 0x24715c : 0x1a6054;
                vertex(x, 1.0006, z, dye);
                vertex(x + .018, 1.0006, z, dye);
                vertex(x + .018, 1.0006, z + .014, dye);
                vertex(x, 1.0006, z + .014, dye);
            }
        }
    }

    private void band(double a, double y, double b, double h, int color) {
        for (int side : new int[]{-1, 1}) {
            vertex(-1, y, side * a, color);
            vertex(1, y, side * a, color);
            vertex(1, h, side * b, color);
            vertex(-1, h, side * b, color);
            for (int i = -8; i < 8; i++) {
                double u = i * Math.PI / 16, v = (i + 1) * Math.PI / 16;
                vertex(side * (1 + Math.cos(u) * a), y, Math.sin(u) * a, color);
                vertex(side * (1 + Math.cos(v) * a), y, Math.sin(v) * a, color);
                vertex(side * (1 + Math.cos(v) * b), h, Math.sin(v) * b, color);
                vertex(side * (1 + Math.cos(u) * b), h, Math.sin(u) * b, color);
            }
        }
    }

    void dealer(double x, double z) {
        cylinder(x, z, TOP + .002, .105, .024, 0x4e351e, 0xe5a341);
        cylinder(x, z, TOP + .026, .087, .003, 0x3f301f, 0xffedaf);
    }

    void pile(double x, double z, double lift, int value, boolean win) {
        if (value <= 0) return;
        int count = count(value);
        double y = TOP + lift + .003;
        int color = win ? 0xebac38 : value >= 500 ? 0x7663ae : value >= 100 ? 0xd54942 : 0x3675bb;
        cylinder(x + .008, z + .008, TOP + .001, .081, .001, 0x103e38, 0x103e38);
        for (int i = 0; i < count; i++) {
            cylinder(x, z, y, .071, .004, 0x332137, color);
            cylinder(x, z, y + .004, .071, .017, color, color);
            y += .021;
        }
        cylinder(x, z, y, .05, .002, 0xf9edce, 0xf9edce);
        cylinder(x, z, y + .002, .037, .002, color, color);
    }

    static int count(int amount) {
        return Math.min(7, 1 + amount / 50);
    }

    private void cylinder(double x, double z, double y, double r, double height, int wall, int lid) {
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6, b = (i + 1) * Math.PI / 6;
            double x1 = x + Math.cos(a) * r, z1 = z + Math.sin(a) * r;
            double x2 = x + Math.cos(b) * r, z2 = z + Math.sin(b) * r;
            boolean stripe = height == .017 && i % 3 == 0;
            int edge = stripe ? 0xffebc1 : wall;
            int top = stripe ? 0xffebc1 : lid;
            vertex(x1, y, z1, edge);
            vertex(x2, y, z2, edge);
            vertex(x2, y + height, z2, edge);
            vertex(x1, y + height, z1, edge);
            vertex(x1, y + height, z1, top);
            vertex(x2, y + height, z2, top);
            vertex(x, y + height, z, top);
            vertex(x, y + height, z, top);
        }
    }
}
