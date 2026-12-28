package dev.gameplat.common.client.doudizhu.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import net.minecraft.client.ParticleStatus;

import static dev.gameplat.common.client.animation.FlightCurve.*;
import static dev.gameplat.common.client.doudizhu.animation.TableAnimation.spacing;

/** 原点在桌心，负 Y 朝观察者。牌组动效跟随牌面方向，桌缘花麦保持物理方位。 */
public final class HarvestEffects {
    private static final int GOLD = 0xFFFFB62F;
    private static final int LIGHT = 0xFFFFE58C;
    private static final int RED = 0xFFCF432D;
    private static final int INK = 0xFF3B3542;
    private static final int GREEN = 0xFF6D9643;
    private static final float ROW_EDGE = .19f;
    private final PoseStack pose;
    private final VertexConsumer buffer;
    private final int light;
    private final int overlay;
    private final int density;

    public HarvestEffects(PoseStack pose, VertexConsumer buffer, int light, int overlay, ParticleStatus particles) {
        this.pose = pose;
        this.buffer = buffer;
        this.light = light;
        this.overlay = overlay;
        density = switch (particles) {
            case ALL -> 3;
            case DECREASED -> 2;
            case MINIMAL -> 1;
        };
    }

    public void draw(TableAnimation frame, DoudizhuBoard board, int viewerChair) {
        var pattern = frame.pattern();
        if (pattern == null) return;
        float t = frame.time();
        switch (pattern.kind()) {
            case STRAIGHT -> wave(t, pattern.groups(), false);
            case PAIR_STRAIGHT -> wave(t, pattern.groups(), true);
            case AIRPLANE, AIRPLANE_PAIRS, AIRPLANE_SINGLES -> plane(t);
            case BOMB -> burst(t, false);
            case ROCKET -> burst(t, true);
        }
        if (frame.spring() != Spring.NONE && t > .25f) {
            spring(t, frame.spring(), board, viewerChair);
        }
    }

    private void wave(float t, int groups, boolean pairs) {
        int count = pairs ? groups * 2 : groups;
        float step = spacing(count);
        for (int i = 0; i < count; i++) {
            int group = pairs ? i / 2 : i;
            float height = arc((t - .18f - .48f * group / (groups - 1)) / .34f);
            if (height <= 0) continue;
            float x = (i - (count - 1) * .5f) * step;
            if (pairs) {
                diamond(x, ROW_EDGE + .025f, .052f, .041f * height, GOLD);
                diamond(x, ROW_EDGE + .025f, .055f, .019f * height, 0xFFFFFFDD);
            } else {
                stalk(x, ROW_EDGE, .044f, height * .72f, false);
            }
        }
    }

    private void plane(float time) {
        float t = unit((time - .21f) / .76f);
        if (t <= 0 || t >= 1) return;
        float x = 1.9f * t - .95f;
        float y = .18f * arc(t);
        float z = .11f + .22f * arc(t);
        for (int i = 1; i < 2 * density; i++) {
            float size = .025f * arc(t) * (1 - i / 7f);
            diamond(x - .14f - .064f * i, y, z - .02f, size, LIGHT);
        }
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.ZP.rotationDegrees(24 - t * 48));
        pose.mulPose(Axis.XP.rotationDegrees(27 * (float) Math.sin(t * Math.PI * 2)));
        float scale = Math.min(1, 4 * arc(t));
        pose.scale(scale, scale, scale);
        // 机头、两翼和压低的中心折痕。三角形以退化四边形写入实体缓冲。
        for (int sign : new int[]{-1, 1}) {
            int wing = sign > 0 ? 0xFFFFF7DC : 0xFFB7DDE9;
            int fold = sign > 0 ? 0xFF8FB5CA : 0xFF6183A4;
            point(.19f, 0, 0, wing);
            point(-.16f, sign * .14f, .035f, wing);
            point(-.09f, sign * .026f, 0, wing);
            point(.19f, 0, 0, wing);
            point(.19f, 0, 0, fold);
            point(-.09f, sign * .026f, 0, fold);
            point(-.12f, 0, -.067f, fold);
            point(.19f, 0, 0, fold);
        }
        pose.popPose();
    }

    private void burst(float t, boolean rocket) {
        float p = (t - (rocket ? .45f : .42f)) / (rocket ? .53f : .56f);
        if (p < 0) {
            if (!rocket && t > .14f) {
                float fuse = unit((t - .14f) / .28f);
                float length = .19f * (1 - fuse);
                strip(0, ROW_EDGE + length / 2, .046f, .018f, length, 0, INK);
                star(0, ROW_EDGE + length, .05f, .042f + .016f * (float) Math.cos(25 * fuse));
            }
            return;
        }
        if (p >= 1) return;
        float fade = 1 - ease((p - .52f) / .48f);
        float radius = .12f + .44f * ease(p * 1.5f);
        for (int i = 0; i < 6 * density; i++) {
            double angle = i * 2.4;
            float r = radius * (1 - (i % 3) * .10f);
            float x = r * (float) Math.cos(angle);
            float y = .5f * r * (float) Math.sin(angle);
            float z = .052f + (.23f + .04f * (i % 4)) * arc(p);
            if (i % 3 == 0) {
                if (rocket) star(x, y, z, .061f * fade);
                else smoke(x, y, z, .073f * fade);
            } else {
                int color = i % 2 == 0 ? RED : rocket ? INK : GOLD;
                strip(x, y, z, .023f * fade, .068f * fade, i * 60 + 455 * p, color);
            }
        }
    }

    private void smoke(float x, float y, float z, float size) {
        diamond(x, y, z, size, 0xFF897A75);
        diamond(x - size * .38f, y, z + .003f, size * .78f, 0xFFB3A79E);
        diamond(x + size * .2f, y + size * .32f, z + .006f, size * .8f, 0xFFE0D8C2);
    }

    private void star(float x, float y, float z, float size) {
        strip(x, y, z, size * .38f, size * 2, 0, GOLD);
        strip(x, y, z + .001f, size * .38f, size * 2, 90, GOLD);
        diamond(x, y, z + .003f, size * .86f, LIGHT);
    }

    private void spring(float t, Spring spring, DoudizhuBoard board, int viewerChair) {
        int perSide = density * 2 + 1;
        for (int side = 0; side < 4; side++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(-90 * (side - viewerChair)));
            for (int i = 0; i < perSide; i++) {
                float across = 2f * i / (perSide - 1) - 1;
                float delay = spring == Spring.SPRING ? .11f * Math.abs(across)
                        : counterDelay(board, side - across * .4f);
                float growth = ease((t - .25f - delay) / .27f) * (1 - ease((t - .88f) / .12f));
                if (growth > 0) stalk(1.08f * across, -1.38f, .012f, growth, (side + i) % 2 == 0);
            }
            pose.popPose();
        }
    }

    /** 物理椅位沿桌缘顺时针递增，反春天的两道波峰分别从农民席出发。 */
    static float counterDelay(DoudizhuBoard board, float along) {
        float nearest = 2;
        for (var s : board.seats()) {
            if (s.id() == board.landlord()) continue;
            float distance = Math.abs(s.chair() - along);
            nearest = Math.min(nearest, Math.min(distance, 4 - distance));
        }
        return nearest * .18f;
    }

    private void stalk(float x, float y, float z, float size, boolean flower) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.ZP.rotationDegrees(13 - 10 * size));
        pose.mulPose(Axis.XP.rotationDegrees(49));
        pose.scale(size, size, size);
        strip(0, .093f, 0, .011f, .186f, 0, GREEN);
        for (int sign : new int[]{-1, 1}) {
            strip(.024f * sign, .078f, .002f, .018f, .076f, -43 * sign, GREEN);
            if (flower) {
                strip(0, .181f, sign * .002f, .04f, .135f, 45 * sign,
                        sign == 1 ? 0xFFFF8878 : 0xFFFFD0A6);
            } else {
                for (int row = 0; row < 3; row++) {
                    strip(.016f * sign, .129f + row * .032f, .004f, .021f, .041f, -35 * sign, GOLD);
                }
            }
        }
        diamond(0, flower ? .181f : .22f, .008f, .028f, LIGHT);
        pose.popPose();
    }

    private void diamond(float x, float y, float z, float size, int color) {
        strip(x, y, z, size, size, 45, color);
    }

    private void strip(float x, float y, float z, float width, float height, float angle, int color) {
        double a = Math.toRadians(angle);
        float c = (float) Math.cos(a) * .5f, s = (float) Math.sin(a) * .5f;
        float dx = width * c, dy = width * s, sx = -height * s, sy = height * c;
        point(x - dx - sx, y - dy - sy, z, color);
        point(x + dx - sx, y + dy - sy, z, color);
        point(x + dx + sx, y + dy + sy, z, color);
        point(x - dx + sx, y - dy + sy, z, color);
    }

    private void point(float x, float y, float z, int color) {
        var frame = pose.last();
        buffer.vertex(frame.pose(), x, y, z).color(color).uv(.5f, .5f).overlayCoords(overlay).uv2(light)
                .normal(frame.normal(), 0, 0, 1).endVertex();
    }
}
