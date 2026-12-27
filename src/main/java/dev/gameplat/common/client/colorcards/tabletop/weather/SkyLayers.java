package dev.gameplat.common.client.colorcards.tabletop.weather;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import static dev.gameplat.common.client.colorcards.tabletop.weather.StormView.TURN;

/** 等角度全景，按水平环带拼合。两层使用独立云形和风速，重载、未中及增档时相位都连续。 */
final class SkyLayers {
    private static final int SIDES = 48;
    private static final int ROWS = 10;
    private static final Vec3[][] MESH = mesh();

    private SkyLayers() {}

    private static Vec3[][] mesh() {
        var points = new Vec3[ROWS + 1][SIDES + 1];
        for (int j = 0; j <= ROWS; j++) {
            double pitch = Math.toRadians(78 - 90.0 * j / ROWS);
            double r = 19 * Math.cos(pitch);
            for (int i = 0; i < SIDES; i++) {
                double yaw = TURN * i / SIDES;
                points[j][i] = new Vec3(r * Math.cos(yaw), 19 * Math.sin(pitch), r * Math.sin(yaw));
            }
            points[j][SIDES] = points[j][0];
        }
        return points;
    }

    // 只沿视线改变深度，不改变云的方向。地平线以下退至可见地形之外，防止盖住地面。
    record Projection(double ceiling, double far) {
        static final Projection SKY = new Projection(19, 19);

        // 贴着原版云底绘制时雨雪已画完，保留一部分透射。天空阶段的雨雪尚未绘制。
        double opacity(StormView view) {
            return view.sky().visibility() * (this == SKY ? 1 : 1 - .38 * view.rain());
        }

        double scale(double y) {
            return y <= 0 ? far / 19 : Math.min(far / 19, ceiling / y);
        }
    }

    static void banks(VertexConsumer out, Matrix4f pose, StormView view, boolean near, Projection projection) {
        // 天气变化只改变明暗和覆盖率，不加速纹理，避免威力变化带来位置突跳。
        float shift = (float) (view.phase(near ? 165000 : 360000) / TURN);
        double opacity = projection.opacity(view) * (near ? coverage(view.strength(), true) : 1);
        double shade = view.light() * brightness(view.strength(), near);
        double sheet = view.sheetLight();
        double phase = view.phase(47000);
        int left = tint(opacity, shade, sheet, phase);
        for (int i = 0; i < SIDES; i++) {
            float u = (float) i / SIDES + shift;
            float end = (float) (i + 1) / SIDES + shift;
            int right = tint(opacity, shade, sheet, phase + TURN * (i + 1) / SIDES);
            for (int j = 0; j < ROWS; j++) {
                float v = (float) j / ROWS, bottom = (float) (j + 1) / ROWS;
                double topScale = projection.scale(MESH[j][i].y);
                double bottomScale = projection.scale(MESH[j + 1][i].y);
                uv(out, pose, MESH[j][i], u, v, left, topScale);
                uv(out, pose, MESH[j][i + 1], end, v, right, topScale);
                uv(out, pose, MESH[j + 1][i + 1], end, bottom, right, bottomScale);
                uv(out, pose, MESH[j + 1][i], u, bottom, left, bottomScale);
            }
            left = right;
        }
    }

    // 远云先盖住原版方云，再逐步收起透过云层的蓝灰天光，避免两种轮廓在低威力时叠在一起。
    static void skylight(VertexConsumer out, Matrix4f pose, StormView view, Projection projection) {
        double alpha = (1 - coverage(view.strength(), false)) * projection.opacity(view);
        float light = view.light();
        // 沿用与远云相同的球面，地平线和天顶渐隐。
        for (int j = 0; j < ROWS; j++) {
            int top = haze(j, alpha, light);
            int bottom = haze(j + 1, alpha, light);
            double s = projection.scale(MESH[j][0].y), t = projection.scale(MESH[j + 1][0].y);
            for (int i = 0; i < SIDES; i++) {
                color(out, pose, MESH[j][i], s, top);
                color(out, pose, MESH[j][i + 1], s, top);
                color(out, pose, MESH[j + 1][i + 1], t, bottom);
                color(out, pose, MESH[j + 1][i], t, bottom);
            }
        }
    }

    private static int haze(int row, double alpha, float light) {
        int a = row == 0 || row == ROWS ? 0 : (int) Math.round(255 * alpha);
        int r = Math.round(light * (116 + row * 8));
        int g = Math.round(light * (151 + row * 7));
        int b = Math.round(light * (204 + row * 4));
        return a << 24 | r << 16 | g << 8 | b;
    }

    private static void color(VertexConsumer out, Matrix4f pose, Vec3 at, double scale, int tint) {
        out.vertex(pose, (float) (at.x * scale), (float) (at.y * scale), (float) (at.z * scale))
                .color(tint).endVertex();
    }

    // 初档透出原有天光，中档由远云合拢，高档再让低层碎云压下来。亮度预留出云内放电余量。
    static double coverage(float level, boolean near) {
        return near ? .045 + .59 * level * level : .54 + .46 * StormSky.ease(level * 1.20f);
    }

    static double brightness(float level, boolean near) {
        return .98 - (near ? .37 : .395) * level * level;
    }

    private static int tint(double opacity, double shade, double sheet, double angle) {
        double pulse = Math.max(0, Math.cos(angle));
        int light = (int) Math.round(255 * Math.min(1, shade + sheet * pulse * pulse));
        return (int) Math.round(opacity * 255) << 24 | light * 0x010101;
    }

    private static void uv(VertexConsumer out, Matrix4f pose, Vec3 at, float u, float v, int color, double scale) {
        out.vertex(pose, (float) (at.x * scale), (float) (at.y * scale), (float) (at.z * scale))
                .uv(u, v).color(color).endVertex();
    }
}
